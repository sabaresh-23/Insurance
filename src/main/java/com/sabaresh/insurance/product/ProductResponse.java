package com.sabaresh.insurance.product;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ProductResponse(
        Long id,
        String productCode,
        String productName,
        ProductType productType,
        JsonNode coverageDetails,
        JsonNode eligibilityRules,
        JsonNode premiumConfiguration,
        LocalDate effectiveFrom,
        LocalDate effectiveTo,
        ProductStatus status,
        List<ProductCoverageResponse> coverages,
        Instant createdAt,
        Instant updatedAt
) {
    static ProductResponse from(InsuranceProduct product, List<ProductCoverage> productCoverages) {
        return new ProductResponse(
                product.getId(),
                product.getProductCode(),
                product.getProductName(),
                product.getProductType(),
                product.getCoverageDetails(),
                product.getEligibilityRules(),
                product.getPremiumConfiguration(),
                product.getEffectiveFrom(),
                product.getEffectiveTo(),
                product.getStatus(),
                productCoverages.stream().map(ProductCoverageResponse::from).toList(),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }
}
