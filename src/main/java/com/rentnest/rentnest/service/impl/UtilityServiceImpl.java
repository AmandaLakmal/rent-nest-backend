package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.utility.SharingLeaseResponse;
import com.rentnest.rentnest.dto.utility.UtilityBillRequest;
import com.rentnest.rentnest.dto.utility.UtilityBillResponse;
import com.rentnest.rentnest.entity.Invoice;
import com.rentnest.rentnest.entity.Lease;
import com.rentnest.rentnest.entity.Property;
import com.rentnest.rentnest.entity.UtilityBill;
import com.rentnest.rentnest.entity.UtilityShare;
import com.rentnest.rentnest.entity.enums.PaymentStatus;
import com.rentnest.rentnest.entity.enums.SplitMethod;
import com.rentnest.rentnest.exception.BusinessRuleException;
import com.rentnest.rentnest.exception.ConflictException;
import com.rentnest.rentnest.exception.InvalidFieldException;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.repository.InvoiceLineRepository;
import com.rentnest.rentnest.repository.InvoiceRepository;
import com.rentnest.rentnest.repository.LeaseRepository;
import com.rentnest.rentnest.repository.LeaseRepository.LeaseRow;
import com.rentnest.rentnest.repository.PaymentRepository;
import com.rentnest.rentnest.repository.PropertyRepository;
import com.rentnest.rentnest.repository.UnitRepository;
import com.rentnest.rentnest.repository.UtilityBillRepository;
import com.rentnest.rentnest.repository.UtilityBillRepository.UtilityRow;
import com.rentnest.rentnest.repository.UtilityShareRepository;
import com.rentnest.rentnest.repository.UtilityShareRepository.ShareRow;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.security.PropertyScope;
import com.rentnest.rentnest.service.BillingService;
import com.rentnest.rentnest.service.UtilityService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UtilityServiceImpl implements UtilityService {
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final UtilityBillRepository billRepository;
    private final UtilityShareRepository shareRepository;
    private final PropertyRepository propertyRepository;
    private final LeaseRepository leaseRepository;
    private final UnitRepository unitRepository;
    private final InvoiceRepository invoiceRepository;
    private final InvoiceLineRepository lineRepository;
    private final PaymentRepository paymentRepository;
    private final InvoiceCalculator calculator;
    private final BillingService billingService;
    private final CurrentUserProvider currentUser;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UtilityBillResponse> list(int page, int size) {
        Page<UtilityRow> found = billRepository.findVisible(scope(),
                PageResponse.request(page, size, Sort.by(Sort.Direction.DESC, "b.period", "b.id")));
        Map<Long, List<ShareRow>> shares = shareRepository.findRows(currentUser.get().companyId(),
                found.map(r -> r.getBill().getId()).getContent()).stream()
                .collect(Collectors.groupingBy(s -> s.getShare().getUtilityBillId()));
        return PageResponse.of(found, r -> toResponse(r.getBill(), r.getBuilding(),
                shares.getOrDefault(r.getBill().getId(), List.of())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SharingLeaseResponse> options(Long propertyId, LocalDate period) {
        return sharing(findProperty(propertyId), period).stream().map(r -> new SharingLeaseResponse(
                r.getLease().getId(), r.getTenant().getFullName(), r.getUnit().getName(),
                r.getLease().getOccupants())).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UtilityBillResponse.Share> preview(UtilityBillRequest request) {
        return split(findProperty(request.propertyId()), request);
    }

    @Override
    @Transactional
    public UtilityBillResponse create(UtilityBillRequest request) {
        Property property = findProperty(request.propertyId());
        Long companyId = property.getCompanyId();
        List<Long> leaseIds = request.shares().stream().map(UtilityBillRequest.Share::leaseId).toList();
        // Every change to the bills of a lease locks its unit first, always in the same order.
        lockUnits(companyId, sharing(property, request.period()).stream().map(LeaseRow::getLease)
                .filter(l -> leaseIds.contains(l.getId())).toList());
        List<UtilityBillResponse.Share> shares = split(property, request);
        LocalDate period = request.period().withDayOfMonth(1);
        List<String> already = shareRepository.findAlreadyShared(companyId, leaseIds, request.type(), period);
        if (!already.isEmpty()) {
            throw new ConflictException("%s already has a share of the %s bill for %s".formatted(already.get(0),
                    BillingServiceImpl.name(request.type()).toLowerCase(Locale.ROOT), Texts.month(period)));
        }
        UtilityBill bill = billRepository.save(new UtilityBill(property, request.type(), period,
                request.amount().setScale(2), request.splitMethod()));
        shares.forEach(s -> shareRepository.save(new UtilityShare(bill, s.leaseId(), s.percentage(), s.amount())));
        shareRepository.flush();
        leaseIds.forEach(id -> billingService.addShares(
                leaseRepository.findByIdAndCompanyId(id, companyId).orElseThrow(), LocalDate.now(clock)));
        shareRepository.flush();
        return toResponse(bill, property, shareRepository.findRows(companyId, List.of(bill.getId())));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        UtilityBill bill = billRepository.findVisible(id, scope()).orElseThrow(UtilityServiceImpl::notFound).getBill();
        Long companyId = bill.getCompanyId();
        lockUnits(companyId, shareRepository.findRows(companyId, List.of(id)).stream().map(ShareRow::getLease)
                .toList());
        // Read again after waiting for the locks.
        List<ShareRow> rows = shareRepository.findRows(companyId, List.of(id));
        if (rows.isEmpty()) {
            throw notFound();
        }
        List<Long> invoiceIds = rows.stream().map(ShareRow::getInvoiceId).filter(Objects::nonNull).sorted().toList();
        List<Invoice> invoices = invoiceIds.stream()
                .map(i -> invoiceRepository.findForChange(i, companyId).orElseThrow()).toList();
        if (paymentRepository.findByInvoiceIdInOrderById(invoiceIds).stream().anyMatch(
                p -> p.getStatus() == PaymentStatus.CONFIRMED || p.getStatus() == PaymentStatus.PENDING)) {
            throw new BusinessRuleException("A tenant has already paid towards one of these bills, so this cannot be"
                    + " removed");
        }
        List<Long> lineIds = rows.stream().map(r -> r.getShare().getInvoiceLineId()).filter(Objects::nonNull).toList();
        shareRepository.deleteAll(rows.stream().map(ShareRow::getShare).toList());
        shareRepository.flush();
        lineRepository.deleteAllById(lineIds);
        billRepository.delete(bill);
        billRepository.flush();
        invoices.forEach(calculator::updateStatus);
    }

    /** The shares always add up to the bill: each one is rounded down, and the last one takes the rest. */
    private List<UtilityBillResponse.Share> split(Property property, UtilityBillRequest request) {
        if (request.period().withDayOfMonth(1).isAfter(LocalDate.now(clock))) {
            throw new InvalidFieldException("period", "Choose this month or an earlier one");
        }
        Map<Long, LeaseRow> leases = sharing(property, request.period()).stream()
                .collect(Collectors.toMap(r -> r.getLease().getId(), Function.identity()));
        List<UtilityBillRequest.Share> chosen = request.shares();
        if (chosen.stream().map(UtilityBillRequest.Share::leaseId).distinct().count() != chosen.size()
                || !chosen.stream().allMatch(s -> leases.containsKey(s.leaseId()))) {
            throw new InvalidFieldException("shares", "Choose tenants who lived in this property in that month");
        }
        boolean fixed = request.splitMethod() == SplitMethod.PERCENTAGE;
        if (fixed && chosen.stream().anyMatch(s -> s.percentage() == null)) {
            throw new InvalidFieldException("shares", "Enter a percentage for everyone");
        }
        List<BigDecimal> weights = chosen.stream().map(s -> switch (request.splitMethod()) {
            case OCCUPANTS -> BigDecimal.valueOf(leases.get(s.leaseId()).getLease().getOccupants());
            case EQUAL -> BigDecimal.ONE;
            case PERCENTAGE -> s.percentage();
        }).toList();
        BigDecimal all = weights.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (fixed && all.compareTo(HUNDRED) != 0) {
            throw new InvalidFieldException("shares", "The percentages add up to %s. They must add up to 100"
                    .formatted(all.stripTrailingZeros().toPlainString()));
        }
        List<UtilityBillResponse.Share> shares = new ArrayList<>();
        BigDecimal left = request.amount().setScale(2);
        for (int i = 0; i < chosen.size(); i++) {
            LeaseRow row = leases.get(chosen.get(i).leaseId());
            BigDecimal amount = i == chosen.size() - 1 ? left
                    : request.amount().multiply(weights.get(i)).divide(all, 2, RoundingMode.DOWN);
            left = left.subtract(amount);
            shares.add(new UtilityBillResponse.Share(row.getLease().getId(), row.getTenant().getFullName(),
                    row.getUnit().getName(), row.getLease().getOccupants(), fixed ? weights.get(i) : null, amount,
                    null));
        }
        return shares;
    }

    private List<LeaseRow> sharing(Property property, LocalDate day) {
        LocalDate first = day.withDayOfMonth(1);
        return leaseRepository.findSharing(property.getCompanyId(), property.getId(), first,
                first.plusMonths(1).minusDays(1));
    }

    private void lockUnits(Long companyId, List<Lease> leases) {
        leases.stream().map(Lease::getUnitId).distinct().sorted()
                .forEach(id -> unitRepository.findLocked(id, companyId).orElseThrow());
    }

    private Property findProperty(Long id) {
        return propertyRepository.findVisible(id, scope()).orElseThrow(() -> new NotFoundException("Property not found"));
    }

    private static UtilityBillResponse toResponse(UtilityBill bill, Property property, List<ShareRow> shares) {
        return new UtilityBillResponse(bill.getId(), bill.getType(), bill.getPeriod(), bill.getAmount(),
                bill.getSplitMethod(), property.getName(), shares.stream().map(s -> new UtilityBillResponse.Share(
                        s.getLease().getId(), s.getTenant().getFullName(), s.getUnit().getName(),
                        s.getLease().getOccupants(), s.getShare().getPercentage(), s.getShare().getAmount(),
                        s.getInvoiceId())).toList());
    }

    private PropertyScope scope() {
        return PropertyScope.of(currentUser.get());
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Shared bill not found");
    }
}
