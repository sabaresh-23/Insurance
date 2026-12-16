package com.sabaresh.insurance.policy;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

public record EndorsementRequest(
        @NotNull LocalDate effectiveDate,
        @Valid CustomerInformationUpdateRequest customerInformation,
        List<@NotNull @Valid EndorsementCoverageRequest> coverages,
        List<@NotNull @Valid InsuredItemRequest> insuredItems
) {
}
