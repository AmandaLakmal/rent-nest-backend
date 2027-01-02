package com.rentnest.rentnest.dto.user;

import com.rentnest.rentnest.entity.enums.InviteMethod;
import jakarta.validation.constraints.NotNull;

public record InviteRequest(@NotNull(message = "Choose email or WhatsApp") InviteMethod sendBy) {
}
