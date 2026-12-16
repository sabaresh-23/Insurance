package com.sabaresh.insurance.policy;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PolicyRepository extends JpaRepository<Policy, Long> {

    boolean existsBySourceQuote_Id(Long quoteId);

    Optional<Policy> findByPolicyNumberIgnoreCase(String policyNumber);

    boolean existsByPolicyNumberIgnoreCase(String policyNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Policy p where lower(p.policyNumber) = lower(:policyNumber)")
    Optional<Policy> findByPolicyNumberForUpdate(@Param("policyNumber") String policyNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Policy p where p.id = :policyId")
    Optional<Policy> findByIdForUpdate(@Param("policyId") Long policyId);

    @Query("select p.customer.id from Policy p where lower(p.policyNumber) = lower(:policyNumber)")
    Optional<Long> findCustomerIdByPolicyNumberIgnoreCase(@Param("policyNumber") String policyNumber);

    Page<Policy> findAllByCustomerId(Long customerId, Pageable pageable);

    Page<Policy> findAllByStatus(PolicyStatus status, Pageable pageable);

    Page<Policy> findAllByCustomerIdAndStatus(Long customerId, PolicyStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Policy> findTop100ByStatusAndEffectiveToBeforeOrderByIdAsc(PolicyStatus status, LocalDate date);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Policy> findTop100ByStatusAndEffectiveFromLessThanEqualOrderByIdAsc(
            PolicyStatus status,
            LocalDate date
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Page<Policy> findAllByStatusAndEffectiveToBetween(
            PolicyStatus status,
            LocalDate from,
            LocalDate to,
            Pageable pageable
    );
}
