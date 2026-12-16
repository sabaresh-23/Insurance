package com.sabaresh.insurance.claim;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record ClaimResponse(
        Long id,
        String claimNumber,
        String policyNumber,
        Long customerId,
        ClaimStatus status,
        LocalDate incidentDate,
        String description,
        BigDecimal requestedAmount,
        BigDecimal approvedAmount,
        Instant createdAt,
        Instant updatedAt
) {

    static ClaimResponse from(Claim claim) {
        return new ClaimResponse(
                claim.getId(),
                claim.getClaimNumber(),
                claim.getPolicy().getPolicyNumber(),
                claim.getPolicy().getCustomer().getId(),
                claim.getStatus(),
                claim.getIncidentDate(),
                claim.getDescription(),
                claim.getRequestedAmount(),
                claim.getApprovedAmount(),
                claim.getCreatedAt(),
                claim.getUpdatedAt()
        );
    }
}
