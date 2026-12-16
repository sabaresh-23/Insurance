package com.sabaresh.insurance.underwriting;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UnderwritingCaseRepository extends JpaRepository<UnderwritingCase, Long> {
    Optional<UnderwritingCase> findByQuoteId(Long quoteId);

    Page<UnderwritingCase> findAllByStatus(UnderwritingCaseStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from UnderwritingCase c where c.id = :caseId")
    Optional<UnderwritingCase> findByIdForUpdate(@Param("caseId") Long caseId);
}
