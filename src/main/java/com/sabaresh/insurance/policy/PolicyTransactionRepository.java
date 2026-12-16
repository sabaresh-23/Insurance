package com.sabaresh.insurance.policy;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PolicyTransactionRepository extends JpaRepository<PolicyTransaction, Long> {

    List<PolicyTransaction> findAllByPolicy_PolicyNumberIgnoreCaseOrderByRecordedAtAscIdAsc(String policyNumber);
}
