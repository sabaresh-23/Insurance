package com.sabaresh.insurance.claim;

import com.sabaresh.insurance.policy.Cancellation;
import com.sabaresh.insurance.policy.CancellationRepository;
import com.sabaresh.insurance.policy.Policy;
import com.sabaresh.insurance.policy.PolicyRepository;
import com.sabaresh.insurance.policy.PolicyStatus;
import com.sabaresh.insurance.shared.InvalidRequestException;
import com.sabaresh.insurance.shared.InvalidStateTransitionException;
import com.sabaresh.insurance.shared.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

@Service
public class ClaimService {

    private final PolicyRepository policyRepository;
    private final CancellationRepository cancellationRepository;
    private final ClaimRepository claimRepository;
    private final ClaimTransactionRepository transactionRepository;

    public ClaimService(
            PolicyRepository policyRepository,
            CancellationRepository cancellationRepository,
            ClaimRepository claimRepository,
            ClaimTransactionRepository transactionRepository
    ) {
        this.policyRepository = policyRepository;
        this.cancellationRepository = cancellationRepository;
        this.claimRepository = claimRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public ClaimResponse submit(ClaimRequest request, String actor) {
        Policy policy = policyRepository.findByPolicyNumberForUpdate(request.policyNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Policy", request.policyNumber()));
        validateInsuredEvent(policy, request.incidentDate(), LocalDate.now(ZoneOffset.UTC));
        if (request.description() == null || request.description().isBlank()
                || request.description().strip().length() < 20
                || request.description().strip().length() > 2000) {
            throw new InvalidRequestException("Claim description must contain 20 to 2000 characters");
        }
        BigDecimal requestedAmount = request.requestedAmount();
        if (requestedAmount == null
                || requestedAmount.signum() <= 0
                || requestedAmount.stripTrailingZeros().scale() > 2
                || requestedAmount.stripTrailingZeros().precision()
                - requestedAmount.stripTrailingZeros().scale() > 17) {
            throw new InvalidRequestException("Claim requestedAmount must be positive and within supported precision");
        }
        requestedAmount = requestedAmount.setScale(2);

        Claim claim = claimRepository.save(new Claim(
                policy,
                request.incidentDate(),
                request.description().strip(),
                requestedAmount
        ));
        record(
                claim,
                ClaimTransactionType.SUBMITTED,
                null,
                "Claim submitted",
                actor
        );
        return ClaimResponse.from(claim);
    }

    @Transactional(readOnly = true)
    public ClaimPageResponse list(String policyNumber, ClaimStatus status, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Claim> claims;
        if (policyNumber != null && status != null) {
            claims = claimRepository.findAllByPolicy_PolicyNumberIgnoreCaseAndStatus(
                    policyNumber, status, pageable
            );
        } else if (policyNumber != null) {
            claims = claimRepository.findAllByPolicy_PolicyNumberIgnoreCase(policyNumber, pageable);
        } else if (status != null) {
            claims = claimRepository.findAllByStatus(status, pageable);
        } else {
            claims = claimRepository.findAll(pageable);
        }
        return new ClaimPageResponse(
                claims.getContent().stream().map(ClaimResponse::from).toList(),
                claims.getNumber(),
                claims.getSize(),
                claims.getTotalElements(),
                claims.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public ClaimResponse get(String claimNumber) {
        return ClaimResponse.from(findClaim(claimNumber));
    }

    @Transactional(readOnly = true)
    public List<ClaimTransactionResponse> history(String claimNumber) {
        findClaim(claimNumber);
        return transactionRepository
                .findAllByClaim_ClaimNumberIgnoreCaseOrderByRecordedAtAscIdAsc(claimNumber)
                .stream()
                .map(ClaimTransactionResponse::from)
                .toList();
    }

    @Transactional
    public ClaimResponse beginReview(String claimNumber, String note, String actor) {
        Claim claim = findClaimForUpdate(claimNumber);
        String decisionNote = validateNote(note, "Review note");
        claim.beginReview();
        record(claim, ClaimTransactionType.REVIEW_STARTED, null, decisionNote, actor);
        return ClaimResponse.from(claim);
    }

    @Transactional
    public ClaimResponse approve(
            String claimNumber,
            BigDecimal approvedAmount,
            String reason,
            String actor
    ) {
        Claim claim = findClaimForUpdate(claimNumber);
        String decisionReason = validateNote(reason, "Approval reason");
        claim.approve(approvedAmount);
        record(
                claim,
                ClaimTransactionType.APPROVED,
                approvedAmount,
                decisionReason,
                actor
        );
        return ClaimResponse.from(claim);
    }

    @Transactional
    public ClaimResponse reject(String claimNumber, String reason, String actor) {
        Claim claim = findClaimForUpdate(claimNumber);
        String decisionReason = validateNote(reason, "Rejection reason");
        claim.reject();
        record(claim, ClaimTransactionType.REJECTED, null, decisionReason, actor);
        return ClaimResponse.from(claim);
    }

    @Transactional
    public ClaimResponse settle(String claimNumber, String settlementReference, String actor) {
        Claim claim = findClaimForUpdate(claimNumber);
        if (settlementReference == null
                || settlementReference.isBlank()
                || settlementReference.strip().length() < 3
                || settlementReference.strip().length() > 100) {
            throw new InvalidRequestException("Settlement reference must contain 3 to 100 characters");
        }
        claim.settle(settlementReference.strip());
        record(
                claim,
                ClaimTransactionType.SETTLED,
                claim.getApprovedAmount(),
                "Claim settlement recorded",
                actor
        );
        return ClaimResponse.from(claim);
    }

    @Transactional
    public ClaimResponse close(String claimNumber, String actor) {
        Claim claim = findClaimForUpdate(claimNumber);
        claim.close();
        record(claim, ClaimTransactionType.CLOSED, claim.getApprovedAmount(), "Claim closed", actor);
        return ClaimResponse.from(claim);
    }

    private void validateInsuredEvent(Policy policy, LocalDate incidentDate, LocalDate today) {
        if (incidentDate == null || incidentDate.isAfter(today)) {
            throw new InvalidRequestException("Claim incidentDate cannot be in the future");
        }
        if (incidentDate.isBefore(policy.getEffectiveFrom()) || incidentDate.isAfter(policy.getEffectiveTo())) {
            throw new InvalidRequestException("Claim incidentDate must fall within the policy term");
        }
        PolicyStatus status = policy.getStatus();
        if (status != PolicyStatus.BOUND
                && status != PolicyStatus.ACTIVE
                && status != PolicyStatus.EXPIRED
                && status != PolicyStatus.RENEWED
                && status != PolicyStatus.CANCELLED) {
            throw new InvalidStateTransitionException("Claims cannot be filed against this policy status");
        }
        Cancellation cancellation = cancellationRepository.findByPolicyId(policy.getId()).orElse(null);
        if (status == PolicyStatus.CANCELLED && cancellation == null) {
            throw new InvalidStateTransitionException("Cancelled policy has no effective cancellation record");
        }
        if (cancellation != null) {
            if (!incidentDate.isBefore(cancellation.getEffectiveDate())) {
                throw new InvalidRequestException(
                        "A claim incident must be before the policy cancellation effective date"
                );
            }
        }
    }

    private String validateNote(String note, String name) {
        if (note == null || note.isBlank() || note.strip().length() < 10 || note.strip().length() > 1000) {
            throw new InvalidRequestException(name + " must contain 10 to 1000 characters");
        }
        return note.strip();
    }

    private void record(
            Claim claim,
            ClaimTransactionType type,
            BigDecimal amount,
            String description,
            String actor
    ) {
        transactionRepository.save(new ClaimTransaction(
                claim,
                type,
                claim.getStatus(),
                amount,
                description,
                actor
        ));
    }

    private Claim findClaim(String claimNumber) {
        return claimRepository.findByClaimNumberIgnoreCase(claimNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Claim", claimNumber));
    }

    private Claim findClaimForUpdate(String claimNumber) {
        return claimRepository.findByClaimNumberForUpdate(claimNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Claim", claimNumber));
    }
}
