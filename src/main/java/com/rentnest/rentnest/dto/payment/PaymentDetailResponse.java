package com.rentnest.rentnest.dto.payment;

import java.math.BigDecimal;

/** @param balanceAfter the balance if this payment is confirmed */
public record PaymentDetailResponse(PaymentResponse payment, InvoiceSummaryResponse bill, BigDecimal balanceAfter) {
}
