package com.sabaresh.insurance.product;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "product_coverage")
public class ProductCoverage {

    @EmbeddedId
    private ProductCoverageId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("productId")
    @JoinColumn(name = "product_id", nullable = false)
    private InsuranceProduct product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("coverageId")
    @JoinColumn(name = "coverage_id", nullable = false)
    private Coverage coverage;

    @Column(name = "is_required", nullable = false)
    private boolean required;

    @Column(name = "base_rate", nullable = false, precision = 12, scale = 6)
    private BigDecimal baseRate;

    protected ProductCoverage() {
    }

    public ProductCoverage(InsuranceProduct product, Coverage coverage, boolean required, BigDecimal baseRate) {
        this.id = new ProductCoverageId(product.getId(), coverage.getId());
        this.product = product;
        this.coverage = coverage;
        this.required = required;
        this.baseRate = baseRate;
    }

    public InsuranceProduct getProduct() {
        return product;
    }

    public Coverage getCoverage() {
        return coverage;
    }

    public boolean isRequired() {
        return required;
    }

    public BigDecimal getBaseRate() {
        return baseRate;
    }
}
