package com.sabaresh.insurance.integration;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExternalClaimNotice(
        String policyNumber,
        LocalDate incidentDate,
        String description,
        BigDecimal requestedAmount,
        String currency
) {
}
