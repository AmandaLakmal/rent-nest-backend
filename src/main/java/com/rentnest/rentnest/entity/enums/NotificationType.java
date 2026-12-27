package com.rentnest.rentnest.entity.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum NotificationType {
    RENT_DUE_SOON(true), RENT_DUE_TODAY(true), RENT_LATE(true), LEASE_ENDING(true),
    SLIP_RECEIVED(false), PAYMENT_CONFIRMED(false), PAYMENT_REJECTED(false),
    REPAIR_REPORTED(false), REPAIR_ASSIGNED(false), REPAIR_REOPENED(false), REPAIR_FIXED(false),
    REPAIR_CLOSED(false);

    /** Reminders are planned by the daily job and sent only during the day. Others follow an action at once. */
    private final boolean reminder;
}
