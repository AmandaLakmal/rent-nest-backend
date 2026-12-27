package com.rentnest.rentnest.integration.payhere;

import java.util.Map;

/** What PayHere sends when a payment changes. The texts stay as sent, because the signature covers them. */
public record PayHereNotice(String merchantId, String orderId, String paymentId, String amount, String currency,
        String statusCode, String signature) {
    public static PayHereNotice of(Map<String, String> form) {
        return new PayHereNotice(text(form, "merchant_id"), text(form, "order_id"), text(form, "payment_id"),
                text(form, "payhere_amount"), text(form, "payhere_currency"), text(form, "status_code"),
                text(form, "md5sig"));
    }

    private static String text(Map<String, String> form, String name) {
        return form.getOrDefault(name, "");
    }
}
