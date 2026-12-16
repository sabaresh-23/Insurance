package com.sabaresh.insurance.product;

import java.math.BigDecimal;

public record ProductCoverageResponse(
        Long coverageId,
        String coverageCode,
        String coverageName,
        boolean required,
        BigDecimal baseRate
) {
    static ProductCoverageResponse from(ProductCoverage productCoverage) {
        Coverage coverage = productCoverage.getCoverage();
        return new ProductCoverageResponse(
                coverage.getId(),
                coverage.getCoverageCode(),
                coverage.getCoverageName(),
                productCoverage.isRequired(),
                productCoverage.getBaseRate()
        );
    }
}
