package com.sabaresh.insurance.policy;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record InsuredItemRequest(
        @NotBlank @Size(max = 64) String itemId,
        @NotBlank @Size(max = 64) String itemType,
        @NotBlank @Size(max = 200) String description,
        @NotNull @DecimalMin("0.01") BigDecimal insuredValue
) {
}
