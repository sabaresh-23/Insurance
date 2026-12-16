package com.sabaresh.insurance.product;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record ProductCoverageRequest(
        @NotNull @Positive Long coverageId,
        boolean required,
        @NotNull @DecimalMin("0.000000") @Digits(integer = 6, fraction = 6) BigDecimal baseRate
) {
}
