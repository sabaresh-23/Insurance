package com.sabaresh.insurance.policy;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.time.LocalDate;

public record EndorsementResponse(
        Long id,
        String endorsementNumber,
        String policyNumber,
        int versionNumber,
        LocalDate effectiveDate,
        EndorsementStatus status,
        JsonNode changes,
        String createdBy,
        Instant createdAt
) {

    static EndorsementResponse from(Endorsement endorsement) {
        return new EndorsementResponse(
                endorsement.getId(),
                endorsement.getEndorsementNumber(),
                endorsement.getPolicy().getPolicyNumber(),
                endorsement.getPolicyVersion().getVersionNumber(),
                endorsement.getEffectiveDate(),
                endorsement.getStatus(),
                endorsement.getChanges(),
                endorsement.getCreatedBy(),
                endorsement.getCreatedAt()
        );
    }
}
