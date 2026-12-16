package com.sabaresh.insurance.quote;

import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record QuoteResponse(
        Long id,
        String quoteNumber,
        Long customerId,
        String productCode,
        QuoteStatus status,
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        Instant expiresAt,
        String currency,
        long durationDays,
        BigDecimal basePremium,
        BigDecimal coveragePremium,
        BigDecimal riskLoading,
        BigDecimal additionalCharges,
        BigDecimal discountAmount,
        BigDecimal totalPremium,
        JsonNode riskInformation,
        JsonNode productSnapshot,
        List<SelectedCoverage> coverages,
        Instant createdAt
) {
}
