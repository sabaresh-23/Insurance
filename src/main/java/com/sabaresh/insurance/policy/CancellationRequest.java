package com.sabaresh.insurance.policy;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CancellationRequest(
        @NotNull LocalDate effectiveDate,
        @NotBlank @Size(min = 10, max = 500) String reason
) {
}
