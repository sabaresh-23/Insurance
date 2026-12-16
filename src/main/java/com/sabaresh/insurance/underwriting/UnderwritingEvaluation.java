package com.sabaresh.insurance.underwriting;

import java.math.BigDecimal;
import java.util.List;

public record UnderwritingEvaluation(
        UnderwritingOutcome outcome,
        BigDecimal riskScore,
        List<UnderwritingReason> reasons,
        List<String> missingQuestions
) {
}
