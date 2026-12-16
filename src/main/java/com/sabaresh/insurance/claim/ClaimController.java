package com.sabaresh.insurance.claim;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/claims")
@Tag(name = "Claims")
@SecurityRequirement(name = "bearerAuth")
public class ClaimController {

    private final ClaimService claimService;

    public ClaimController(ClaimService claimService) {
        this.claimService = claimService;
    }

    @PostMapping
    @PreAuthorize("@claimAuthorization.canFile(authentication, #request.policyNumber())")
    public ResponseEntity<ClaimResponse> submit(
            @Valid @RequestBody ClaimRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        ClaimResponse claim = claimService.submit(request, jwt.getSubject());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{claimNumber}")
                .buildAndExpand(claim.claimNumber())
                .toUri();
        return ResponseEntity.created(location).body(claim);
    }

    @GetMapping
    @PreAuthorize("@claimAuthorization.canSearch(authentication, #policyNumber)")
    public ClaimPageResponse list(
            @RequestParam(required = false) String policyNumber,
            @RequestParam(required = false) ClaimStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return claimService.list(policyNumber, status, page, size);
    }

    @GetMapping("/{claimNumber}")
    @PreAuthorize("@claimAuthorization.canRead(authentication, #claimNumber)")
    public ClaimResponse get(@PathVariable String claimNumber) {
        return claimService.get(claimNumber);
    }

    @GetMapping("/{claimNumber}/history")
    @PreAuthorize("@claimAuthorization.canRead(authentication, #claimNumber)")
    public List<ClaimTransactionResponse> history(@PathVariable String claimNumber) {
        return claimService.history(claimNumber);
    }

    @PostMapping("/{claimNumber}/review")
    @PreAuthorize("@claimAuthorization.canManage(authentication)")
    public ClaimResponse beginReview(
            @PathVariable String claimNumber,
            @Valid @RequestBody ClaimReviewRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return claimService.beginReview(claimNumber, request.note(), jwt.getSubject());
    }

    @PostMapping("/{claimNumber}/approve")
    @PreAuthorize("@claimAuthorization.canManage(authentication)")
    public ClaimResponse approve(
            @PathVariable String claimNumber,
            @Valid @RequestBody ClaimApprovalRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return claimService.approve(
                claimNumber,
                request.approvedAmount(),
                request.reason(),
                jwt.getSubject()
        );
    }

    @PostMapping("/{claimNumber}/reject")
    @PreAuthorize("@claimAuthorization.canManage(authentication)")
    public ClaimResponse reject(
            @PathVariable String claimNumber,
            @Valid @RequestBody ClaimRejectionRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return claimService.reject(claimNumber, request.reason(), jwt.getSubject());
    }

    @PostMapping("/{claimNumber}/settle")
    @PreAuthorize("@claimAuthorization.canManage(authentication)")
    public ClaimResponse settle(
            @PathVariable String claimNumber,
            @Valid @RequestBody ClaimSettlementRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return claimService.settle(claimNumber, request.settlementReference(), jwt.getSubject());
    }

    @PostMapping("/{claimNumber}/close")
    @PreAuthorize("@claimAuthorization.canManage(authentication)")
    public ClaimResponse close(
            @PathVariable String claimNumber,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return claimService.close(claimNumber, jwt.getSubject());
    }
}
