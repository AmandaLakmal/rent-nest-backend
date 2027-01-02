package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.exception.InvalidFieldException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Makes a free wa.me link. The admin sends the message from their own WhatsApp. */
final class WhatsAppInvite {
    private static final String SRI_LANKA = "94";

    private WhatsAppInvite() {
    }

    /** "077 123 4567" and "+94 77 123 4567" become "94771234567", the form that wa.me needs. */
    static String number(String phone) {
        String typed = phone == null ? "" : phone.replace(" ", "");
        String digits = typed.startsWith("+") ? typed.substring(1)
                : typed.matches("0\\d{9}") ? SRI_LANKA + typed.substring(1)
                : typed.matches("7\\d{8}") ? SRI_LANKA + typed : typed;
        boolean sriLankan = digits.matches(SRI_LANKA + "7\\d{8}");
        boolean otherCountry = typed.startsWith("+") && !digits.startsWith(SRI_LANKA) && digits.matches("[1-9]\\d{8,14}");
        if (!sriLankan && !otherCountry) {
            throw new InvalidFieldException("phone", "WhatsApp needs a mobile number such as 077 123 4567");
        }
        return digits;
    }

    static String url(String number, String fullName, String companyName, String email, String link) {
        String text = """
                Hello %s,

                %s has created a RentNest account for you. Open this link to choose your password:

                %s

                Your login email is %s
                The link works once, for 7 days. It is only for you, so please do not share it."""
                .formatted(fullName, companyName, link, email);
        return "https://wa.me/" + number + "?text="
                + URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
