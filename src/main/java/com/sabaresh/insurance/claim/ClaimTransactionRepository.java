package com.sabaresh.insurance.claim;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClaimTransactionRepository extends JpaRepository<ClaimTransaction, Long> {

    List<ClaimTransaction> findAllByClaim_ClaimNumberIgnoreCaseOrderByRecordedAtAscIdAsc(String claimNumber);
}
