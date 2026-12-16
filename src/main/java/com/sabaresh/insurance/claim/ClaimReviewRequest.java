package com.sabaresh.insurance.claim;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ClaimReviewRequest(
        @NotBlank @Size(min = 10, max = 1000) String note
) {
}
