package com.sabaresh.insurance.policy;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface EndorsementRepository extends JpaRepository<Endorsement, Long> {

    boolean existsByPolicyIdAndEffectiveDate(Long policyId, LocalDate effectiveDate);

    @Query("""
            select e from Endorsement e
            where lower(e.endorsementNumber) = lower(:endorsementNumber)
              and lower(e.policy.policyNumber) = lower(:policyNumber)
            """)
    Optional<Endorsement> findForPolicy(
            @Param("policyNumber") String policyNumber,
            @Param("endorsementNumber") String endorsementNumber
    );

    Optional<Endorsement> findTopByPolicyIdOrderByEffectiveDateDesc(Long policyId);

    List<Endorsement> findAllByPolicy_PolicyNumberIgnoreCaseOrderByEffectiveDateAscIdAsc(String policyNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Endorsement> findTop100ByStatusAndEffectiveDateLessThanEqualOrderByEffectiveDateAscIdAsc(
            EndorsementStatus status,
            LocalDate effectiveDate
    );
}
