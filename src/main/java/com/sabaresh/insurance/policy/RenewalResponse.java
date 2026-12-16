package com.sabaresh.insurance.policy;

import com.sabaresh.insurance.quote.PremiumBreakdown;

import java.time.Instant;
import java.time.LocalDate;

public record RenewalResponse(
        String renewalNumber,
        String policyNumber,
        String renewedPolicyNumber,
        int sourceVersionNumber,
        RenewalStatus status,
        LocalDate expiresOn,
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        PremiumBreakdown premium,
        String decisionReason,
        String createdBy,
        Instant createdAt
) {

    static RenewalResponse from(Renewal renewal) {
        return new RenewalResponse(
                renewal.getRenewalNumber(),
                renewal.getPolicy().getPolicyNumber(),
                renewal.getRenewedPolicy() == null ? null : renewal.getRenewedPolicy().getPolicyNumber(),
                renewal.getSourceVersionNumber(),
                renewal.getStatus(),
                renewal.getExpiresOn(),
                renewal.getEffectiveFrom(),
                renewal.getEffectiveTo(),
                new PremiumBreakdown(
                        renewal.getCurrency(),
                        renewal.getDurationDays(),
                        renewal.getBasePremium(),
                        renewal.getCoveragePremium(),
                        renewal.getRiskLoading(),
                        renewal.getAdditionalCharges(),
                        renewal.getDiscountAmount(),
                        renewal.getTotalPremium()
                ),
                renewal.getDecisionReason(),
                renewal.getCreatedBy(),
                renewal.getCreatedAt()
        );
    }
}
