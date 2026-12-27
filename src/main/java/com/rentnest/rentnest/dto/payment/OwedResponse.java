package com.rentnest.rentnest.dto.payment;

import java.math.BigDecimal;

/** Everything still to pay on the bills this user may see. */
public record OwedResponse(BigDecimal owed, BigDecimal waiting, int openBills, int lateBills) {
}
