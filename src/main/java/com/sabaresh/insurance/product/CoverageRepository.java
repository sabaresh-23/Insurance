package com.sabaresh.insurance.product;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CoverageRepository extends JpaRepository<Coverage, Long> {
    boolean existsByCoverageCodeIgnoreCase(String coverageCode);

    Optional<Coverage> findByCoverageCodeIgnoreCase(String coverageCode);

    List<Coverage> findAllByOrderByCoverageCode();
}
