package com.sabaresh.insurance.claim;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ClaimSettlementRequest(
        @NotBlank @Size(min = 3, max = 100) String settlementReference
) {
}
