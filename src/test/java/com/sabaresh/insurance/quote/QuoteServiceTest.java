package com.sabaresh.insurance.quote;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sabaresh.insurance.customer.Customer;
import com.sabaresh.insurance.customer.CustomerRepository;
import com.sabaresh.insurance.product.Coverage;
import com.sabaresh.insurance.product.InsuranceProduct;
import com.sabaresh.insurance.product.InsuranceProductRepository;
import com.sabaresh.insurance.product.ProductCoverage;
import com.sabaresh.insurance.product.ProductCoverageRepository;
import com.sabaresh.insurance.product.ProductType;
import com.sabaresh.insurance.shared.InvalidRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class QuoteServiceTest {

    private QuoteRepository quoteRepository;
    private CustomerRepository customerRepository;
    private InsuranceProductRepository productRepository;
    private ProductCoverageRepository productCoverageRepository;
    private QuoteService quoteService;
    private Customer customer;
    private InsuranceProduct product;
    private ProductCoverage coverage;

    @BeforeEach
    void setUp() {
        quoteRepository = mock(QuoteRepository.class);
        customerRepository = mock(CustomerRepository.class);
        productRepository = mock(InsuranceProductRepository.class);
        productCoverageRepository = mock(ProductCoverageRepository.class);
        quoteService = new QuoteService(
                quoteRepository,
                customerRepository,
                productRepository,
                productCoverageRepository,
                new PremiumCalculationService(),
                new ObjectMapper()
        );

        customer = new Customer("Alex", "Smith", "alex@example.com", null);
        ReflectionTestUtils.setField(customer, "id", 7L);
        ObjectNode premiumConfiguration = JsonNodeFactory.instance.objectNode()
                .put("basePremium", new BigDecimal("100.00"))
                .put("currency", "USD");
        product = new InsuranceProduct(
                "AUTO-01",
                "Automobile Protection",
                ProductType.AUTO,
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(),
                premiumConfiguration,
                LocalDate.now().minusDays(10),
                null
        );
        ReflectionTestUtils.setField(product, "id", 2L);
        product.activate();
        Coverage coverageType = new Coverage("LIABILITY", "Liability", null);
        ReflectionTestUtils.setField(coverageType, "id", 3L);
        coverage = new ProductCoverage(product, coverageType, true, new BigDecimal("0.100000"));

        when(customerRepository.findById(7L)).thenReturn(Optional.of(customer));
        when(productRepository.findByProductCodeIgnoreCase("AUTO-01")).thenReturn(Optional.of(product));
        when(productCoverageRepository.findAllForProduct(2L)).thenReturn(List.of(coverage));
        when(quoteRepository.save(any(Quote.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void createsPendingQuoteWithPremiumAndProductSnapshot() {
        LocalDate start = LocalDate.now().plusDays(1);
        QuoteResponse response = quoteService.createQuote(new QuoteRequest(
                7L,
                "AUTO-01",
                start,
                start.plusDays(364),
                JsonNodeFactory.instance.objectNode(),
                List.of(new QuoteCoverageRequest(3L, new BigDecimal("1000.00")))
        ));

        assertEquals(QuoteStatus.PENDING_UNDERWRITING, response.status());
        assertEquals("AUTO-01", response.productCode());
        assertEquals("USD", response.currency());
        assertEquals(new BigDecimal("200.00"), response.totalPremium());
        assertEquals(1, response.coverages().size());
        assertEquals("Automobile Protection", response.productSnapshot().get("productName").asText());
        assertInstanceOf(String.class, response.quoteNumber());
    }

    @Test
    void rejectsQuotesMissingARequiredCoverage() {
        LocalDate start = LocalDate.now().plusDays(1);

        assertThrows(InvalidRequestException.class, () -> quoteService.createQuote(new QuoteRequest(
                7L,
                "AUTO-01",
                start,
                start.plusDays(30),
                JsonNodeFactory.instance.objectNode(),
                List.of()
        )));
    }

    @Test
    void rejectsPolicyTermsOutsideProductEffectiveDates() {
        product = new InsuranceProduct(
                "AUTO-01",
                "Expired Product",
                ProductType.AUTO,
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode().put("basePremium", 100).put("currency", "USD"),
                LocalDate.now().minusYears(2),
                LocalDate.now().minusDays(1)
        );
        product.activate();
        when(productRepository.findByProductCodeIgnoreCase("AUTO-01")).thenReturn(Optional.of(product));
        LocalDate start = LocalDate.now().plusDays(1);

        assertThrows(InvalidRequestException.class, () -> quoteService.createQuote(new QuoteRequest(
                7L,
                "AUTO-01",
                start,
                start.plusDays(30),
                JsonNodeFactory.instance.objectNode(),
                List.of(new QuoteCoverageRequest(3L, new BigDecimal("1000.00")))
        )));
    }
}
