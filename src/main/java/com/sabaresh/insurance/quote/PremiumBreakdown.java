package com.sabaresh.insurance.quote;

import java.math.BigDecimal;

public record PremiumBreakdown(
        String currency,
        long durationDays,
        BigDecimal basePremium,
        BigDecimal coveragePremium,
        BigDecimal riskLoading,
        BigDecimal additionalCharges,
        BigDecimal discountAmount,
        BigDecimal totalPremium
) {
}
