package com.sabaresh.insurance.quote;

import java.math.BigDecimal;

public record SelectedCoverage(
        Long coverageId,
        String coverageCode,
        String coverageName,
        boolean required,
        BigDecimal baseRate,
        BigDecimal limit,
        BigDecimal premium
) {
}
