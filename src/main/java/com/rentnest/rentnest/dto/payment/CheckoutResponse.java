package com.rentnest.rentnest.dto.payment;

import java.util.Map;

/** The browser sends these fields to PayHere as a form. */
public record CheckoutResponse(String action, Map<String, String> fields) {
}
