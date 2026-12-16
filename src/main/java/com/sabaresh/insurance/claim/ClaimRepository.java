package com.sabaresh.insurance.claim;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ClaimRepository extends JpaRepository<Claim, Long> {

    Optional<Claim> findByClaimNumberIgnoreCase(String claimNumber);

    boolean existsByClaimNumberIgnoreCase(String claimNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Claim c where lower(c.claimNumber) = lower(:claimNumber)")
    Optional<Claim> findByClaimNumberForUpdate(@Param("claimNumber") String claimNumber);

    @Query("select c.policy.customer.id from Claim c where lower(c.claimNumber) = lower(:claimNumber)")
    Optional<Long> findCustomerIdByClaimNumber(@Param("claimNumber") String claimNumber);

    Page<Claim> findAllByPolicy_PolicyNumberIgnoreCase(String policyNumber, Pageable pageable);

    Page<Claim> findAllByPolicy_PolicyNumberIgnoreCaseAndStatus(
            String policyNumber,
            ClaimStatus status,
            Pageable pageable
    );

    Page<Claim> findAllByStatus(ClaimStatus status, Pageable pageable);
}
