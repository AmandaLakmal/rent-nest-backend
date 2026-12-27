package com.rentnest.rentnest.integration.payhere;

import com.rentnest.rentnest.config.PayHereProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The signatures PayHere defines. MD5 is their choice, so it cannot be changed here. */
@Component
@RequiredArgsConstructor
public class PayHereSignature {
    private final PayHereProperties properties;

    public String forCheckout(String orderId, String amount, String currency) {
        return md5(properties.merchantId() + orderId + amount + currency + md5(properties.merchantSecret()));
    }

    /** True only when PayHere itself made this notice for our account. */
    public boolean isValid(PayHereNotice notice) {
        if (!properties.isReady() || !properties.merchantId().equals(notice.merchantId())) {
            return false;
        }
        String expected = md5(notice.merchantId() + notice.orderId() + notice.amount() + notice.currency()
                + notice.statusCode() + md5(properties.merchantSecret()));
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                notice.signature().toUpperCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
    }

    private static String md5(String text) {
        try {
            byte[] hash = MessageDigest.getInstance("MD5").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
