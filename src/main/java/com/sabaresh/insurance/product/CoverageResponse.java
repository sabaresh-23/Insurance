package com.sabaresh.insurance.product;

import java.time.Instant;

public record CoverageResponse(
        Long id,
        String coverageCode,
        String coverageName,
        String description,
        Instant createdAt,
        Instant updatedAt
) {
    static CoverageResponse from(Coverage coverage) {
        return new CoverageResponse(
                coverage.getId(),
                coverage.getCoverageCode(),
                coverage.getCoverageName(),
                coverage.getDescription(),
                coverage.getCreatedAt(),
                coverage.getUpdatedAt()
        );
    }
}
