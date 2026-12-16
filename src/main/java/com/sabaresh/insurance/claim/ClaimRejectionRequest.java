package com.sabaresh.insurance.claim;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ClaimRejectionRequest(
        @NotBlank @Size(min = 10, max = 1000) String reason
) {
}
