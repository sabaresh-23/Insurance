package com.sabaresh.insurance.claim;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ClaimRequest(
        @NotBlank @Size(max = 40) String policyNumber,
        @NotNull LocalDate incidentDate,
        @NotBlank @Size(min = 20, max = 2000) String description,
        @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal requestedAmount
) {
}
