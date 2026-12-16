package com.sabaresh.insurance.claim;

import java.util.List;

public record ClaimPageResponse(
        List<ClaimResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
