package com.sabaresh.insurance.policy;

import java.util.List;

public record PolicyPageResponse(
        List<PolicyResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
