package com.sabaresh.insurance.quote;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;
import java.util.List;

public record QuoteRequest(
        @NotNull @Positive Long customerId,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9_-]{0,39}") String productCode,
        @NotNull LocalDate effectiveFrom,
        @NotNull LocalDate effectiveTo,
        @NotNull JsonNode riskInformation,
        @NotEmpty List<@Valid QuoteCoverageRequest> coverages
) {
}
