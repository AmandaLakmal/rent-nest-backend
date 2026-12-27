package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.config.PayHereProperties;
import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.payment.InvoiceFilter;
import com.rentnest.rentnest.dto.payment.InvoiceResponse;
import com.rentnest.rentnest.dto.payment.InvoiceSummaryResponse;
import com.rentnest.rentnest.dto.payment.OwedResponse;
import com.rentnest.rentnest.entity.Invoice;
import com.rentnest.rentnest.entity.InvoiceLine;
import com.rentnest.rentnest.entity.Payment;
import com.rentnest.rentnest.entity.enums.PaymentMethod;
import com.rentnest.rentnest.entity.enums.PaymentStatus;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.mapper.PaymentMapper;
import com.rentnest.rentnest.repository.InvoiceLineRepository;
import com.rentnest.rentnest.repository.InvoiceRepository;
import com.rentnest.rentnest.repository.InvoiceRepository.InvoiceRow;
import com.rentnest.rentnest.repository.PaymentRepository;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.security.PropertyScope;
import com.rentnest.rentnest.service.InvoiceService;
import com.rentnest.rentnest.service.impl.InvoiceCalculator.Totals;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InvoiceServiceImpl implements InvoiceService {
    private final InvoiceRepository invoiceRepository;
    private final InvoiceLineRepository lineRepository;
    private final PaymentRepository paymentRepository;
    private final InvoiceCalculator calculator;
    private final PaymentMapper paymentMapper;
    private final PaymentPeople people;
    private final PayHereProperties payHere;
    private final CurrentUserProvider currentUser;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<InvoiceSummaryResponse> list(InvoiceFilter filter, Long leaseId, int page, int size) {
        LocalDate today = LocalDate.now(clock);
        // Bills to pay: the oldest is first. Others: the newest is first.
        boolean open = filter == InvoiceFilter.OPEN || filter == InvoiceFilter.LATE;
        Sort sort = open ? Sort.by("i.dueDate", "i.id") : Sort.by(Sort.Direction.DESC, "i.period", "i.id");
        Page<InvoiceRow> found = invoiceRepository.findReadable(leaseId, filter == null ? null : open,
                filter == InvoiceFilter.LATE ? today : null, scope(), PageResponse.request(page, size, sort));
        Map<Long, Totals> totals = calculator.totals(found.map(r -> r.getInvoice().getId()).getContent());
        return PageResponse.of(found, r -> paymentMapper.toBill(r.getInvoice(), r.getTenant(), r.getUnit(),
                r.getBuilding(), totals.get(r.getInvoice().getId()), today));
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceResponse get(Long id) {
        InvoiceRow row = invoiceRepository.findReadable(id, scope())
                .orElseThrow(() -> new NotFoundException("Bill not found"));
        List<InvoiceLine> lines = lineRepository.findByInvoiceIdInOrderById(List.of(id));
        List<Payment> payments = paymentRepository.findByInvoiceIdInOrderById(List.of(id));
        return new InvoiceResponse(
                paymentMapper.toBill(row.getInvoice(), row.getTenant(), row.getUnit(), row.getBuilding(),
                        calculator.totals(lines, payments), LocalDate.now(clock)),
                lines.stream().map(paymentMapper::toLine).toList(),
                people.toResponses(row.getInvoice().getCompanyId(), payments.stream()
                        .filter(p -> p.getMethod() == PaymentMethod.SLIP || p.getStatus() != PaymentStatus.PENDING)
                        .toList()),
                payHere.isReady());
    }

    @Override
    @Transactional(readOnly = true)
    public OwedResponse owed() {
        LocalDate today = LocalDate.now(clock);
        List<Invoice> open = invoiceRepository.findOpen(scope());
        Collection<Totals> totals = calculator.totals(open.stream().map(Invoice::getId).toList()).values();
        BigDecimal zero = BigDecimal.ZERO.setScale(2);
        return new OwedResponse(totals.stream().map(Totals::balance).reduce(zero, BigDecimal::add),
                totals.stream().map(Totals::waiting).reduce(zero, BigDecimal::add), open.size(),
                (int) open.stream().filter(i -> i.getDueDate().isBefore(today)).count());
    }

    private PropertyScope scope() {
        return PropertyScope.of(currentUser.get());
    }
}
