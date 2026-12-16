package com.sabaresh.insurance.product;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sabaresh.insurance.shared.InvalidRequestException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "insurance_product")
public class InsuranceProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_code", nullable = false, unique = true, length = 40)
    private String productCode;

    @Column(name = "product_name", nullable = false, length = 160)
    private String productName;

    @Enumerated(EnumType.STRING)
    @Column(name = "product_type", nullable = false, length = 40)
    private ProductType productType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "coverage_details", nullable = false, columnDefinition = "json")
    private JsonNode coverageDetails;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "eligibility_rules", nullable = false, columnDefinition = "json")
    private JsonNode eligibilityRules;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "premium_configuration", nullable = false, columnDefinition = "json")
    private JsonNode premiumConfiguration;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ProductStatus status;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected InsuranceProduct() {
    }

    public InsuranceProduct(
            String productCode,
            String productName,
            ProductType productType,
            JsonNode coverageDetails,
            JsonNode eligibilityRules,
            JsonNode premiumConfiguration,
            LocalDate effectiveFrom,
            LocalDate effectiveTo
    ) {
        this.productCode = productCode;
        this.status = ProductStatus.DRAFT;
        updateDraft(
                productName,
                productType,
                coverageDetails,
                eligibilityRules,
                premiumConfiguration,
                effectiveFrom,
                effectiveTo
        );
    }

    public Long getId() {
        return id;
    }

    public String getProductCode() {
        return productCode;
    }

    public String getProductName() {
        return productName;
    }

    public ProductType getProductType() {
        return productType;
    }

    public JsonNode getCoverageDetails() {
        return coverageDetails;
    }

    public JsonNode getEligibilityRules() {
        return eligibilityRules;
    }

    public JsonNode getPremiumConfiguration() {
        return premiumConfiguration;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public LocalDate getEffectiveTo() {
        return effectiveTo;
    }

    public ProductStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void updateDraft(
            String productName,
            ProductType productType,
            JsonNode coverageDetails,
            JsonNode eligibilityRules,
            JsonNode premiumConfiguration,
            LocalDate effectiveFrom,
            LocalDate effectiveTo
    ) {
        if (status != ProductStatus.DRAFT) {
            throw new InvalidRequestException("Only draft products can be changed");
        }
        this.productName = productName;
        this.productType = productType;
        this.coverageDetails = copy(coverageDetails);
        this.eligibilityRules = copy(eligibilityRules);
        this.premiumConfiguration = copy(premiumConfiguration);
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
    }

    public void activate() {
        if (status != ProductStatus.DRAFT && status != ProductStatus.INACTIVE) {
            throw new InvalidRequestException("Only draft or inactive products can be activated");
        }
        status = ProductStatus.ACTIVE;
    }

    public void deactivate() {
        if (status != ProductStatus.ACTIVE) {
            throw new InvalidRequestException("Only active products can be deactivated");
        }
        status = ProductStatus.INACTIVE;
    }

    public boolean isEffectiveOn(LocalDate date) {
        return !date.isBefore(effectiveFrom) && (effectiveTo == null || !date.isAfter(effectiveTo));
    }

    private JsonNode copy(JsonNode value) {
        return value instanceof ObjectNode objectNode ? objectNode.deepCopy() : value.deepCopy();
    }
}
