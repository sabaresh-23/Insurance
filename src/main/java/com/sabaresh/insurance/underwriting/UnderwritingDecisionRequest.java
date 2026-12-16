package com.sabaresh.insurance.underwriting;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UnderwritingDecisionRequest(
        @NotBlank @Size(min = 10, max = 2000) String reason
) {
}
