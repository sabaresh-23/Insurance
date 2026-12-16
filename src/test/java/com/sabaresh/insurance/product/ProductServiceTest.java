package com.sabaresh.insurance.product;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.sabaresh.insurance.shared.InvalidRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProductServiceTest {

    private InsuranceProductRepository productRepository;
    private CoverageRepository coverageRepository;
    private ProductCoverageRepository productCoverageRepository;
    private ProductService productService;

    @BeforeEach
    void setUp() {
        productRepository = mock(InsuranceProductRepository.class);
        coverageRepository = mock(CoverageRepository.class);
        productCoverageRepository = mock(ProductCoverageRepository.class);
        productService = new ProductService(productRepository, coverageRepository, productCoverageRepository);
    }

    @Test
    void newProductsStartAsDraftWithNormalizedCodeAndConfiguration() {
        when(productRepository.existsByProductCodeIgnoreCase("AUTO-01")).thenReturn(false);
        when(productRepository.save(any(InsuranceProduct.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(productCoverageRepository.findAllForProduct(null)).thenReturn(List.of());

        ProductResponse result = productService.createProduct(request(
                " auto-01 ",
                LocalDate.of(2026, 1, 1),
                null,
                List.of()
        ));

        assertEquals("AUTO-01", result.productCode());
        assertEquals(ProductStatus.DRAFT, result.status());
        assertEquals(ProductType.AUTO, result.productType());
        assertEquals(JsonNodeFactory.instance.objectNode(), result.premiumConfiguration());
    }

    @Test
    void productCannotBeActivatedWithoutAtLeastOneCoverage() {
        InsuranceProduct draft = product(ProductStatus.DRAFT);
        when(productRepository.findByProductCodeIgnoreCase("AUTO-01")).thenReturn(Optional.of(draft));
        when(productCoverageRepository.findAllForProduct(null)).thenReturn(List.of());

        assertThrows(InvalidRequestException.class, () -> productService.activate("AUTO-01"));
        assertEquals(ProductStatus.DRAFT, draft.getStatus());
    }

    @Test
    void productCanBeActivatedAndDeactivatedWithoutLosingCoverageSelection() {
        InsuranceProduct draft = product(ProductStatus.DRAFT);
        Coverage coverage = new Coverage("LIABILITY", "Liability", null);
        ProductCoverage association = new ProductCoverage(draft, coverage, true, new BigDecimal("0.125000"));
        when(productRepository.findByProductCodeIgnoreCase("AUTO-01")).thenReturn(Optional.of(draft));
        when(productCoverageRepository.findAllForProduct(null)).thenReturn(List.of(association));

        ProductResponse active = productService.activate("AUTO-01");
        ProductResponse inactive = productService.deactivate("AUTO-01");

        assertEquals(ProductStatus.ACTIVE, active.status());
        assertEquals(ProductStatus.INACTIVE, inactive.status());
        assertEquals(1, inactive.coverages().size());
        assertEquals(new BigDecimal("0.125000"), inactive.coverages().get(0).baseRate());
    }

    @Test
    void activeProductConfigurationCannotBeReplaced() {
        InsuranceProduct active = product(ProductStatus.DRAFT);
        active.activate();
        when(productRepository.findByProductCodeIgnoreCase("AUTO-01")).thenReturn(Optional.of(active));

        assertThrows(InvalidRequestException.class, () -> productService.updateDraft(
                "AUTO-01",
                request("AUTO-01", LocalDate.of(2026, 1, 1), null, List.of())
        ));
        verify(productCoverageRepository, never()).deleteAllForProduct(any());
    }

    @Test
    void endDateMustNotPrecedeStartDate() {
        assertThrows(InvalidRequestException.class, () -> productService.createProduct(request(
                "AUTO-01",
                LocalDate.of(2026, 5, 1),
                LocalDate.of(2026, 4, 30),
                List.of()
        )));
        verify(productRepository, never()).save(any(InsuranceProduct.class));
    }

    private ProductRequest request(
            String code,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            List<ProductCoverageRequest> coverages
    ) {
        JsonNode config = JsonNodeFactory.instance.objectNode();
        return new ProductRequest(
                code,
                "Automobile Protection",
                ProductType.AUTO,
                config,
                config,
                config,
                effectiveFrom,
                effectiveTo,
                coverages
        );
    }

    private InsuranceProduct product(ProductStatus status) {
        InsuranceProduct product = new InsuranceProduct(
                "AUTO-01",
                "Automobile Protection",
                ProductType.AUTO,
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(),
                LocalDate.of(2026, 1, 1),
                null
        );
        if (status == ProductStatus.ACTIVE) {
            product.activate();
        } else if (status == ProductStatus.INACTIVE) {
            product.activate();
            product.deactivate();
        }
        return product;
    }
}
