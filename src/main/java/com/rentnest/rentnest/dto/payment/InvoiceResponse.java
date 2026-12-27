package com.rentnest.rentnest.dto.payment;

import com.rentnest.rentnest.entity.enums.InvoiceLineType;
import java.math.BigDecimal;
import java.util.List;

/** @param onlinePayment false until the PayHere settings are filled in */
public record InvoiceResponse(InvoiceSummaryResponse bill, List<Line> lines, List<PaymentResponse> payments,
        boolean onlinePayment) {
    public record Line(InvoiceLineType type, String description, BigDecimal amount) {
    }
}
