package com.sabaresh.insurance.policy;

import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record PolicyResponse(
        Long id,
        String policyNumber,
        Long quoteId,
        String quoteNumber,
        String renewedFromPolicyNumber,
        Long customerId,
        String productCode,
        PolicyStatus status,
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        int durationDays,
        String currency,
        BigDecimal basePremium,
        BigDecimal coveragePremium,
        BigDecimal riskLoading,
        BigDecimal additionalCharges,
        BigDecimal discountAmount,
        BigDecimal totalPremium,
        JsonNode productSnapshot,
        JsonNode coverages,
        JsonNode insuredDetails,
        JsonNode insuredItems,
        Instant issuedAt,
        Instant createdAt,
        Instant updatedAt
) {

    static PolicyResponse from(Policy policy) {
        return new PolicyResponse(
                policy.getId(),
                policy.getPolicyNumber(),
                policy.getSourceQuote() == null ? null : policy.getSourceQuote().getId(),
                policy.getSourceQuote() == null ? null : policy.getSourceQuote().getQuoteNumber(),
                policy.getRenewedFromPolicy() == null
                        ? null
                        : policy.getRenewedFromPolicy().getPolicyNumber(),
                policy.getCustomer().getId(),
                policy.getProduct().getProductCode(),
                policy.getStatus(),
                policy.getEffectiveFrom(),
                policy.getEffectiveTo(),
                policy.getDurationDays(),
                policy.getCurrency(),
                policy.getBasePremium(),
                policy.getCoveragePremium(),
                policy.getRiskLoading(),
                policy.getAdditionalCharges(),
                policy.getDiscountAmount(),
                policy.getTotalPremium(),
                policy.getProductSnapshot(),
                policy.getSelectedCoverages(),
                policy.getInsuredDetails(),
                policy.getInsuredItems(),
                policy.getIssuedAt(),
                policy.getCreatedAt(),
                policy.getUpdatedAt()
        );
    }
}
