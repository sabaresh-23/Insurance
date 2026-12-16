package com.sabaresh.insurance.underwriting;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@Validated
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Underwriting")
@SecurityRequirement(name = "bearerAuth")
public class UnderwritingController {

    private final UnderwritingService underwritingService;

    public UnderwritingController(UnderwritingService underwritingService) {
        this.underwritingService = underwritingService;
    }

    @PostMapping("/quotes/{quoteId}/underwriting/assess")
    @PreAuthorize("hasAnyRole('ADMIN', 'POLICY_AGENT', 'UNDERWRITER')")
    public ResponseEntity<UnderwritingCaseResponse> assess(@PathVariable @Positive Long quoteId) {
        UnderwritingCaseResponse underwritingCase = underwritingService.assessQuote(quoteId);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/underwriting/cases/{caseId}")
                .buildAndExpand(underwritingCase.id())
                .toUri();
        return ResponseEntity.created(location).body(underwritingCase);
    }

    @GetMapping("/underwriting/cases")
    @PreAuthorize("hasAnyRole('ADMIN', 'POLICY_AGENT', 'UNDERWRITER')")
    public UnderwritingCasePageResponse list(
            @RequestParam(defaultValue = "PENDING_REVIEW") UnderwritingCaseStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return underwritingService.listCases(status, page, size);
    }

    @GetMapping("/underwriting/cases/{caseId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'POLICY_AGENT', 'UNDERWRITER')")
    public UnderwritingCaseResponse get(@PathVariable @Positive Long caseId) {
        return underwritingService.getCase(caseId);
    }

    @PostMapping("/underwriting/cases/{caseId}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'UNDERWRITER')")
    public UnderwritingCaseResponse approve(
            @PathVariable @Positive Long caseId,
            @Valid @RequestBody UnderwritingDecisionRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return underwritingService.approve(caseId, jwt.getSubject(), request.reason());
    }

    @PostMapping("/underwriting/cases/{caseId}/decline")
    @PreAuthorize("hasAnyRole('ADMIN', 'UNDERWRITER')")
    public UnderwritingCaseResponse decline(
            @PathVariable @Positive Long caseId,
            @Valid @RequestBody UnderwritingDecisionRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return underwritingService.decline(caseId, jwt.getSubject(), request.reason());
    }
}
