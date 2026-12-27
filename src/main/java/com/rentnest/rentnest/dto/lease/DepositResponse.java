package com.rentnest.rentnest.dto.lease;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record DepositResponse(BigDecimal deposit, BigDecimal deducted, BigDecimal left, List<Item> items) {
    public record Item(Long id, BigDecimal amount, String reason, String evidenceUrl, String createdBy,
            Instant createdAt) {
    }
}
