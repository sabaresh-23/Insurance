package com.sabaresh.insurance.policy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record CancellationResponse(
        String cancellationNumber,
        String policyNumber,
        LocalDate effectiveDate,
        CancellationStatus status,
        String reason,
        BigDecimal estimatedRefund,
        String requestedBy,
        Instant createdAt
) {

    static CancellationResponse from(Cancellation cancellation) {
        return new CancellationResponse(
                cancellation.getCancellationNumber(),
                cancellation.getPolicy().getPolicyNumber(),
                cancellation.getEffectiveDate(),
                cancellation.getStatus(),
                cancellation.getReason(),
                cancellation.getRefundAmount(),
                cancellation.getRequestedBy(),
                cancellation.getCreatedAt()
        );
    }
}
