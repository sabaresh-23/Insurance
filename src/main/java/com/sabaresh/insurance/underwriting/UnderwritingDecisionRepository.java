package com.sabaresh.insurance.underwriting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UnderwritingDecisionRepository extends JpaRepository<UnderwritingDecision, Long> {
    List<UnderwritingDecision> findAllByUnderwritingCaseIdOrderByCreatedAtAscIdAsc(Long caseId);
}
