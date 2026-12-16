package com.sabaresh.insurance.policy;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.sabaresh.insurance.customer.Customer;
import com.sabaresh.insurance.product.InsuranceProduct;
import com.sabaresh.insurance.product.ProductType;
import com.sabaresh.insurance.quote.PremiumBreakdown;
import com.sabaresh.insurance.quote.Quote;
import com.sabaresh.insurance.quote.SelectedCoverage;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

final class PolicyWorkflowTestFixtures {

    private PolicyWorkflowTestFixtures() {
    }

    static Fixture activePolicy() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        InsuranceProduct product = new InsuranceProduct(
                "AUTO-RENEW",
                "Automobile Protection",
                ProductType.AUTO,
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode()
                        .put("basePremium", new BigDecimal("100.00"))
                        .put("currency", "USD"),
                today.minusDays(1),
                null
        );
        ArrayNode coverages = JsonNodeFactory.instance.arrayNode();
        coverages.addObject()
                .put("coverageId", 5)
                .put("coverageCode", "LIABILITY")
                .put("coverageName", "Liability")
                .put("required", true)
                .put("baseRate", new BigDecimal("0.100000"))
                .put("limit", new BigDecimal("1000.00"))
                .put("premium", new BigDecimal("100.00"));
        PremiumBreakdown premium = new PremiumBreakdown(
                "USD",
                365,
                new BigDecimal("100.00"),
                new BigDecimal("100.00"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("200.00")
        );
        Quote quote = new Quote(
                new Customer("Taylor", "Jordan", "taylor@example.com", null),
                product,
                today,
                today.plusDays(364),
                Instant.now().plusSeconds(3600),
                premium,
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(),
                coverages
        );
        Policy policy = new Policy(quote, PolicyStatus.ACTIVE, Instant.now());
        ReflectionTestUtils.setField(policy, "id", 1L);
        List<SelectedCoverage> selected = List.of(new SelectedCoverage(
                5L,
                "LIABILITY",
                "Liability",
                true,
                new BigDecimal("0.100000"),
                new BigDecimal("1000.00"),
                new BigDecimal("100.00")
        ));
        PolicyVersion version = new PolicyVersion(
                policy,
                1,
                policy.getEffectiveFrom(),
                policy.getInsuredDetails(),
                new com.fasterxml.jackson.databind.ObjectMapper().valueToTree(selected),
                policy.getInsuredItems(),
                policy.getRiskInformation(),
                "USD",
                premium.basePremium(),
                premium.coveragePremium(),
                premium.riskLoading(),
                premium.additionalCharges(),
                premium.discountAmount(),
                premium.totalPremium()
        );
        return new Fixture(policy, version);
    }

    record Fixture(Policy policy, PolicyVersion version) {
    }
}
