package com.sabaresh.insurance.product;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CoverageRequest(
        @NotBlank
        @Size(max = 40)
        @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9_-]*", message = "must contain only letters, digits, hyphens, or underscores")
        String coverageCode,
        @NotBlank @Size(max = 160) String coverageName,
        @Size(max = 1000) String description
) {
}
