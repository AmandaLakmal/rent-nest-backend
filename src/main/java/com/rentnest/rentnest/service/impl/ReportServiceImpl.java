package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.dto.report.IncomeReportResponse;
import com.rentnest.rentnest.dto.report.MonthReportResponse;
import com.rentnest.rentnest.entity.Property;
import com.rentnest.rentnest.entity.enums.UnitStatus;
import com.rentnest.rentnest.exception.InvalidFieldException;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.mapper.PaymentMapper;
import com.rentnest.rentnest.repository.InvoiceRepository;
import com.rentnest.rentnest.repository.InvoiceRepository.InvoiceRow;
import com.rentnest.rentnest.repository.InvoiceRepository.PaidBill;
import com.rentnest.rentnest.repository.MaintenanceRequestRepository;
import com.rentnest.rentnest.repository.MaintenanceRequestRepository.CostRow;
import com.rentnest.rentnest.repository.PaymentRepository;
import com.rentnest.rentnest.repository.PaymentRepository.IncomeRow;
import com.rentnest.rentnest.repository.PropertyRepository;
import com.rentnest.rentnest.repository.UnitRepository;
import com.rentnest.rentnest.repository.UnitRepository.StatusCount;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.security.PropertyScope;
import com.rentnest.rentnest.service.ReportService;
import com.rentnest.rentnest.service.impl.InvoiceCalculator.Totals;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);
    private static final int USUAL_MONTHS = 6;
    private static final int MAX_MONTHS = 36;
    private static final int SHOWN_BILLS = 6;
    private static final int WARNING_BILLS = 3;

    private final PaymentRepository paymentRepository;
    private final InvoiceRepository invoiceRepository;
    private final MaintenanceRequestRepository repairRepository;
    private final PropertyRepository propertyRepository;
    private final UnitRepository unitRepository;
    private final InvoiceCalculator calculator;
    private final PaymentMapper paymentMapper;
    private final CurrentUserProvider currentUser;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public MonthReportResponse thisMonth() {
        LocalDate today = LocalDate.now(clock);
        LocalDate month = today.withDayOfMonth(1);
        List<InvoiceRow> rows = invoiceRepository.findOfMonth(month, scope());
        Map<Long, Totals> totals = calculator.totals(rows.stream().map(r -> r.getInvoice().getId()).toList());
        BigDecimal billed = ZERO;
        BigDecimal waiting = ZERO;
        BigDecimal toCome = ZERO;
        BigDecimal late = ZERO;
        BigDecimal balance = ZERO;
        for (InvoiceRow row : rows) {
            Totals t = totals.get(row.getInvoice().getId());
            BigDecimal checking = t.waiting().min(t.balance());
            BigDecimal rest = t.balance().subtract(checking);
            billed = billed.add(t.total());
            balance = balance.add(t.balance());
            waiting = waiting.add(checking);
            if (row.getInvoice().getDueDate().isBefore(today)) {
                late = late.add(rest);
            } else {
                toCome = toCome.add(rest);
            }
        }
        List<InvoiceRow> open = rows.stream()
                .filter(r -> totals.get(r.getInvoice().getId()).balance().signum() > 0).toList();
        return new MonthReportResponse(month, billed, billed.subtract(balance), waiting, toCome, late, rows.size(),
                open.size(), open.stream().limit(SHOWN_BILLS).map(r -> paymentMapper.toBill(r.getInvoice(),
                        r.getTenant(), r.getUnit(), r.getBuilding(), totals.get(r.getInvoice().getId()), today))
                        .toList(), warnings(month));
    }

    /** A tenant is flagged when each of the last three bills was paid later than the one before. */
    private List<MonthReportResponse.LateWarning> warnings(LocalDate month) {
        Map<List<Long>, List<PaidBill>> homes = invoiceRepository.findPaid(month.minusYears(1), scope()).stream()
                .collect(Collectors.groupingBy(b -> List.of(b.getTenantId(), b.getUnitId()), LinkedHashMap::new,
                        Collectors.toList()));
        List<MonthReportResponse.LateWarning> warnings = new ArrayList<>();
        for (List<PaidBill> bills : homes.values()) {
            if (bills.size() < WARNING_BILLS) {
                continue;
            }
            // The newest bill is first in the list.
            List<Integer> days = Stream.of(bills.get(2), bills.get(1), bills.get(0))
                    .map(b -> (int) ChronoUnit.DAYS.between(b.getDueDate(), b.getPaidOn())).toList();
            if (days.get(0) < days.get(1) && days.get(1) < days.get(2) && days.get(2) > 0) {
                PaidBill newest = bills.get(0);
                warnings.add(new MonthReportResponse.LateWarning(newest.getLeaseId(), newest.getTenantName(),
                        newest.getUnitName(), newest.getPropertyName(), days));
            }
        }
        return warnings;
    }

    @Override
    @Transactional(readOnly = true)
    public IncomeReportResponse income(LocalDate from, LocalDate to, Long propertyId) {
        LocalDate today = LocalDate.now(clock);
        LocalDate last = to == null ? today : to;
        LocalDate first = from == null ? last.withDayOfMonth(1).minusMonths(USUAL_MONTHS - 1) : from;
        if (last.isBefore(first)) {
            throw new InvalidFieldException("to", "Choose a last day that is not before the first day");
        }
        if (first.withDayOfMonth(1).plusMonths(MAX_MONTHS).compareTo(last) <= 0) {
            throw new InvalidFieldException("from", "Choose at most 36 months");
        }
        PropertyScope scope = scope();
        List<Property> properties = propertyId == null
                ? propertyRepository.findVisible(scope, Pageable.unpaged()).getContent()
                : List.of(propertyRepository.findVisible(propertyId, scope)
                        .orElseThrow(() -> new NotFoundException("Property not found")));

        Map<Long, Figures> figures = new LinkedHashMap<>();
        properties.stream().sorted(Comparator.comparing(Property::getName, String.CASE_INSENSITIVE_ORDER))
                .forEach(p -> figures.put(p.getId(), new Figures(p.getName())));
        Map<LocalDate, BigDecimal> months = new LinkedHashMap<>();
        for (LocalDate m = first.withDayOfMonth(1); !m.isAfter(last); m = m.plusMonths(1)) {
            months.put(m, ZERO);
        }

        for (IncomeRow row : paymentRepository.sumIncome(first, last, propertyId, scope)) {
            // An archived property is not listed any more, but its income still counts.
            Figures f = figures.computeIfAbsent(row.getPropertyId(), id -> new Figures(row.getPropertyName()));
            f.income = f.income.add(row.getAmount());
            months.merge(LocalDate.of(row.getYear(), row.getMonth(), 1), row.getAmount(), BigDecimal::add);
        }
        for (CostRow row : repairRepository.sumCosts(first.atStartOfDay(clock.getZone()).toInstant(),
                last.plusDays(1).atStartOfDay(clock.getZone()).toInstant(), propertyId, scope)) {
            Figures f = figures.computeIfAbsent(row.getPropertyId(), id -> new Figures(row.getPropertyName()));
            f.repairCosts = f.repairCosts.add(row.getAmount());
        }
        BigDecimal late = ZERO;
        List<InvoiceRow> open = invoiceRepository.findOpen(propertyId, scope);
        Map<Long, Totals> totals = calculator.totals(open.stream().map(r -> r.getInvoice().getId()).toList());
        for (InvoiceRow row : open) {
            BigDecimal balance = totals.get(row.getInvoice().getId()).balance();
            Figures f = figures.computeIfAbsent(row.getBuilding().getId(), id -> new Figures(row.getBuilding().getName()));
            f.unpaid = f.unpaid.add(balance);
            if (row.getInvoice().getDueDate().isBefore(today)) {
                late = late.add(balance);
            }
        }
        for (StatusCount count : unitRepository.countByStatus(scope.companyId(),
                properties.stream().map(Property::getId).toList())) {
            Figures f = figures.get(count.getPropertyId());
            f.units += count.getTotal();
            if (count.getStatus() != UnitStatus.OCCUPIED) {
                f.emptyUnits += count.getTotal();
            }
        }

        Collection<Figures> all = figures.values();
        return new IncomeReportResponse(first, last, sum(all, f -> f.income), sum(all, f -> f.repairCosts),
                sum(all, f -> f.unpaid), late, all.stream().mapToLong(f -> f.units).sum(),
                all.stream().mapToLong(f -> f.emptyUnits).sum(),
                months.entrySet().stream().map(m -> new IncomeReportResponse.Month(m.getKey(), m.getValue())).toList(),
                figures.entrySet().stream().map(e -> e.getValue().toResponse(e.getKey())).toList());
    }

    private static BigDecimal sum(Collection<Figures> all, Function<Figures, BigDecimal> part) {
        return all.stream().map(part).reduce(ZERO, BigDecimal::add);
    }

    private PropertyScope scope() {
        return PropertyScope.of(currentUser.get());
    }

    /** The numbers of one property while they are being added up. */
    private static final class Figures {
        private final String name;
        private BigDecimal income = ZERO;
        private BigDecimal repairCosts = ZERO;
        private BigDecimal unpaid = ZERO;
        private long units;
        private long emptyUnits;

        private Figures(String name) {
            this.name = name;
        }

        private IncomeReportResponse.Building toResponse(Long id) {
            return new IncomeReportResponse.Building(id, name, income, repairCosts, unpaid, units, emptyUnits);
        }
    }
}
