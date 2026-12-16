package com.sabaresh.insurance.product;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class ProductCoverageId implements Serializable {

    @Column(name = "product_id")
    private Long productId;

    @Column(name = "coverage_id")
    private Long coverageId;

    protected ProductCoverageId() {
    }

    public ProductCoverageId(Long productId, Long coverageId) {
        this.productId = productId;
        this.coverageId = coverageId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ProductCoverageId that)) {
            return false;
        }
        return Objects.equals(productId, that.productId) && Objects.equals(coverageId, that.coverageId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(productId, coverageId);
    }
}
