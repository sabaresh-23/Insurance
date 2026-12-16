package com.sabaresh.insurance.policy;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.sabaresh.insurance.customer.Customer;
import com.sabaresh.insurance.product.InsuranceProduct;
import com.sabaresh.insurance.product.ProductType;
import com.sabaresh.insurance.quote.PremiumBreakdown;
import com.sabaresh.insurance.quote.Quote;
import com.sabaresh.insurance.shared.InvalidStateTransitionException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PolicyTest {

    @Test
    void policyCanActivateOnTheInclusiveFirstCoverageDate() {
        LocalDate effectiveFrom = LocalDate.of(2026, 12, 16);
        Policy policy = policy(effectiveFrom, effectiveFrom.plusDays(30), PolicyStatus.BOUND);

        policy.activate(effectiveFrom);

        assertEquals(PolicyStatus.ACTIVE, policy.getStatus());
    }

    @Test
    void policyCannotExpireOnItsInclusiveLastCoverageDate() {
        LocalDate effectiveTo = LocalDate.of(2026, 12, 16);
        Policy policy = policy(effectiveTo.minusDays(30), effectiveTo, PolicyStatus.ACTIVE);

        assertThrows(InvalidStateTransitionException.class, () -> policy.expire(effectiveTo));

        policy.expire(effectiveTo.plusDays(1));
        assertEquals(PolicyStatus.EXPIRED, policy.getStatus());
    }

    private Policy policy(LocalDate effectiveFrom, LocalDate effectiveTo, PolicyStatus status) {
        Quote quote = new Quote(
                new Customer("Sam", "Lee", "sam@example.com", null),
                new InsuranceProduct(
                        "AUTO-01",
                        "Automobile Protection",
                        ProductType.AUTO,
                        JsonNodeFactory.instance.objectNode(),
                        JsonNodeFactory.instance.objectNode(),
                        JsonNodeFactory.instance.objectNode(),
                        effectiveFrom.minusDays(1),
                        null
                ),
                effectiveFrom,
                effectiveTo,
                Instant.now().plusSeconds(3600),
                new PremiumBreakdown(
                        "USD", 31, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
                ),
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.arrayNode()
        );
        return new Policy(quote, status, Instant.now());
    }
}
