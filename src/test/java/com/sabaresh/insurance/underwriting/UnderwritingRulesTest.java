package com.sabaresh.insurance.underwriting;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sabaresh.insurance.shared.InvalidRequestException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UnderwritingRulesTest {

    private final UnderwritingRules rules = new UnderwritingRules();

    @Test
    void approvesWhenConfiguredEligibilityRulesAreSatisfied() {
        ObjectNode eligibility = JsonNodeFactory.instance.objectNode()
                .put("minimumDriverAge", 18)
                .put("maximumClaimsLastFiveYears", 1);
        ObjectNode risk = JsonNodeFactory.instance.objectNode()
                .put("driverAge", 35)
                .put("claimsLastFiveYears", 0);

        UnderwritingEvaluation result = rules.evaluate(eligibility, risk);

        assertEquals(UnderwritingOutcome.APPROVE, result.outcome());
        assertEquals(BigDecimal.ZERO.setScale(2), result.riskScore());
        assertEquals(0, result.reasons().size());
    }

    @Test
    void declinesWhenAnyHardEligibilityLimitIsBreached() {
        ObjectNode eligibility = JsonNodeFactory.instance.objectNode()
                .put("minimumDriverAge", 18)
                .put("maximumClaimsLastFiveYears", 1)
                .put("maximumInsuredValue", new BigDecimal("50000"));
        ObjectNode risk = JsonNodeFactory.instance.objectNode()
                .put("driverAge", 17)
                .put("claimsLastFiveYears", 2)
                .put("insuredValue", new BigDecimal("60000"));

        UnderwritingEvaluation result = rules.evaluate(eligibility, risk);

        assertEquals(UnderwritingOutcome.DECLINE, result.outcome());
        assertEquals(3, result.reasons().size());
    }

    @Test
    void refersForMissingConfiguredAnswersAndReportsTheQuestion() {
        ObjectNode eligibility = JsonNodeFactory.instance.objectNode();
        eligibility.putArray("requiredQuestions")
                .add("priorFraud")
                .add("hasRepairedDamage");
        ObjectNode answers = JsonNodeFactory.instance.objectNode()
                .put("priorFraud", false);
        ObjectNode risk = JsonNodeFactory.instance.objectNode().set("questions", answers);

        UnderwritingEvaluation result = rules.evaluate(eligibility, risk);

        assertEquals(UnderwritingOutcome.REFER, result.outcome());
        assertEquals(java.util.List.of("hasRepairedDamage"), result.missingQuestions());
    }

    @Test
    void refersWhenConfiguredRiskScoreThresholdIsReached() {
        ObjectNode eligibility = JsonNodeFactory.instance.objectNode()
                .put("manualReviewScore", new BigDecimal("40"));
        eligibility.putObject("riskScoreWeights")
                .put("claimsLastFiveYears", new BigDecimal("20"));
        ObjectNode risk = JsonNodeFactory.instance.objectNode()
                .put("claimsLastFiveYears", 2);

        UnderwritingEvaluation result = rules.evaluate(eligibility, risk);

        assertEquals(UnderwritingOutcome.REFER, result.outcome());
        assertEquals(new BigDecimal("40.00"), result.riskScore());
    }

    @Test
    void missingRequiredRiskFactorsAreReferredRatherThanSilentlyTreatedAsZero() {
        ObjectNode eligibility = JsonNodeFactory.instance.objectNode()
                .put("maximumClaimsLastFiveYears", 2);

        UnderwritingEvaluation result = rules.evaluate(eligibility, JsonNodeFactory.instance.objectNode());

        assertEquals(UnderwritingOutcome.REFER, result.outcome());
        assertEquals(java.util.List.of("claimsLastFiveYears"), result.missingQuestions());
    }

    @Test
    void rejectsInvalidProductRuleConfiguration() {
        ObjectNode eligibility = JsonNodeFactory.instance.objectNode()
                .put("minimumDriverAge", 80)
                .put("maximumDriverAge", 18);

        assertThrows(InvalidRequestException.class,
                () -> rules.evaluate(eligibility, JsonNodeFactory.instance.objectNode()));
    }
}
