package com.sabaresh.insurance.policy;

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
import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/policies")
@Tag(name = "Policies")
@SecurityRequirement(name = "bearerAuth")
public class PolicyController {

    private final PolicyService policyService;
    private final EndorsementService endorsementService;
    private final RenewalService renewalService;
    private final CancellationService cancellationService;

    public PolicyController(
            PolicyService policyService,
            EndorsementService endorsementService,
            RenewalService renewalService,
            CancellationService cancellationService
    ) {
        this.policyService = policyService;
        this.endorsementService = endorsementService;
        this.renewalService = renewalService;
        this.cancellationService = cancellationService;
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

    @PostMapping("/{policyNumber}/endorsements")
    @PreAuthorize("@policyAuthorization.canEndorse(authentication, #policyNumber)")
    public ResponseEntity<EndorsementResponse> endorse(
            @PathVariable String policyNumber,
            @Valid @RequestBody EndorsementRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        EndorsementResponse endorsement = endorsementService.create(
                policyNumber,
                request,
                jwt.getSubject()
        );
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{endorsementNumber}")
                .buildAndExpand(endorsement.endorsementNumber())
                .toUri();
        return ResponseEntity.created(location).body(endorsement);
    }

    @GetMapping("/{policyNumber}/endorsements")
    @PreAuthorize("@policyAuthorization.canRead(authentication, #policyNumber)")
    public List<EndorsementResponse> endorsements(@PathVariable String policyNumber) {
        return endorsementService.list(policyNumber);
    }

    @GetMapping("/{policyNumber}/endorsements/{endorsementNumber}")
    @PreAuthorize("@policyAuthorization.canRead(authentication, #policyNumber)")
    public EndorsementResponse endorsement(
            @PathVariable String policyNumber,
            @PathVariable String endorsementNumber
    ) {
        return endorsementService.get(policyNumber, endorsementNumber);
    }

    @GetMapping("/{policyNumber}/versions")
    @PreAuthorize("@policyAuthorization.canRead(authentication, #policyNumber)")
    public List<PolicyVersionResponse> versions(@PathVariable String policyNumber) {
        return endorsementService.versions(policyNumber);
    }

    @PostMapping("/{policyNumber}/renewals")
    @PreAuthorize("@policyAuthorization.canEndorse(authentication, #policyNumber)")
    public ResponseEntity<RenewalResponse> createRenewalOffer(
            @PathVariable String policyNumber,
            @AuthenticationPrincipal Jwt jwt
    ) {
        RenewalResponse renewal = renewalService.createOffer(policyNumber, jwt.getSubject());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{renewalNumber}")
                .buildAndExpand(renewal.renewalNumber())
                .toUri();
        return ResponseEntity.created(location).body(renewal);
    }

    @GetMapping("/{policyNumber}/renewals")
    @PreAuthorize("@policyAuthorization.canRead(authentication, #policyNumber)")
    public List<RenewalResponse> renewals(@PathVariable String policyNumber) {
        return renewalService.list(policyNumber);
    }

    @GetMapping("/{policyNumber}/renewals/{renewalNumber}")
    @PreAuthorize("@policyAuthorization.canRead(authentication, #policyNumber)")
    public RenewalResponse renewal(
            @PathVariable String policyNumber,
            @PathVariable String renewalNumber
    ) {
        return renewalService.get(policyNumber, renewalNumber);
    }

    @PostMapping("/{policyNumber}/renewals/{renewalNumber}/accept")
    @PreAuthorize("@policyAuthorization.canEndorse(authentication, #policyNumber)")
    public RenewalResponse acceptRenewal(
            @PathVariable String policyNumber,
            @PathVariable String renewalNumber,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return renewalService.accept(policyNumber, renewalNumber, jwt.getSubject());
    }

    @PostMapping("/{policyNumber}/renewals/{renewalNumber}/decline")
    @PreAuthorize("@policyAuthorization.canEndorse(authentication, #policyNumber)")
    public RenewalResponse declineRenewal(
            @PathVariable String policyNumber,
            @PathVariable String renewalNumber,
            @Valid @RequestBody RenewalDeclineRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return renewalService.decline(
                policyNumber,
                renewalNumber,
                request.reason(),
                jwt.getSubject()
        );
    }

    @PostMapping("/{policyNumber}/cancellations")
    @PreAuthorize("@policyAuthorization.canEndorse(authentication, #policyNumber)")
    public ResponseEntity<CancellationResponse> cancel(
            @PathVariable String policyNumber,
            @Valid @RequestBody CancellationRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        CancellationResponse cancellation = cancellationService.request(
                policyNumber,
                request,
                jwt.getSubject()
        );
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().build().toUri();
        return ResponseEntity.created(location).body(cancellation);
    }

    @GetMapping("/{policyNumber}/cancellations")
    @PreAuthorize("@policyAuthorization.canRead(authentication, #policyNumber)")
    public CancellationResponse cancellation(@PathVariable String policyNumber) {
        return cancellationService.get(policyNumber);
    }
}
