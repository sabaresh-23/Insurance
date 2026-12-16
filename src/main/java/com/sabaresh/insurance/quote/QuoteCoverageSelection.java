package com.sabaresh.insurance.quote;

import java.math.BigDecimal;

public record QuoteCoverageSelection(
        Long coverageId,
        String coverageCode,
        String coverageName,
        boolean required,
        BigDecimal baseRate,
        BigDecimal limit
) {
}
