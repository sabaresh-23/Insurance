package com.sabaresh.insurance.policy;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RenewalRepository extends JpaRepository<Renewal, Long> {

    boolean existsByPolicyIdAndStatus(Long policyId, RenewalStatus status);

    boolean existsByPolicyIdAndStatusIn(Long policyId, Collection<RenewalStatus> statuses);

    @Query("""
            select r from Renewal r
            where lower(r.renewalNumber) = lower(:renewalNumber)
              and lower(r.policy.policyNumber) = lower(:policyNumber)
            """)
    Optional<Renewal> findForPolicy(
            @Param("policyNumber") String policyNumber,
            @Param("renewalNumber") String renewalNumber
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select r from Renewal r
            where lower(r.renewalNumber) = lower(:renewalNumber)
              and lower(r.policy.policyNumber) = lower(:policyNumber)
            """)
    Optional<Renewal> findForPolicyForUpdate(
            @Param("policyNumber") String policyNumber,
            @Param("renewalNumber") String renewalNumber
    );

    List<Renewal> findAllByPolicy_PolicyNumberIgnoreCaseOrderByCreatedAtAscIdAsc(String policyNumber);

    Optional<Renewal> findFirstByPolicyIdAndStatusOrderByCreatedAtDesc(Long policyId, RenewalStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Renewal> findTop100ByStatusAndExpiresOnBeforeOrderByExpiresOnAscIdAsc(
            RenewalStatus status,
            LocalDate expiresOn
    );
}
