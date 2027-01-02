package com.rentnest.rentnest.dto.lease;

import com.rentnest.rentnest.entity.enums.DepositMethod;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** @param receivedOn empty while the deposit has not arrived */
public record DepositResponse(BigDecimal deposit, LocalDate receivedOn, DepositMethod method, BigDecimal deducted,
        BigDecimal left, List<Item> items) {
    public record Item(Long id, BigDecimal amount, String reason, String evidenceUrl, String createdBy,
            Instant createdAt) {
    }
}
