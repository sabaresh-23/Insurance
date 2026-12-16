package com.sabaresh.insurance.document;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InsuranceDocumentRepository extends JpaRepository<InsuranceDocument, Long> {

    List<InsuranceDocument> findAllByPolicy_PolicyNumberIgnoreCaseOrderByUploadedAtDescIdDesc(
            String policyNumber
    );

    List<InsuranceDocument> findAllByClaim_ClaimNumberIgnoreCaseOrderByUploadedAtDescIdDesc(
            String claimNumber
    );

    Optional<InsuranceDocument> findByDocumentNumberIgnoreCaseAndPolicy_PolicyNumberIgnoreCase(
            String documentNumber,
            String policyNumber
    );

    Optional<InsuranceDocument> findByDocumentNumberIgnoreCaseAndClaim_ClaimNumberIgnoreCase(
            String documentNumber,
            String claimNumber
    );
}
