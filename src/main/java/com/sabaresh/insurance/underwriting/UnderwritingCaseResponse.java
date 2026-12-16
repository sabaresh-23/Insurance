package com.sabaresh.insurance.underwriting;

import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record UnderwritingCaseResponse(
        Long id,
        Long quoteId,
        String quoteNumber,
        UnderwritingCaseStatus status,
        BigDecimal riskScore,
        JsonNode assessmentResult,
        Instant assessedAt,
        List<UnderwritingDecisionResponse> decisionHistory,
        Instant createdAt,
        Instant updatedAt
) {
}
