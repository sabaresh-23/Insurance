package com.sabaresh.insurance.product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductCoverageRepository extends JpaRepository<ProductCoverage, ProductCoverageId> {

    @Query("""
            select pc from ProductCoverage pc
            join fetch pc.coverage
            where pc.product.id = :productId
            order by pc.coverage.coverageCode
            """)
    List<ProductCoverage> findAllForProduct(@Param("productId") Long productId);

    @Modifying
    @Query("delete from ProductCoverage pc where pc.product.id = :productId")
    void deleteAllForProduct(@Param("productId") Long productId);
}
