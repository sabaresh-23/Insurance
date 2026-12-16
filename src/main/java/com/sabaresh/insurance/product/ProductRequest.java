package com.sabaresh.insurance.product;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record ProductRequest(
        @NotBlank
        @Size(max = 40)
        @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9_-]*", message = "must contain only letters, digits, hyphens, or underscores")
        String productCode,
        @NotBlank @Size(max = 160) String productName,
        @NotNull ProductType productType,
        @NotNull JsonNode coverageDetails,
        @NotNull JsonNode eligibilityRules,
        @NotNull JsonNode premiumConfiguration,
        @NotNull LocalDate effectiveFrom,
        LocalDate effectiveTo,
        @NotNull List<@Valid ProductCoverageRequest> coverages
) {
}
