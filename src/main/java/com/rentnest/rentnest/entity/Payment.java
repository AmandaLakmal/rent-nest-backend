package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.PaymentMethod;
import com.rentnest.rentnest.entity.enums.PaymentStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "payments")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment extends CompanyEntity {
    private Long invoiceId;
    private BigDecimal amount;
    @Enumerated(EnumType.STRING)
    private PaymentMethod method;
    @Enumerated(EnumType.STRING)
    private PaymentStatus status = PaymentStatus.PENDING;
    private LocalDate paidOn;
    private Long slipFileId;
    private String providerReference;
    private String providerPaymentId;
    private Long reviewedBy;
    private Instant reviewedAt;
    private String rejectionReason;

    public static Payment slip(Invoice invoice, BigDecimal amount, LocalDate paidOn, Long slipFileId) {
        Payment payment = new Payment(invoice, amount, PaymentMethod.SLIP);
        payment.paidOn = paidOn;
        payment.slipFileId = slipFileId;
        return payment;
    }

    public static Payment online(Invoice invoice, BigDecimal amount, String providerReference) {
        Payment payment = new Payment(invoice, amount, PaymentMethod.PAYHERE);
        payment.providerReference = providerReference;
        return payment;
    }

    private Payment(Invoice invoice, BigDecimal amount, PaymentMethod method) {
        super(invoice.getCompanyId());
        this.invoiceId = invoice.getId();
        this.amount = amount;
        this.method = method;
    }

    public void confirm(Long userId, Instant now) {
        status = PaymentStatus.CONFIRMED;
        reviewedBy = userId;
        reviewedAt = now;
    }

    public void reject(Long userId, Instant now, String reason) {
        status = PaymentStatus.REJECTED;
        reviewedBy = userId;
        reviewedAt = now;
        rejectionReason = reason;
    }

    /** PayHere has the money. */
    public void received(String paymentId, LocalDate day) {
        status = PaymentStatus.CONFIRMED;
        providerPaymentId = paymentId;
        paidOn = day;
    }

    /** @param reason set only when the bank took the money back, which is final */
    public void failed(String reason) {
        status = PaymentStatus.FAILED;
        rejectionReason = reason;
    }
}
