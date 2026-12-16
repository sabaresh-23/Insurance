package com.sabaresh.insurance.policy;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CancellationRepository extends JpaRepository<Cancellation, Long> {

    Optional<Cancellation> findByPolicyId(Long policyId);

    Optional<Cancellation> findByPolicy_PolicyNumberIgnoreCase(String policyNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cancellation c where c.id = :id")
    Optional<Cancellation> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Cancellation> findTop100ByStatusAndEffectiveDateLessThanEqualOrderByEffectiveDateAscIdAsc(
            CancellationStatus status,
            LocalDate effectiveDate
    );
}
