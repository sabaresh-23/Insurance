package com.sabaresh.insurance.integration;

import com.sabaresh.insurance.claim.ClaimStatus;

import java.time.Instant;

public record ExternalClaimAcknowledgement(
        String claimNumber,
        String policyNumber,
        ClaimStatus status,
        Instant receivedAt
) {
}
