package com.sabaresh.insurance.document;

import java.time.Instant;

public record InsuranceDocumentResponse(
        String documentNumber,
        DocumentType type,
        String policyNumber,
        String claimNumber,
        String fileName,
        String mediaType,
        long sizeBytes,
        String sha256,
        String uploadedBy,
        Instant uploadedAt
) {

    static InsuranceDocumentResponse from(InsuranceDocument document) {
        return new InsuranceDocumentResponse(
                document.getDocumentNumber(),
                document.getType(),
                document.getPolicy() == null ? null : document.getPolicy().getPolicyNumber(),
                document.getClaim() == null ? null : document.getClaim().getClaimNumber(),
                document.getOriginalFileName(),
                document.getMediaType(),
                document.getSizeBytes(),
                document.getSha256(),
                document.getUploadedBy(),
                document.getUploadedAt()
        );
    }
}
