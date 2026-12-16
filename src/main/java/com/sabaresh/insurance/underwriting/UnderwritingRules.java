package com.sabaresh.insurance.underwriting;

import com.fasterxml.jackson.databind.JsonNode;
import com.sabaresh.insurance.shared.InvalidRequestException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class UnderwritingRules {

    private static final BigDecimal MAX_DATABASE_SCORE = new BigDecimal("99999999.99");

    public UnderwritingEvaluation evaluate(JsonNode eligibilityRules, JsonNode riskInformation) {
        requireObject(eligibilityRules, "eligibilityRules");
        requireObject(riskInformation, "riskInformation");

        List<UnderwritingReason> reasons = new ArrayList<>();
        List<String> missingQuestions = new ArrayList<>();
        EvaluationState state = new EvaluationState();

        Integer minimumDriverAge = optionalInteger(eligibilityRules, "minimumDriverAge");
        Integer maximumDriverAge = optionalInteger(eligibilityRules, "maximumDriverAge");
        if (minimumDriverAge != null && maximumDriverAge != null && minimumDriverAge > maximumDriverAge) {
            throw new InvalidRequestException("minimumDriverAge cannot exceed maximumDriverAge");
        }
        evaluateIntegerEligibility(
                riskInformation,
                "driverAge",
                minimumDriverAge,
                maximumDriverAge,
                "DRIVER_AGE",
                "Driver age is outside the product's eligible range",
                reasons,
                missingQuestions,
                state
        );

        Integer maximumClaims = optionalInteger(eligibilityRules, "maximumClaimsLastFiveYears");
        evaluateClaimsEligibility(riskInformation, maximumClaims, reasons, missingQuestions, state);

        BigDecimal maximumInsuredValue = optionalDecimal(eligibilityRules, "maximumInsuredValue");
        if (maximumInsuredValue != null) {
            BigDecimal insuredValue = optionalRiskDecimal(
                    riskInformation,
                    "insuredValue",
                    reasons,
                    missingQuestions,
                    state
            );
            if (insuredValue != null && insuredValue.compareTo(maximumInsuredValue) > 0) {
                state.declined = true;
                reasons.add(new UnderwritingReason(
                        "INSURED_VALUE_EXCEEDS_LIMIT",
                        "Insured value exceeds the product eligibility limit"
                ));
            }
        }

        BigDecimal riskScore = calculateRiskScore(
                eligibilityRules.path("riskScoreWeights"),
                riskInformation,
                reasons,
                missingQuestions,
                state
        );

        evaluateManualReviewRules(
                eligibilityRules.path("manualReview"),
                riskInformation,
                reasons,
                missingQuestions,
                state
        );
        BigDecimal manualReviewScore = optionalDecimal(eligibilityRules, "manualReviewScore");
        if (manualReviewScore != null && riskScore.compareTo(manualReviewScore) >= 0) {
            state.manualReview = true;
            reasons.add(new UnderwritingReason(
                    "RISK_SCORE_REQUIRES_REVIEW",
                    "Risk score meets the product's manual review threshold"
            ));
        }
        collectMissingQuestions(eligibilityRules, riskInformation, reasons, missingQuestions, state);

        UnderwritingOutcome outcome = state.declined
                ? UnderwritingOutcome.DECLINE
                : state.manualReview ? UnderwritingOutcome.REFER : UnderwritingOutcome.APPROVE;
        return new UnderwritingEvaluation(
                outcome,
                riskScore.setScale(2, RoundingMode.HALF_UP),
                List.copyOf(reasons),
                List.copyOf(new LinkedHashSet<>(missingQuestions))
        );
    }

    private void evaluateIntegerEligibility(
            JsonNode riskInformation,
            String riskField,
            Integer minimum,
            Integer maximum,
            String reasonCode,
            String reasonDescription,
            List<UnderwritingReason> reasons,
            List<String> missingQuestions,
            EvaluationState state
    ) {
        if (minimum == null && maximum == null) {
            return;
        }
        Integer value = optionalRiskInteger(riskInformation, riskField, reasons, missingQuestions, state);
        if (value != null && ((minimum != null && value < minimum) || (maximum != null && value > maximum))) {
            state.declined = true;
            reasons.add(new UnderwritingReason(reasonCode, reasonDescription));
        }
    }

    private void evaluateClaimsEligibility(
            JsonNode riskInformation,
            Integer maximumClaims,
            List<UnderwritingReason> reasons,
            List<String> missingQuestions,
            EvaluationState state
    ) {
        if (maximumClaims == null) {
            return;
        }
        Integer claims = optionalRiskInteger(
                riskInformation,
                "claimsLastFiveYears",
                reasons,
                missingQuestions,
                state
        );
        if (claims != null && claims > maximumClaims) {
            state.declined = true;
            reasons.add(new UnderwritingReason(
                    "CLAIMS_EXCEED_LIMIT",
                    "Claims history exceeds the product eligibility limit"
            ));
        }
    }

    private BigDecimal calculateRiskScore(
            JsonNode weights,
            JsonNode riskInformation,
            List<UnderwritingReason> reasons,
            List<String> missingQuestions,
            EvaluationState state
    ) {
        if (weights.isMissingNode() || weights.isNull()) {
            return BigDecimal.ZERO;
        }
        requireObject(weights, "riskScoreWeights");

        BigDecimal score = BigDecimal.ZERO;
        var fields = weights.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            BigDecimal weight = nonNegativeDecimal(entry.getValue(), "riskScoreWeights." + entry.getKey());
            BigDecimal value = optionalRiskDecimal(
                    riskInformation,
                    entry.getKey(),
                    reasons,
                    missingQuestions,
                    state
            );
            if (value != null) {
                score = score.add(value.multiply(weight));
            }
        }
        if (score.compareTo(MAX_DATABASE_SCORE) > 0) {
            throw new InvalidRequestException("Calculated underwriting risk score exceeds the supported range");
        }
        return score;
    }

    private void evaluateManualReviewRules(
            JsonNode manualReviewRules,
            JsonNode riskInformation,
            List<UnderwritingReason> reasons,
            List<String> missingQuestions,
            EvaluationState state
    ) {
        if (manualReviewRules.isMissingNode() || manualReviewRules.isNull()) {
            return;
        }
        requireObject(manualReviewRules, "manualReview");
        Integer claimsThreshold = optionalInteger(manualReviewRules, "claimsLastFiveYearsAtLeast");
        if (claimsThreshold != null) {
            Integer claims = optionalRiskInteger(
                    riskInformation,
                    "claimsLastFiveYears",
                    reasons,
                    missingQuestions,
                    state
            );
            if (claims != null && claims >= claimsThreshold) {
                refer(reasons, state, "CLAIMS_REQUIRE_REVIEW", "Claims history requires manual review");
            }
        }

        BigDecimal insuredValueThreshold = optionalDecimal(manualReviewRules, "insuredValueAbove");
        if (insuredValueThreshold != null) {
            BigDecimal insuredValue = optionalRiskDecimal(
                    riskInformation,
                    "insuredValue",
                    reasons,
                    missingQuestions,
                    state
            );
            if (insuredValue != null && insuredValue.compareTo(insuredValueThreshold) > 0) {
                refer(reasons, state, "INSURED_VALUE_REQUIRES_REVIEW", "Insured value requires manual review");
            }
        }
    }

    private void collectMissingQuestions(
            JsonNode eligibilityRules,
            JsonNode riskInformation,
            List<UnderwritingReason> reasons,
            List<String> missingQuestions,
            EvaluationState state
    ) {
        JsonNode requiredQuestions = eligibilityRules.get("requiredQuestions");
        if (requiredQuestions == null) {
            return;
        }
        if (!requiredQuestions.isArray()) {
            throw new InvalidRequestException("requiredQuestions must be an array");
        }
        JsonNode answers = riskInformation.path("questions");
        for (JsonNode question : requiredQuestions) {
            if (!question.isTextual() || question.textValue().isBlank()) {
                throw new InvalidRequestException("requiredQuestions entries must be non-empty strings");
            }
            String questionKey = question.textValue();
            JsonNode answer = answers.get(questionKey);
            if (answer == null || answer.isNull()) {
                missingQuestions.add(questionKey);
                refer(reasons, state, "QUESTION_RESPONSE_REQUIRED",
                        "Required underwriting question is unanswered: " + questionKey);
            }
        }
    }

    private Integer optionalInteger(JsonNode object, String field) {
        JsonNode value = object.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isIntegralNumber() || !value.canConvertToInt() || value.intValue() < 0) {
            throw new InvalidRequestException(field + " must be a non-negative integer");
        }
        return value.intValue();
    }

    private BigDecimal optionalDecimal(JsonNode object, String field) {
        JsonNode value = object.get(field);
        return value == null || value.isNull() ? null : nonNegativeDecimal(value, field);
    }

    private BigDecimal nonNegativeDecimal(JsonNode value, String field) {
        if (!value.isNumber() || value.decimalValue().signum() < 0) {
            throw new InvalidRequestException(field + " must be a non-negative number");
        }
        return value.decimalValue();
    }

    private Integer optionalRiskInteger(
            JsonNode riskInformation,
            String field,
            List<UnderwritingReason> reasons,
            List<String> missingQuestions,
            EvaluationState state
    ) {
        JsonNode value = riskInformation.get(field);
        if (value == null || value.isNull()) {
            missingQuestions.add(field);
            refer(reasons, state, "RISK_INFORMATION_REQUIRED", "Risk information is missing: " + field);
            return null;
        }
        if (!value.isIntegralNumber() || !value.canConvertToInt() || value.intValue() < 0) {
            throw new InvalidRequestException("Risk information " + field + " must be a non-negative integer");
        }
        return value.intValue();
    }

    private BigDecimal optionalRiskDecimal(
            JsonNode riskInformation,
            String field,
            List<UnderwritingReason> reasons,
            List<String> missingQuestions,
            EvaluationState state
    ) {
        JsonNode value = riskInformation.get(field);
        if (value == null || value.isNull()) {
            missingQuestions.add(field);
            refer(reasons, state, "RISK_INFORMATION_REQUIRED", "Risk information is missing: " + field);
            return null;
        }
        return nonNegativeDecimal(value, "riskInformation." + field);
    }

    private void refer(
            List<UnderwritingReason> reasons,
            EvaluationState state,
            String code,
            String description
    ) {
        state.manualReview = true;
        reasons.add(new UnderwritingReason(code, description));
    }

    private static final class EvaluationState {
        private boolean declined;
        private boolean manualReview;
    }

    private void requireObject(JsonNode value, String field) {
        if (value == null || !value.isObject()) {
            throw new InvalidRequestException(field + " must be a JSON object");
        }
    }
}
