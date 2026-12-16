package com.sabaresh.insurance.claim;

import java.math.BigDecimal;
import java.time.Instant;

public record ClaimTransactionResponse(
        ClaimTransactionType type,
        ClaimStatus claimStatus,
        BigDecimal amount,
        String description,
        String performedBy,
        Instant recordedAt
) {

    static ClaimTransactionResponse from(ClaimTransaction transaction) {
        return new ClaimTransactionResponse(
                transaction.getType(),
                transaction.getClaimStatus(),
                transaction.getAmount(),
                transaction.getDescription(),
                transaction.getPerformedBy(),
                transaction.getRecordedAt()
        );
    }
}
