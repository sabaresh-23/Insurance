package com.sabaresh.insurance.policy;

import java.time.Instant;
import java.time.LocalDate;

public record PolicyTransactionResponse(
        Long id,
        PolicyTransactionType transactionType,
        LocalDate effectiveOn,
        String description,
        String performedBy,
        Instant recordedAt
) {

    static PolicyTransactionResponse from(PolicyTransaction transaction) {
        return new PolicyTransactionResponse(
                transaction.getId(),
                transaction.getTransactionType(),
                transaction.getEffectiveOn(),
                transaction.getDescription(),
                transaction.getPerformedBy(),
                transaction.getRecordedAt()
        );
    }
}
