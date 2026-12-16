package com.sabaresh.insurance.policy;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PolicyIssueRequest(
        @NotNull @Positive Long quoteId
) {
}
