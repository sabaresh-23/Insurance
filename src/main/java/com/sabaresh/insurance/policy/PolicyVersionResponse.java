package com.sabaresh.insurance.policy;

import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record PolicyVersionResponse(
        int versionNumber,
        LocalDate effectiveFrom,
        JsonNode insuredDetails,
        JsonNode coverages,
        JsonNode insuredItems,
        String currency,
        BigDecimal basePremium,
        BigDecimal coveragePremium,
        BigDecimal riskLoading,
        BigDecimal additionalCharges,
        BigDecimal discountAmount,
        BigDecimal totalPremium,
        Instant createdAt
) {

    static PolicyVersionResponse from(PolicyVersion version) {
        return new PolicyVersionResponse(
                version.getVersionNumber(),
                version.getEffectiveFrom(),
                version.getInsuredDetails(),
                version.getSelectedCoverages(),
                version.getInsuredItems(),
                version.getCurrency(),
                version.getBasePremium(),
                version.getCoveragePremium(),
                version.getRiskLoading(),
                version.getAdditionalCharges(),
                version.getDiscountAmount(),
                version.getTotalPremium(),
                version.getCreatedAt()
        );
    }
}
