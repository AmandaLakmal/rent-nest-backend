package com.rentnest.rentnest.dto.payment;

import com.rentnest.rentnest.entity.enums.PaymentMethod;
import com.rentnest.rentnest.entity.enums.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** @param slipType IMAGE or PDF, or empty for an online payment */
public record PaymentResponse(Long id, Long invoiceId, BigDecimal amount, PaymentMethod method, PaymentStatus status,
        LocalDate paidOn, Instant createdAt, String slipUrl, String slipType, String reviewedBy, Instant reviewedAt,
        String rejectionReason) {
}
