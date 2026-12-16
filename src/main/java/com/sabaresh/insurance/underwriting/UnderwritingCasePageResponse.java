package com.sabaresh.insurance.underwriting;

import java.util.List;

public record UnderwritingCasePageResponse(
        List<UnderwritingCaseResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
