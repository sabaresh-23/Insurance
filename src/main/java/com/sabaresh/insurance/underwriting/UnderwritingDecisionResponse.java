package com.sabaresh.insurance.underwriting;

import java.time.Instant;

public record UnderwritingDecisionResponse(
        Long id,
        UnderwritingDecisionType decisionType,
        String reason,
        String decidedBy,
        Instant createdAt
) {
    static UnderwritingDecisionResponse from(UnderwritingDecision decision) {
        return new UnderwritingDecisionResponse(
                decision.getId(),
                decision.getDecisionType(),
                decision.getReason(),
                decision.getDecidedBy(),
                decision.getCreatedAt()
        );
    }
}
