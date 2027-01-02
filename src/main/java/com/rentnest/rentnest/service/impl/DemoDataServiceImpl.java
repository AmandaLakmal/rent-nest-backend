package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.config.AppConfig;
import com.rentnest.rentnest.entity.AuditLog;
import com.rentnest.rentnest.entity.Company;
import com.rentnest.rentnest.entity.DepositDeduction;
import com.rentnest.rentnest.entity.Enquiry;
import com.rentnest.rentnest.entity.Inspection;
import com.rentnest.rentnest.entity.InspectionItem;
import com.rentnest.rentnest.entity.Invoice;
import com.rentnest.rentnest.entity.InvoiceLine;
import com.rentnest.rentnest.entity.Lease;
import com.rentnest.rentnest.entity.LeaseClause;
import com.rentnest.rentnest.entity.MaintenanceHistory;
import com.rentnest.rentnest.entity.MaintenanceRequest;
import com.rentnest.rentnest.entity.Payment;
import com.rentnest.rentnest.entity.Property;
import com.rentnest.rentnest.entity.PropertyManager;
import com.rentnest.rentnest.entity.StoredFile;
import com.rentnest.rentnest.entity.Unit;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.UtilityBill;
import com.rentnest.rentnest.entity.UtilityShare;
import com.rentnest.rentnest.entity.enums.AuditAction;
import com.rentnest.rentnest.entity.enums.DepositMethod;
import com.rentnest.rentnest.entity.enums.District;
import com.rentnest.rentnest.entity.enums.EnquiryStatus;
import com.rentnest.rentnest.entity.enums.InspectionType;
import com.rentnest.rentnest.entity.enums.InvoiceLineType;
import com.rentnest.rentnest.entity.enums.LeaseStatus;
import com.rentnest.rentnest.entity.enums.RepairCategory;
import com.rentnest.rentnest.entity.enums.RepairStatus;
import com.rentnest.rentnest.entity.enums.RepairUrgency;
import com.rentnest.rentnest.entity.enums.Role;
import com.rentnest.rentnest.entity.enums.SplitMethod;
import com.rentnest.rentnest.entity.enums.UnitFeature;
import com.rentnest.rentnest.entity.enums.UnitStatus;
import com.rentnest.rentnest.entity.enums.UnitType;
import com.rentnest.rentnest.entity.enums.UtilityType;
import com.rentnest.rentnest.integration.storage.FileStorage;
import com.rentnest.rentnest.repository.CompanyRepository;
import com.rentnest.rentnest.repository.DemoDataRepository;
import com.rentnest.rentnest.repository.InvoiceRepository;
import com.rentnest.rentnest.repository.UserRepository;
import com.rentnest.rentnest.service.BillingService;
import com.rentnest.rentnest.service.DemoDataService;
import com.rentnest.rentnest.service.PasswordService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** The people and amounts are invented. Bills are made by the real billing code, so their totals are correct. */
@Service
@RequiredArgsConstructor
public class DemoDataServiceImpl implements DemoDataService {
    private static final String SUBDOMAIN = "demo";
    /** Whole months of bills before this month. */
    private static final int MONTHS = 6;
    private static final List<String> CLAUSES = List.of(
            "The tenant pays the rent on or before the due day of each month.",
            "The home may be used only for living in. No business may be run from it.",
            "The tenant may keep one small pet, after the landlord agrees in writing.",
            "The landlord repairs the roof, walls, pipes and wiring. The tenant pays for damage they cause.",
            "The tenant or the landlord may end this lease early with two months' notice in writing.",
            "The deposit is returned within 14 days after the tenant moves out, less the cost of any damage.",
            "The landlord may visit the home after telling the tenant at least one day before.");

    private final DemoDataRepository repository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final InvoiceRepository invoiceRepository;
    private final InvoiceCalculator calculator;
    private final BillingService billingService;
    private final PasswordService passwordService;
    private final FileStorage storage;
    private final TransactionTemplate transaction;

    @Override
    public boolean load(String password, Instant now) {
        if (companyRepository.existsBySubdomain(SUBDOMAIN)) {
            return false;
        }
        String hash = passwordService.hash(password);
        Map<String, byte[]> slips = new LinkedHashMap<>();
        transaction.executeWithoutResult(status -> {
            new MainCompany(hash, now, slips).add();
            new SecondCompany(hash, now, slips).add();
        });
        slips.forEach(storage::save);
        return true;
    }

    /** What both companies need. */
    private abstract class Demo {
        final Instant now;
        final LocalDate today;
        final LocalDate month;
        private final String hash;
        private final Map<String, byte[]> slips;

        Demo(String hash, Instant now, Map<String, byte[]> slips) {
            this.hash = hash;
            this.now = now;
            this.slips = slips;
            this.today = LocalDate.ofInstant(now, AppConfig.SRI_LANKA);
            this.month = today.withDayOfMonth(1);
        }

        User user(Company company, String name, String email, String phone, Role role) {
            if (userRepository.existsByEmail(email)) {
                throw new IllegalStateException(email + " already has an account");
            }
            User user = new User(company.getId(), name, email, phone, role);
            user.changePassword(hash);
            return repository.save(user);
        }

        Property property(User landlord, String name, String address, String area,
                District district) {
            Property property = new Property(landlord.getCompanyId());
            property.setLandlordId(landlord.getId());
            property.setName(name);
            property.setAddress(address);
            property.setArea(area);
            property.setDistrict(district);
            return repository.save(property);
        }

        Unit unit(Property property, String name, UnitType type, int bedrooms, int floorArea, String rent,
                String title, String description, UnitFeature... features) {
            Unit unit = new Unit(property);
            unit.setName(name);
            unit.setType(type);
            unit.setBedrooms(bedrooms);
            unit.setBathrooms(1);
            unit.setFloorArea(floorArea);
            unit.setFeatures(Set.of(features));
            unit.setMonthlyRent(money(rent));
            unit.setStatus(UnitStatus.AVAILABLE);
            unit.setListingTitle(title);
            unit.setDescription(description);
            return repository.save(unit);
        }

        /** Morning or evening of a day, but never in the future. */
        Instant at(LocalDate day, int hour) {
            Instant time = day.atTime(hour, 0).atZone(AppConfig.SRI_LANKA).toInstant();
            return time.isAfter(now) ? now : time;
        }

        /** A small PDF that looks like a bank slip. It is saved after the transaction. */
        Long slip(User tenant, BigDecimal amount, LocalDate day) {
            byte[] content = pdf("DEMO BANK SLIP - NOT A REAL PAYMENT", "Paid by: " + tenant.getFullName(),
                    "Date: " + Texts.date(day), "Amount: " + Texts.rupees(amount));
            String key = UUID.randomUUID() + ".pdf";
            slips.put(key, content);
            return repository.save(new StoredFile(tenant.getCompanyId(), tenant.getId(), key, "bank-slip.pdf",
                    "application/pdf", content.length)).getId();
        }
    }

    private class SecondCompany extends Demo {
        SecondCompany(String hash, Instant now, Map<String, byte[]> slips) {
            super(hash, now, slips);
        }

        void add() {
            Company company = company("Hill View Rentals (Demo)", "demo2");
            User admin = user(company, "Malini Jayasuriya", "admin2@example.com", "077 000 0020", Role.COMPANY_ADMIN);
            Property property = property(admin, "Hill View", "8 Demo Hill Road, Kandy", "Kandy",
                    District.KANDY);
            unit(property, "Main house", UnitType.HOUSE, 3, 1600, "95000.00", "Family house with a garden",
                    "A quiet three-bedroom house with a garden and parking for two cars.",
                    UnitFeature.PARKING, UnitFeature.HOT_WATER, UnitFeature.PETS_ALLOWED);
            Property garden = property(admin, "Garden View", "21 Demo Garden Road, Peradeniya", "Peradeniya",
                    District.KANDY);
            unit(garden, "Annexe", UnitType.ANNEXE, 1, 550, "35000.00", "Annexe with a private entrance",
                    "A one-bedroom annexe with its own entrance and a small garden.",
                    UnitFeature.HOT_WATER);
            Property corner = property(admin, "Town Corner", "5 Demo Station Road, Kurunegala", "Kurunegala",
                    District.KURUNEGALA);
            unit(corner, "Corner shop", UnitType.SHOP, 0, 300, "30000.00", "Corner shop near the bus stand",
                    "A small corner shop, good for groceries or a tea shop.");
        }
    }

    private class MainCompany extends Demo {
        private User admin;
        private User nimal;
        private User ruwan;
        private User sunil;

        MainCompany(String hash, Instant now, Map<String, byte[]> slips) {
            super(hash, now, slips);
        }

        void add() {
            Company company = company("Lanka Homes (Demo)", SUBDOMAIN);
            admin = user(company, "Anusha Fernando", "admin@example.com", "077 000 0001", Role.COMPANY_ADMIN);
            nimal = user(company, "Nimal Perera", "landlord@example.com", "077 000 0002", Role.LANDLORD);
            ruwan = user(company, "Ruwan Silva", "manager@example.com", "077 000 0003", Role.PROPERTY_MANAGER);
            sunil = user(company, "Sunil Bandara", "worker@example.com", "077 000 0004", Role.WORKER);
            User kasun = tenant(company, "Kasun Wijesinghe", "tenant@example.com", 5);
            User dilini = tenant(company, "Dilini Rathnayake", "tenant2@example.com", 6);
            User fathima = tenant(company, "Fathima Nazeer", "tenant3@example.com", 7);
            User suresh = tenant(company, "Suresh Kumar", "tenant4@example.com", 8);
            User tharindu = tenant(company, "Tharindu Gamage", "tenant5@example.com", 9);
            User ayesha = tenant(company, "Ayesha Hameed", "tenant6@example.com", 10);
            User priya = tenant(company, "Priya Nadarajah", "tenant7@example.com", 11);

            Property lake = property(nimal, "Lake House", "12 Demo Lake Road, Nugegoda", "Nugegoda",
                    District.COLOMBO);
            Property palm = property(nimal, "Palm Court", "45 Demo Beach Road, Dehiwala", "Dehiwala",
                    District.COLOMBO);
            Property station = property(admin, "Station Road", "3 Demo Station Road, Maharagama", "Maharagama",
                    District.COLOMBO);
            Property fort = property(admin, "Fort House", "7 Demo Lighthouse Road, Unawatuna", "Unawatuna",
                    District.GALLE);
            repository.save(new PropertyManager(lake, ruwan.getId()));
            repository.save(new PropertyManager(palm, ruwan.getId()));

            Unit annexeA = unit(lake, "Annexe A", UnitType.ANNEXE, 2, 750, "45000.00", null, null);
            Unit annexeB = unit(lake, "Annexe B", UnitType.ANNEXE, 1, 600, "40000.00", null, null);
            Unit apartment1 = unit(palm, "Apartment 1", UnitType.APARTMENT, 2, 950, "75000.00", null, null);
            Unit apartment2 = unit(palm, "Apartment 2", UnitType.APARTMENT, 3, 1100, "80000.00",
                    "Three-bedroom apartment near the beach", "Bright and airy, five minutes' walk from the beach.");
            Unit apartment3 = unit(palm, "Apartment 3", UnitType.APARTMENT, 3, 1150, "85000.00",
                    "Top floor apartment with a sea view",
                    "Three bedrooms, a balcony with a sea view, and covered parking.", UnitFeature.PARKING,
                    UnitFeature.AIR_CONDITIONING, UnitFeature.HOT_WATER);
            Unit room1 = unit(station, "Room 1", UnitType.ROOM, 1, 180, "18000.00", null, null);
            Unit room2 = unit(station, "Room 2", UnitType.ROOM, 1, 180, "18000.00", "Room near the railway station",
                    "A furnished room with its own bathroom, two minutes from the station.",
                    UnitFeature.FURNISHED);
            Unit shop = unit(station, "Shop", UnitType.SHOP, 0, 400, "60000.00", null, null);

            unit(fort, "Whole house", UnitType.HOUSE, 3, 1500, "90000.00", "Three-bedroom house in Unawatuna",
                    "A bright family house with a veranda, a short walk from the beach.",
                    UnitFeature.FURNISHED, UnitFeature.PARKING, UnitFeature.AIR_CONDITIONING);

            Property market = property(admin, "Market Square", "30 Demo Market Road, Negombo", "Negombo",
                    District.GAMPAHA);
            unit(market, "Shop 1", UnitType.SHOP, 0, 450, "55000.00", "Small shop on a busy street",
                    "Good for a pharmacy, salon or phone shop. It has a glass front and a store room.");
            unit(market, "Shop 2", UnitType.SHOP, 0, 900, "110000.00", "Large shop with parking",
                    "A wide shop with air conditioning and parking for customers in front.",
                    UnitFeature.PARKING, UnitFeature.AIR_CONDITIONING);

            LocalDate start = month.minusMonths(MONTHS);
            LocalDate end = start.plusYears(1).minusDays(1);
            Lease kasunLease = lease(annexeA, kasun, start, end, 10, "1000.00", 3, 3);
            Lease diliniLease = lease(annexeB, dilini, start, end, 5, "1000.00", 7, 2);
            Lease fathimaLease = lease(apartment1, fathima, start, end, 5, "2000.00", 3, 4);
            LocalDate soon = today.plusDays(25);
            Lease sureshLease = lease(apartment2, suresh, soon.plusDays(1).minusYears(1), soon, 28, "2000.00", 3, 4);
            Lease tharinduLease = lease(room1, tharindu, start, end, 5, "500.00", 0, 1);
            Lease ayeshaLease = lease(shop, ayesha, start, end, 5, "0.00", 0, 1);
            LocalDate left = month.minusMonths(2).minusDays(1);
            Lease priyaLease = lease(apartment3, priya, left.plusDays(1).minusYears(1), left, 5, "2000.00", 3, 2);

            List<Lease> leases = List.of(kasunLease, diliniLease, fathimaLease, sureshLease, tharinduLease,
                    ayeshaLease, priyaLease);
            leases.forEach(this::billEachMonth);
            shareElectricity(lake, kasunLease, diliniLease);

            payOnTime(kasunLease, annexeA, lake, kasun, nimal, 2);
            payLater(diliniLease, annexeB, lake, dilini);
            payOnTime(fathimaLease, apartment1, palm, fathima, ruwan, 4);
            Invoice newest = bills(fathimaLease).get(month);
            paySlip(newest, apartment1, palm, fathima, ruwan, "75000.00", month);
            payOnTime(sureshLease, apartment2, palm, suresh, nimal, 0);
            payPart(tharinduLease, room1, station, tharindu);
            payOnline(ayeshaLease);
            payOnTime(priyaLease, apartment3, palm, priya, nimal, 1);
            // This slip waits for the landlord.
            Invoice open = bills(kasunLease).get(month);
            repository.save(Payment.slip(open, money("30000.00"), today, slip(kasun, money("30000.00"), today)), now);

            bills(kasunLease, diliniLease, fathimaLease, sureshLease, tharinduLease, ayeshaLease, priyaLease)
                    .forEach(calculator::updateStatus);
            finish(priyaLease, apartment3);

            moveInRecord(kasunLease);
            settleDeposit(priyaLease, apartment3, palm);
            repairs(annexeA, annexeB, apartment1, apartment2, room1, kasun, dilini, fathima, suresh, tharindu);
            enquiries(apartment3, room2);
            audit(admin, station, AuditAction.RENT_CHANGED, "UNIT", room2.getId(), "Room 2, Station Road",
                    "16500.00", "18000.00", at(today.minusDays(20), 11));
        }

        private User tenant(Company company, String name, String email, int number) {
            return user(company, name, email, "077 000 00%02d".formatted(number), Role.TENANT);
        }

        private Lease lease(Unit unit, User tenant, LocalDate start, LocalDate end, int dueDay, String lateFee,
                int graceDays, int occupants) {
            Lease lease = new Lease(unit);
            lease.setTenantId(tenant.getId());
            lease.setStartDate(start);
            lease.setEndDate(end);
            lease.setRent(unit.getMonthlyRent());
            lease.setDeposit(unit.getMonthlyRent().multiply(BigDecimal.valueOf(2)));
            lease.setDepositReceivedOn(start);
            lease.setDepositMethod(DepositMethod.BANK_TRANSFER);
            lease.setDueDay(dueDay);
            lease.setLateFee(money(lateFee));
            lease.setLateGraceDays(graceDays);
            lease.setOccupants(occupants);
            lease.setStatus(LeaseStatus.ACTIVE);
            lease.setBillingFrom(month.minusMonths(MONTHS));
            unit.setStatus(UnitStatus.OCCUPIED);
            repository.save(lease);
            for (int i = 0; i < CLAUSES.size(); i++) {
                repository.save(new LeaseClause(lease, i + 1, CLAUSES.get(i)));
            }
            return lease;
        }

        /** Runs the billing code as if it was the first day of each month, so every bill gets its usual due date. */
        private void billEachMonth(Lease lease) {
            for (int i = MONTHS; i >= 0; i--) {
                billingService.bill(lease, month.minusMonths(i));
            }
        }

        private void shareElectricity(Property property, Lease three, Lease two) {
            UtilityBill bill = repository.save(new UtilityBill(property, UtilityType.ELECTRICITY,
                    month.minusMonths(1), money("12000.00"), SplitMethod.OCCUPANTS), at(month, 9));
            repository.save(new UtilityShare(bill, three.getId(), null, money("7200.00")));
            repository.save(new UtilityShare(bill, two.getId(), null, money("4800.00")));
            billingService.addShares(three, month);
            billingService.addShares(two, month);
        }

        private Map<LocalDate, Invoice> bills(Lease lease) {
            return invoiceRepository.findFrom(lease.getCompanyId(), lease.getId(), month.minusMonths(MONTHS)).stream()
                    .collect(Collectors.toMap(Invoice::getPeriod, Function.identity()));
        }

        private List<Invoice> bills(Lease... leases) {
            return List.of(leases).stream().flatMap(l -> bills(l).values().stream()).toList();
        }

        private void payOnTime(Lease lease, Unit unit, Property property, User tenant, User reviewer, int daysEarly) {
            bills(lease).values().stream().filter(i -> i.getPeriod().isBefore(month)).forEach(i ->
                    paySlip(i, unit, property, tenant, reviewer, lease.getRent().toPlainString(),
                            i.getDueDate().minusDays(daysEarly)));
        }

        /** On time at first, then 1, 3 and 6 days late. */
        private void payLater(Lease lease, Unit unit, Property property, User tenant) {
            Map<LocalDate, Integer> late = Map.of(month.minusMonths(3), 1, month.minusMonths(2), 3,
                    month.minusMonths(1), 6);
            bills(lease).values().stream().filter(i -> i.getPeriod().isBefore(month)).forEach(i ->
                    paySlip(i, unit, property, tenant, nimal, lease.getRent().toPlainString(),
                            i.getDueDate().plusDays(late.getOrDefault(i.getPeriod(), 0))));
        }

        /** The bill of last month has a late fee, a refused slip and a payment that is too small. */
        private void payPart(Lease lease, Unit unit, Property property, User tenant) {
            LocalDate last = month.minusMonths(1);
            Map<LocalDate, Invoice> bills = bills(lease);
            bills.values().stream().filter(i -> i.getPeriod().isBefore(last)).forEach(i ->
                    paySlip(i, unit, property, tenant, admin, "18000.00", i.getDueDate()));
            Invoice bill = bills.get(last);
            repository.save(new InvoiceLine(bill, InvoiceLineType.LATE_FEE, "Late fee", lease.getLateFee()),
                    at(bill.getDueDate().plusDays(1), 1));
            LocalDate day = bill.getDueDate().plusDays(8);
            Payment refused = Payment.slip(bill, money("18000.00"), day, slip(tenant, money("10000.00"), day));
            refused.reject(admin.getId(), at(day.plusDays(1), 10),
                    "The slip shows Rs. 10,000, not Rs. 18,000. Please send it again with the right amount.");
            repository.save(refused, at(day, 18));
            audit(refused, AuditAction.PAYMENT_REJECTED, unit, property, tenant, admin);
            paySlip(bill, unit, property, tenant, admin, "10000.00", day.plusDays(2));
        }

        private void payOnline(Lease lease) {
            for (Invoice bill : bills(lease).values()) {
                LocalDate second = bill.getPeriod().plusDays(1);
                LocalDate day = second.isAfter(today) ? today : second;
                String reference = "RN-DEMO-" + UUID.randomUUID();
                Payment payment = Payment.online(bill, lease.getRent(), reference);
                payment.received("DEMO-" + bill.getId(), day);
                repository.save(payment, at(day, 12));
            }
        }

        private void paySlip(Invoice bill, Unit unit, Property property, User tenant, User reviewer, String amount,
                LocalDate day) {
            Payment payment = Payment.slip(bill, money(amount), day, slip(tenant, money(amount), day));
            payment.confirm(reviewer.getId(), at(day.plusDays(1), 10));
            repository.save(payment, at(day, 18));
            audit(payment, AuditAction.PAYMENT_CONFIRMED, unit, property, tenant, reviewer);
        }

        private void finish(Lease lease, Unit unit) {
            lease.setStatus(LeaseStatus.ENDED);
            unit.setStatus(UnitStatus.AVAILABLE);
        }

        private void moveInRecord(Lease lease) {
            Inspection record = new Inspection(lease, InspectionType.MOVE_IN, ruwan.getId());
            record.setAcknowledgedAt(at(lease.getStartDate().plusDays(1), 18));
            record.setTenantComment("I agree. The bathroom light was fixed on the first day.");
            repository.save(record, at(lease.getStartDate(), 9));
            rooms(record, "Kitchen", "Clean. New tap and working gas cooker.", "Bedroom", "Fresh paint. No marks.",
                    "Bathroom", "Clean. Small crack in one floor tile.");
        }

        private void settleDeposit(Lease lease, Unit unit, Property property) {
            LocalDate last = lease.getEndDate();
            Inspection in = new Inspection(lease, InspectionType.MOVE_IN, ruwan.getId());
            in.setAcknowledgedAt(at(lease.getStartDate(), 18));
            repository.save(in, at(lease.getStartDate(), 9));
            rooms(in, "Living room", "Clean. All windows work.", "Bedroom", "Clean. New curtains.");
            Inspection out = new Inspection(lease, InspectionType.MOVE_OUT, ruwan.getId());
            out.setAcknowledgedAt(at(last, 18));
            repository.save(out, at(last, 9));
            rooms(out, "Living room", "One window is broken.", "Bedroom", "Clean. Curtains are in good condition.");
            Instant time = at(last.plusDays(2), 10);
            DepositDeduction deduction = repository.save(new DepositDeduction(lease, money("12500.00"),
                    "New glass for the broken window", null, nimal.getId()), time);
            audit(nimal, property, AuditAction.DEDUCTION_ADDED, "DEDUCTION", deduction.getId(),
                    "%s, %s (%s)".formatted(unit.getName(), property.getName(), deduction.getReason()), null,
                    "12500.00", time);
        }

        /** @param texts a room, then its condition, and so on */
        private void rooms(Inspection record, String... texts) {
            for (int i = 0; i < texts.length; i += 2) {
                InspectionItem item = new InspectionItem(record);
                item.setRoom(texts[i]);
                item.setConditionNote(texts[i + 1]);
                item.setSortOrder(i / 2);
                repository.save(item);
            }
        }

        private void repairs(Unit annexeA, Unit annexeB, Unit apartment1, Unit apartment2, Unit room1, User kasun,
                User dilini, User fathima, User suresh, User tharindu) {
            repair(annexeB, dilini, nimal, "Bedroom light flickers", "It goes on and off, mostly in the evening.",
                    RepairCategory.ELECTRICAL, RepairUrgency.MEDIUM, RepairStatus.REPORTED, 1, null);
            repair(annexeA, kasun, nimal, "Kitchen tap leaks", "Water drips all day, also when the tap is closed.",
                    RepairCategory.PLUMBING, RepairUrgency.MEDIUM, RepairStatus.ASSIGNED, 3, null);
            repair(apartment2, suresh, ruwan, "Front door does not lock",
                    "The key turns, but the door stays open. We cannot lock the home at night.",
                    RepairCategory.DOORS_LOCKS, RepairUrgency.URGENT, RepairStatus.IN_PROGRESS, 2, null);
            repair(apartment1, fathima, ruwan, "Water heater is cold", "There has been no hot water since Monday.",
                    RepairCategory.APPLIANCE, RepairUrgency.MEDIUM, RepairStatus.FIXED, 9, "8500.00");
            repair(annexeA, kasun, nimal, "Ants in the kitchen", "They come in under the back door.",
                    RepairCategory.PESTS, RepairUrgency.LOW, RepairStatus.CLOSED, 45, "4500.00");
            repair(room1, tharindu, admin, "Rain comes through the roof", "The ceiling near the window is wet.",
                    RepairCategory.BUILDING, RepairUrgency.URGENT, RepairStatus.CLOSED, 80, "22000.00");
        }

        /** Goes through every step up to {@code last}. The first one was {@code daysAgo} days ago. */
        private void repair(Unit unit, User tenant, User staff, String title, String description,
                RepairCategory category, RepairUrgency urgency, RepairStatus last, int daysAgo, String cost) {
            LocalDate day = today.minusDays(daysAgo);
            MaintenanceRequest repair = new MaintenanceRequest(unit, tenant.getId(), title, description);
            repair.setCategory(category);
            repair.setUrgency(urgency);
            repository.save(repair, at(day, 8));
            RepairStatus before = null;
            for (RepairStatus step : RepairStatus.values()) {
                repair.setStatus(step);
                User person = switch (step) {
                    case REPORTED -> tenant;
                    case ASSIGNED, CLOSED -> staff;
                    case IN_PROGRESS, FIXED -> sunil;
                };
                if (step == RepairStatus.ASSIGNED) {
                    repair.setWorkerId(sunil.getId());
                }
                repository.save(new MaintenanceHistory(repair, before, person.getId(),
                        step == RepairStatus.ASSIGNED ? sunil.getFullName() : null),
                        at(day.plusDays(step.ordinal() / 2), 8 + step.ordinal() * 2));
                if (step == last) {
                    break;
                }
                before = step;
            }
            repair.setCost(cost == null ? null : money(cost));
        }

        private void enquiries(Unit apartment, Unit room) {
            enquiry(apartment, "Chamari Dias", "077 000 0030", null,
                    "Is the apartment free from next month? We are a family of four.", EnquiryStatus.NEW, 1);
            enquiry(room, "Ishan Peiris", null, "visitor@example.com", "Can I see the room on Saturday morning?",
                    EnquiryStatus.CONTACTED, 4);
            enquiry(apartment, "Rizwan Farook", "077 000 0031", null, "Is there parking for two cars?",
                    EnquiryStatus.CLOSED, 12);
        }

        private void enquiry(Unit unit, String name, String phone, String email, String message,
                EnquiryStatus status, int daysAgo) {
            Enquiry enquiry = new Enquiry(unit, name, phone, email, message);
            enquiry.setStatus(status);
            repository.save(enquiry, at(today.minusDays(daysAgo), 15));
        }

        private void audit(Payment payment, AuditAction action, Unit unit, Property property, User tenant,
                User reviewer) {
            audit(reviewer, property, action, "PAYMENT", payment.getId(),
                    "%s, %s, %s".formatted(tenant.getFullName(), unit.getName(), property.getName()), null,
                    payment.getAmount().toPlainString(), payment.getReviewedAt());
        }

        private void audit(User user, Property property, AuditAction action, String type, Long id, String name,
                String oldValue, String newValue, Instant time) {
            repository.save(new AuditLog(user.getCompanyId(), user.getId(), property.getId(), action, type, id, name,
                    oldValue, newValue), time);
        }
    }

    private Company company(String name, String subdomain) {
        if (companyRepository.existsBySubdomain(subdomain)) {
            throw new IllegalStateException("The address " + subdomain + " is taken");
        }
        return repository.save(new Company(name, subdomain));
    }

    private static BigDecimal money(String amount) {
        return new BigDecimal(amount);
    }

    /** One page of plain lines. The texts have no brackets or backslashes, which PDF would need to escape. */
    private static byte[] pdf(String... lines) {
        String text = "BT /F1 16 Tf 50 340 Td 28 TL " + List.of(lines).stream().map(l -> "(" + l + ") Tj T*")
                .collect(Collectors.joining(" ")) + " ET";
        List<String> parts = List.of("<< /Type /Catalog /Pages 2 0 R >>",
                "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 480 400] /Contents 4 0 R"
                        + " /Resources << /Font << /F1 5 0 R >> >> >>",
                "<< /Length " + text.length() + " >>\nstream\n" + text + "\nendstream",
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>");
        StringBuilder pdf = new StringBuilder("%PDF-1.4\n");
        StringBuilder places = new StringBuilder("0000000000 65535 f \n");
        for (int i = 0; i < parts.size(); i++) {
            places.append("%010d 00000 n \n".formatted(pdf.length()));
            pdf.append(i + 1).append(" 0 obj\n").append(parts.get(i)).append("\nendobj\n");
        }
        int start = pdf.length();
        pdf.append("xref\n0 6\n").append(places).append("trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n")
                .append(start).append("\n%%EOF\n");
        return pdf.toString().getBytes(StandardCharsets.US_ASCII);
    }
}
