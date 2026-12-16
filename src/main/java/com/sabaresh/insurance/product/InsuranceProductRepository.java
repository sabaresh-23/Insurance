package com.sabaresh.insurance.product;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface InsuranceProductRepository extends JpaRepository<InsuranceProduct, Long> {
    boolean existsByProductCodeIgnoreCase(String productCode);

    Optional<InsuranceProduct> findByProductCodeIgnoreCase(String productCode);

    @Query("""
            select p from InsuranceProduct p
            where p.status = com.sabaresh.insurance.product.ProductStatus.ACTIVE
              and p.effectiveFrom <= :date
              and (p.effectiveTo is null or p.effectiveTo >= :date)
            """)
    Page<InsuranceProduct> findAvailableOn(@Param("date") LocalDate date, Pageable pageable);
}
