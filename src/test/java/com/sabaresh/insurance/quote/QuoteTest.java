package com.sabaresh.insurance.quote;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.sabaresh.insurance.customer.Customer;
import com.sabaresh.insurance.product.InsuranceProduct;
import com.sabaresh.insurance.product.ProductType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuoteTest {

    @Test
    void pendingQuoteExpiresAtItsExpiryInstant() {
        Instant expiresAt = Instant.parse("2027-01-01T00:00:00Z");
        Quote quote = new Quote(
                new Customer("Alex", "Smith", "alex@example.com", null),
                new InsuranceProduct(
                        "AUTO-01",
                        "Automobile Protection",
                        ProductType.AUTO,
                        JsonNodeFactory.instance.objectNode(),
                        JsonNodeFactory.instance.objectNode(),
                        JsonNodeFactory.instance.objectNode(),
                        LocalDate.of(2026, 1, 1),
                        null
                ),
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31),
                expiresAt,
                new PremiumBreakdown(
                        "USD", 365, BigDecimal.ZERO, BigDecimal.ZERO,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
                ),
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.arrayNode()
        );

        assertFalse(quote.expireIfPast(expiresAt.minusNanos(1)));
        assertTrue(quote.expireIfPast(expiresAt));
        assertEquals(QuoteStatus.EXPIRED, quote.getStatus());
        assertFalse(quote.expireIfPast(expiresAt.plusSeconds(1)));
    }
}
