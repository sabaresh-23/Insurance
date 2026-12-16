package com.sabaresh.insurance.quote;

import java.util.List;

public record PremiumCalculationResult(
        PremiumBreakdown breakdown,
        List<SelectedCoverage> coverages
) {
}
