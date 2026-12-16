package com.sabaresh.insurance.policy;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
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
@RequestMapping("/api/v1/policies")
public class PolicyController {

    private final PolicyService policyService;

    public PolicyController(PolicyService policyService) {
        this.policyService = policyService;
    }

    @PostMapping
    @PreAuthorize("@policyAuthorization.canIssue(authentication, #request.quoteId())")
    public ResponseEntity<PolicyResponse> issue(
            @Valid @RequestBody PolicyIssueRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        PolicyResponse policy = policyService.issue(request.quoteId(), jwt.getSubject());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{policyNumber}")
                .buildAndExpand(policy.policyNumber())
                .toUri();
        return ResponseEntity.created(location).body(policy);
    }

    @GetMapping
    @PreAuthorize("@policyAuthorization.canSearch(authentication, #customerId)")
    public PolicyPageResponse list(
            @RequestParam(required = false) @Positive Long customerId,
            @RequestParam(required = false) PolicyStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return policyService.listPolicies(status, customerId, page, size);
    }

    @GetMapping("/{policyNumber}")
    @PreAuthorize("@policyAuthorization.canRead(authentication, #policyNumber)")
    public PolicyResponse get(@PathVariable String policyNumber) {
        return policyService.getPolicy(policyNumber);
    }

    @GetMapping("/{policyNumber}/transactions")
    @PreAuthorize("@policyAuthorization.canRead(authentication, #policyNumber)")
    public List<PolicyTransactionResponse> transactions(@PathVariable String policyNumber) {
        return policyService.getTransactions(policyNumber);
    }
}
