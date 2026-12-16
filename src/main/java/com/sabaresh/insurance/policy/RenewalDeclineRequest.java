package com.sabaresh.insurance.policy;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RenewalDeclineRequest(
        @NotBlank @Size(min = 10, max = 500) String reason
) {
}
