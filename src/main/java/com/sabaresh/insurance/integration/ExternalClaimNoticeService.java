package com.sabaresh.insurance.integration;

import com.sabaresh.insurance.claim.ClaimRequest;
import com.sabaresh.insurance.claim.ClaimResponse;
import com.sabaresh.insurance.claim.ClaimService;
import com.sabaresh.insurance.policy.Policy;
import com.sabaresh.insurance.policy.PolicyRepository;
import com.sabaresh.insurance.shared.InvalidRequestException;
import com.sabaresh.insurance.shared.ResourceNotFoundException;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class ExternalClaimNoticeService {

    private final ExternalClaimNoticeParser parser;
    private final PolicyRepository policyRepository;
    private final ClaimService claimService;

    public ExternalClaimNoticeService(
            ExternalClaimNoticeParser parser,
            PolicyRepository policyRepository,
            ClaimService claimService
    ) {
        this.parser = parser;
        this.policyRepository = policyRepository;
        this.claimService = claimService;
    }

    public ExternalClaimAcknowledgement receive(String xml, String actor) {
        ExternalClaimNotice notice = parser.parse(xml);
        Policy policy = policyRepository.findByPolicyNumberIgnoreCase(notice.policyNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Policy", notice.policyNumber()));
        if (!policy.getCurrency().equals(notice.currency())) {
            throw new InvalidRequestException("Claim notice currency does not match the policy currency");
        }
        ClaimResponse claim = claimService.submit(
                new ClaimRequest(
                        notice.policyNumber(),
                        notice.incidentDate(),
                        notice.description(),
                        notice.requestedAmount()
                ),
                actor
        );
        return new ExternalClaimAcknowledgement(
                claim.claimNumber(),
                claim.policyNumber(),
                claim.status(),
                Instant.now()
        );
    }
}
