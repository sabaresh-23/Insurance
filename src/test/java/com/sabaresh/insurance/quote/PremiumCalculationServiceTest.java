package com.sabaresh.insurance.quote;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sabaresh.insurance.product.InsuranceProduct;
import com.sabaresh.insurance.product.ProductType;
import com.sabaresh.insurance.shared.InvalidRequestException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PremiumCalculationServiceTest {

    private final PremiumCalculationService calculator = new PremiumCalculationService();

    @Test
    void calculatesAnnualPremiumFromCoveragesRiskChargesAndDiscount() {
        ObjectNode premiumConfiguration = JsonNodeFactory.instance.objectNode()
                .put("basePremium", new BigDecimal("120.00"))
                .put("currency", "USD")
                .put("discountRate", new BigDecimal("0.05"));
        premiumConfiguration.putObject("riskFactorRates")
                .put("claimsLastFiveYears", new BigDecimal("0.10"));
        premiumConfiguration.putObject("additionalCharges")
                .put("policyFee", new BigDecimal("10.00"));
        InsuranceProduct product = product(premiumConfiguration);
        ObjectNode riskInformation = JsonNodeFactory.instance.objectNode()
                .put("claimsLastFiveYears", 2);

        PremiumCalculationResult result = calculator.calculate(
                product,
                riskInformation,
                List.of(selection(new BigDecimal("1000.00"), new BigDecimal("0.080000"))),
                365
        );

        assertEquals(new BigDecimal("120.00"), result.breakdown().basePremium());
        assertEquals(new BigDecimal("80.00"), result.breakdown().coveragePremium());
        assertEquals(new BigDecimal("24.00"), result.breakdown().riskLoading());
        assertEquals(new BigDecimal("10.00"), result.breakdown().additionalCharges());
        assertEquals(new BigDecimal("11.70"), result.breakdown().discountAmount());
        assertEquals(new BigDecimal("222.30"), result.breakdown().totalPremium());
        assertEquals("USD", result.breakdown().currency());
    }

    @Test
    void proratesTermPremiumAndRendersCoverageAmountConsistently() {
        InsuranceProduct product = product(JsonNodeFactory.instance.objectNode()
                .put("basePremium", new BigDecimal("365"))
                .put("currency", "USD"));

        PremiumCalculationResult result = calculator.calculate(
                product,
                JsonNodeFactory.instance.objectNode(),
                List.of(
                        selection(new BigDecimal("100.00"), new BigDecimal("0.100000")),
                        selection(new BigDecimal("100.00"), new BigDecimal("0.100000"))
                ),
                182
        );

        assertEquals(new BigDecimal("182.00"), result.breakdown().basePremium());
        assertEquals(new BigDecimal("9.98"), result.breakdown().coveragePremium());
        assertEquals(result.breakdown().coveragePremium(),
                result.coverages().stream().map(SelectedCoverage::premium).reduce(BigDecimal.ZERO, BigDecimal::add));
        assertEquals(new BigDecimal("191.98"), result.breakdown().totalPremium());
    }

    @Test
    void rejectsMissingConfiguredRiskInformation() {
        ObjectNode premiumConfiguration = JsonNodeFactory.instance.objectNode()
                .put("basePremium", new BigDecimal("100"))
                .put("currency", "USD");
        premiumConfiguration.putObject("riskFactorRates")
                .put("claimsLastFiveYears", new BigDecimal("0.10"));

        assertThrows(InvalidRequestException.class, () -> calculator.calculate(
                product(premiumConfiguration),
                JsonNodeFactory.instance.objectNode(),
                List.of(selection(new BigDecimal("100.00"), BigDecimal.ZERO)),
                365
        ));
    }

    @Test
    void rejectsDiscountsAboveOneHundredPercent() {
        ObjectNode premiumConfiguration = JsonNodeFactory.instance.objectNode()
                .put("basePremium", new BigDecimal("100"))
                .put("currency", "USD")
                .put("discountRate", new BigDecimal("1.01"));

        assertThrows(InvalidRequestException.class, () -> calculator.calculate(
                product(premiumConfiguration),
                JsonNodeFactory.instance.objectNode(),
                List.of(selection(new BigDecimal("100.00"), BigDecimal.ZERO)),
                365
        ));
    }

    @Test
    void rejectsAmountsLargerThanThePersistedDecimalRange() {
        InsuranceProduct product = product(JsonNodeFactory.instance.objectNode()
                .put("basePremium", new BigDecimal("100000000000000000000"))
                .put("currency", "USD"));

        assertThrows(InvalidRequestException.class, () -> calculator.calculate(
                product,
                JsonNodeFactory.instance.objectNode(),
                List.of(),
                365
        ));
    }

    private InsuranceProduct product(ObjectNode premiumConfiguration) {
        return new InsuranceProduct(
                "AUTO-01",
                "Automobile Protection",
                ProductType.AUTO,
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(),
                premiumConfiguration,
                LocalDate.of(2026, 1, 1),
                null
        );
    }

    private QuoteCoverageSelection selection(BigDecimal limit, BigDecimal rate) {
        return new QuoteCoverageSelection(1L, "LIABILITY", "Liability", false, rate, limit);
    }
}
