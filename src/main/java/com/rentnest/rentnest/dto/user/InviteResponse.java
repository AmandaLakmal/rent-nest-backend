package com.rentnest.rentnest.dto.user;

/** @param whatsAppUrl opens WhatsApp with the message ready. Empty when the invite went by email. Never log it */
public record InviteResponse(UserResponse user, String whatsAppUrl) {
    /** Keeps the secret link out of logs. */
    @Override
    public String toString() {
        return "InviteResponse[user=" + user.id() + "]";
    }
}
