package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.config.AppProperties;
import com.rentnest.rentnest.config.PayHereProperties;
import com.rentnest.rentnest.dto.common.PageResponse;
import com.rentnest.rentnest.dto.payment.CheckoutResponse;
import com.rentnest.rentnest.dto.payment.OnlinePaymentRequest;
import com.rentnest.rentnest.dto.payment.PaymentDetailResponse;
import com.rentnest.rentnest.dto.payment.PaymentResponse;
import com.rentnest.rentnest.dto.payment.RejectRequest;
import com.rentnest.rentnest.dto.payment.SlipRequest;
import com.rentnest.rentnest.entity.Invoice;
import com.rentnest.rentnest.entity.Payment;
import com.rentnest.rentnest.entity.Property;
import com.rentnest.rentnest.entity.User;
import com.rentnest.rentnest.entity.enums.AuditAction;
import com.rentnest.rentnest.entity.enums.NotificationType;
import com.rentnest.rentnest.entity.enums.PaymentMethod;
import com.rentnest.rentnest.entity.enums.PaymentStatus;
import com.rentnest.rentnest.exception.BusinessRuleException;
import com.rentnest.rentnest.exception.ConflictException;
import com.rentnest.rentnest.exception.InvalidFieldException;
import com.rentnest.rentnest.exception.NotFoundException;
import com.rentnest.rentnest.integration.payhere.PayHereNotice;
import com.rentnest.rentnest.integration.payhere.PayHereSignature;
import com.rentnest.rentnest.mapper.PaymentMapper;
import com.rentnest.rentnest.repository.InvoiceRepository.InvoiceRow;
import com.rentnest.rentnest.repository.InvoiceRepository;
import com.rentnest.rentnest.repository.PaymentRepository.PaymentRow;
import com.rentnest.rentnest.repository.PaymentRepository;
import com.rentnest.rentnest.security.CurrentUser;
import com.rentnest.rentnest.security.CurrentUserProvider;
import com.rentnest.rentnest.security.PropertyScope;
import com.rentnest.rentnest.service.AuditService;
import com.rentnest.rentnest.service.FileService;
import com.rentnest.rentnest.service.NotificationService;
import com.rentnest.rentnest.service.PaymentService;
import com.rentnest.rentnest.service.impl.InvoiceCalculator.Totals;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {
    private static final String CURRENCY = "LKR";
    private static final String RECEIVED = "2";
    private static final String CANCELLED = "-1";
    private static final String FAILED = "-2";
    private static final String TAKEN_BACK = "-3";

    private final PaymentRepository paymentRepository;
    private final InvoiceRepository invoiceRepository;
    private final InvoiceCalculator calculator;
    private final PaymentPeople people;
    private final PaymentMapper paymentMapper;
    private final FileService fileService;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final PayHereProperties payHere;
    private final PayHereSignature signature;
    private final AppProperties properties;
    private final CurrentUserProvider currentUser;
    private final TransactionTemplate transaction;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PaymentDetailResponse> list(PaymentStatus status, int page, int size) {
        // Slips to check: the oldest is first. Others: the newest is first.
        Sort sort = Sort.by(status == PaymentStatus.PENDING ? Sort.Direction.ASC : Sort.Direction.DESC, "y.id");
        Page<PaymentRow> found = paymentRepository.findReadable(status, scope(),
                PageResponse.request(page, size, sort));
        Map<Long, PaymentDetailResponse> details = details(found.getContent());
        return PageResponse.of(found, r -> details.get(r.getPayment().getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentDetailResponse get(Long id) {
        PaymentRow row = paymentRepository.findReadable(id, scope()).orElseThrow(PaymentServiceImpl::notFound);
        return details(List.of(row)).get(id);
    }

    @Override
    public PaymentDetailResponse sendSlip(Long invoiceId, SlipRequest request) {
        Property property = findOwnInvoice(invoiceId).getBuilding();
        LocalDate today = LocalDate.now(clock);
        if (request.paidOn().isAfter(today)) {
            throw new InvalidFieldException("paidOn", "This day is in the future. Choose the day you paid");
        }
        if (request.paidOn().isBefore(today.minusYears(1))) {
            throw new InvalidFieldException("paidOn", "This day is more than a year ago. Check the date");
        }
        Long id = fileService.saveSlip(request.file(), fileId -> {
            Invoice invoice = lockAndCheckAmount(invoiceId, request.amount());
            Payment payment = paymentRepository.save(Payment.slip(invoice, request.amount().setScale(2),
                    request.paidOn(), fileId));
            notificationService.tellStaff(property, NotificationType.SLIP_RECEIVED, payment.getId(),
                    currentUser.get().id());
            return payment.getId();
        });
        return get(id);
    }

    @Override
    @Transactional
    public CheckoutResponse startOnline(Long invoiceId, OnlinePaymentRequest request) {
        InvoiceRow row = findOwnInvoice(invoiceId);
        if (!payHere.isReady()) {
            throw new BusinessRuleException("Online payment is not ready yet. Send a bank slip instead");
        }
        Invoice invoice = lockAndCheckAmount(invoiceId, request.amount());
        BigDecimal amount = request.amount().setScale(2);
        Payment payment = paymentRepository.save(Payment.online(invoice, amount, "RN-" + UUID.randomUUID()));

        User tenant = row.getTenant();
        String[] name = tenant.getFullName().trim().split("\\s+", 2);
        String orderId = payment.getProviderReference();
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("merchant_id", payHere.merchantId());
        fields.put("return_url", properties.siteUrl() + "/tenant?payment=" + payment.getId());
        fields.put("cancel_url", properties.siteUrl() + "/tenant?payment=cancelled");
        fields.put("notify_url", properties.siteUrl() + "/api/public/payments/payhere/notify");
        fields.put("order_id", orderId);
        fields.put("items", "Rent for " + Texts.month(invoice.getPeriod()));
        fields.put("currency", CURRENCY);
        fields.put("amount", amount.toPlainString());
        fields.put("first_name", name[0]);
        fields.put("last_name", name.length > 1 ? name[1] : name[0]);
        fields.put("email", tenant.getEmail());
        fields.put("phone", tenant.getPhone() == null ? "0000000000" : tenant.getPhone().replace(" ", ""));
        fields.put("address", row.getBuilding().getAddress());
        fields.put("city", row.getBuilding().getArea());
        fields.put("country", "Sri Lanka");
        fields.put("hash", signature.forCheckout(orderId, amount.toPlainString(), CURRENCY));
        return new CheckoutResponse(payHere.checkoutUrl(), fields);
    }

    @Override
    @Transactional
    public PaymentDetailResponse confirm(Long id) {
        Payment payment = findSlipToReview(id);
        payment.confirm(currentUser.get().id(), clock.instant());
        updateInvoice(payment);
        audit(AuditAction.PAYMENT_CONFIRMED, id);
        tellTenant(payment, NotificationType.PAYMENT_CONFIRMED);
        return get(id);
    }

    @Override
    @Transactional
    public PaymentDetailResponse reject(Long id, RejectRequest request) {
        Payment payment = findSlipToReview(id);
        payment.reject(currentUser.get().id(), clock.instant(), request.reason().trim());
        audit(AuditAction.PAYMENT_REJECTED, id);
        tellTenant(payment, NotificationType.PAYMENT_REJECTED);
        return get(id);
    }

    @Override
    public void receiveNotice(PayHereNotice notice) {
        if (!signature.isValid(notice)) {
            log.warn("Refused a PayHere notice with a wrong signature");
            throw new AccessDeniedException("Wrong signature");
        }
        transaction.executeWithoutResult(status -> apply(notice));
    }

    /** PayHere can send the same notice again, or an old one late. Both must be harmless. */
    private void apply(PayHereNotice notice) {
        Payment payment = paymentRepository.findForNotice(notice.orderId()).orElseThrow(PaymentServiceImpl::notFound);
        if (!CURRENCY.equals(notice.currency()) || !sameAmount(payment.getAmount(), notice.amount())) {
            log.warn("Refused a PayHere notice for payment {}: the amount or currency is different", payment.getId());
            throw new BusinessRuleException("The amount or currency does not match");
        }
        boolean takenBack = payment.getRejectionReason() != null;
        switch (notice.statusCode()) {
            case RECEIVED -> {
                if (payment.getStatus() == PaymentStatus.CONFIRMED || takenBack) {
                    return;
                }
                payment.received(notice.paymentId(), LocalDate.now(clock));
                tellTenant(payment, NotificationType.PAYMENT_CONFIRMED);
            }
            case CANCELLED, FAILED -> {
                if (payment.getStatus() != PaymentStatus.PENDING) {
                    return;
                }
                payment.failed(null);
            }
            case TAKEN_BACK -> payment.failed("The bank took this payment back");
            default -> {
                return; // Still in progress. Another notice follows.
            }
        }
        updateInvoice(payment);
    }

    private static boolean sameAmount(BigDecimal expected, String sent) {
        try {
            return expected.compareTo(new BigDecimal(sent)) == 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** Only the tenant of the lease pays its bills. */
    private InvoiceRow findOwnInvoice(Long id) {
        CurrentUser user = currentUser.get();
        return invoiceRepository.findReadable(id, PropertyScope.of(user))
                .filter(r -> r.getLease().getTenantId().equals(user.id()))
                .orElseThrow(() -> new NotFoundException("Bill not found"));
    }

    private Invoice lockAndCheckAmount(Long invoiceId, BigDecimal amount) {
        Invoice invoice = invoiceRepository.findForChange(invoiceId, currentUser.get().companyId())
                .orElseThrow(() -> new NotFoundException("Bill not found"));
        Totals totals = calculator.totals(invoiceId);
        if (totals.available().signum() == 0) {
            throw new BusinessRuleException(totals.waiting().signum() > 0
                    ? "Your slip already covers this bill. Wait until it is checked" : "This bill is already paid");
        }
        if (amount.compareTo(totals.available()) > 0) {
            throw new InvalidFieldException("amount", "You can pay at most " + Texts.rupees(totals.available()));
        }
        return invoice;
    }

    private Payment findSlipToReview(Long id) {
        if (!paymentRepository.isManaged(id, scope())) {
            throw notFound();
        }
        Payment payment = paymentRepository.findForChange(id, currentUser.get().companyId())
                .filter(p -> p.getMethod() == PaymentMethod.SLIP).orElseThrow(PaymentServiceImpl::notFound);
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new ConflictException("Somebody already checked this slip. Refresh the page to see the result");
        }
        return payment;
    }

    private void tellTenant(Payment payment, NotificationType type) {
        Long tenantId = paymentRepository.findStored(payment.getId(), payment.getCompanyId()).orElseThrow().getTenant()
                .getId();
        notificationService.tell(payment.getCompanyId(), tenantId, type, payment.getId());
    }

    private void updateInvoice(Payment payment) {
        Invoice invoice = invoiceRepository.findForChange(payment.getInvoiceId(), payment.getCompanyId())
                .orElseThrow();
        paymentRepository.flush();
        calculator.updateStatus(invoice);
    }

    private void audit(AuditAction action, Long id) {
        PaymentRow row = paymentRepository.findReadable(id, scope()).orElseThrow();
        auditService.paymentReviewed(action, row.getUnit(), row.getBuilding().getName(),
                row.getTenant().getFullName(), row.getPayment());
    }

    private Map<Long, PaymentDetailResponse> details(List<PaymentRow> rows) {
        if (rows.isEmpty()) {
            return Map.of();
        }
        LocalDate today = LocalDate.now(clock);
        Map<Long, Totals> totals = calculator.totals(
                rows.stream().map(r -> r.getInvoice().getId()).collect(Collectors.toSet()));
        Map<Long, PaymentResponse> payments = people.toResponses(rows.get(0).getPayment().getCompanyId(),
                rows.stream().map(PaymentRow::getPayment).toList()).stream()
                .collect(Collectors.toMap(PaymentResponse::id, Function.identity()));
        return rows.stream().collect(Collectors.toMap(r -> r.getPayment().getId(), r -> {
            Totals t = totals.get(r.getInvoice().getId());
            boolean pending = r.getPayment().getStatus() == PaymentStatus.PENDING;
            BigDecimal after = pending
                    ? t.balance().subtract(r.getPayment().getAmount()).max(BigDecimal.ZERO.setScale(2)) : t.balance();
            return new PaymentDetailResponse(payments.get(r.getPayment().getId()), paymentMapper.toBill(
                    r.getInvoice(), r.getTenant(), r.getUnit(), r.getBuilding(), t, today), after);
        }));
    }

    private PropertyScope scope() {
        return PropertyScope.of(currentUser.get());
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Payment not found");
    }
}
