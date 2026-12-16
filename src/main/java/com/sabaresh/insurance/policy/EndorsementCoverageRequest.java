package com.sabaresh.insurance.policy;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record EndorsementCoverageRequest(
        @NotNull @Positive Long coverageId,
        @NotNull @DecimalMin("0.01") BigDecimal limit
) {
}
