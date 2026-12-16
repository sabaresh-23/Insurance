package com.sabaresh.insurance.policy;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sabaresh.insurance.quote.PremiumCalculationService;
import com.sabaresh.insurance.quote.QuoteCoverageSelection;
import com.sabaresh.insurance.quote.SelectedCoverage;
import com.sabaresh.insurance.shared.DuplicateResourceException;
import com.sabaresh.insurance.shared.InvalidRequestException;
import com.sabaresh.insurance.shared.InvalidStateTransitionException;
import com.sabaresh.insurance.shared.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class CancellationService {

    private static final String SYSTEM_ACTOR = "SYSTEM";

    private final PolicyRepository policyRepository;
    private final CancellationRepository cancellationRepository;
    private final EndorsementRepository endorsementRepository;
    private final RenewalService renewalService;
    private final PolicyTransactionRepository transactionRepository;
    private final PremiumCalculationService premiumCalculationService;
    private final ObjectMapper objectMapper;

    public CancellationService(
            PolicyRepository policyRepository,
            CancellationRepository cancellationRepository,
            EndorsementRepository endorsementRepository,
            RenewalService renewalService,
            PolicyTransactionRepository transactionRepository,
            PremiumCalculationService premiumCalculationService,
            ObjectMapper objectMapper
    ) {
        this.policyRepository = policyRepository;
        this.cancellationRepository = cancellationRepository;
        this.endorsementRepository = endorsementRepository;
        this.renewalService = renewalService;
        this.transactionRepository = transactionRepository;
        this.premiumCalculationService = premiumCalculationService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public CancellationResponse request(String policyNumber, CancellationRequest request, String actor) {
        Policy policy = findPolicyForUpdate(policyNumber);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        validateRequest(policy, request, today);
        if (cancellationRepository.findByPolicyId(policy.getId()).isPresent()) {
            throw new DuplicateResourceException("A cancellation request already exists for this policy");
        }
        if (endorsementRepository.existsByPolicyIdAndStatusAndEffectiveDateLessThan(
                policy.getId(),
                EndorsementStatus.SCHEDULED,
                request.effectiveDate()
        )) {
            throw new InvalidStateTransitionException(
                    "Scheduled endorsements before the cancellation date must be applied first"
            );
        }

        int remainingDays = Math.toIntExact(
                ChronoUnit.DAYS.between(request.effectiveDate(), policy.getEffectiveTo()) + 1
        );
        BigDecimal estimatedRefund = premiumCalculationService.calculate(
                policy.getProduct(),
                policy.getRiskInformation(),
                toQuoteSelections(policy.getSelectedCoverages()),
                remainingDays
        ).breakdown().totalPremium();
        CancellationStatus status = request.effectiveDate().isAfter(today)
                ? CancellationStatus.SCHEDULED
                : CancellationStatus.COMPLETED;
        Cancellation cancellation = cancellationRepository.save(new Cancellation(
                policy,
                request.effectiveDate(),
                status,
                request.reason().strip(),
                estimatedRefund,
                actor
        ));

        renewalService.withdrawOpenOffer(policy, request.effectiveDate(), "policy cancellation requested");
        cancelLaterEndorsements(policy, request.effectiveDate());
        if (status == CancellationStatus.COMPLETED) {
            policy.cancel(request.effectiveDate());
        }
        transactionRepository.save(new PolicyTransaction(
                policy,
                status == CancellationStatus.COMPLETED
                        ? PolicyTransactionType.CANCELLATION_APPLIED
                        : PolicyTransactionType.CANCELLATION_SCHEDULED,
                request.effectiveDate(),
                status == CancellationStatus.COMPLETED
                        ? "Policy cancellation completed; estimated refund " + estimatedRefund
                        : "Policy cancellation scheduled; estimated refund " + estimatedRefund,
                actor
        ));
        return CancellationResponse.from(cancellation);
    }

    @Transactional(readOnly = true)
    public CancellationResponse get(String policyNumber) {
        return cancellationRepository.findByPolicy_PolicyNumberIgnoreCase(policyNumber)
                .map(CancellationResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Cancellation", policyNumber));
    }

    @Transactional
    public int applyDueCancellations(LocalDate today) {
        List<Cancellation> due = cancellationRepository
                .findTop100ByStatusAndEffectiveDateLessThanEqualOrderByEffectiveDateAscIdAsc(
                        CancellationStatus.SCHEDULED,
                        today
                );
        int applied = 0;
        for (Cancellation cancellation : due) {
            Policy policy = policyRepository.findByIdForUpdate(cancellation.getPolicy().getId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Policy", cancellation.getPolicy().getPolicyNumber()
                    ));
            Cancellation lockedCancellation = cancellationRepository.findByIdForUpdate(cancellation.getId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Cancellation", cancellation.getCancellationNumber()
                    ));
            if (lockedCancellation.getStatus() != CancellationStatus.SCHEDULED
                    || lockedCancellation.getEffectiveDate().isAfter(today)) {
                continue;
            }
            policy.cancel(lockedCancellation.getEffectiveDate());
            lockedCancellation.complete();
            transactionRepository.save(new PolicyTransaction(
                    policy,
                    PolicyTransactionType.CANCELLATION_APPLIED,
                    lockedCancellation.getEffectiveDate(),
                    "Scheduled policy cancellation completed; estimated refund "
                            + lockedCancellation.getRefundAmount(),
                    SYSTEM_ACTOR
            ));
            applied++;
        }
        return applied;
    }

    private void validateRequest(Policy policy, CancellationRequest request, LocalDate today) {
        if (policy.getStatus() != PolicyStatus.BOUND && policy.getStatus() != PolicyStatus.ACTIVE) {
            throw new InvalidStateTransitionException("Only bound or active policies can be cancelled");
        }
        if (request.effectiveDate().isBefore(today)
                || request.effectiveDate().isBefore(policy.getEffectiveFrom())
                || request.effectiveDate().isAfter(policy.getEffectiveTo())) {
            throw new InvalidRequestException(
                    "Cancellation effectiveDate must be today or later and within the policy term"
            );
        }
        String reason = request.reason() == null ? "" : request.reason().strip();
        if (reason.length() < 10 || reason.length() > 500) {
            throw new InvalidRequestException("Cancellation reason must contain 10 to 500 characters");
        }
    }

    private void cancelLaterEndorsements(Policy policy, LocalDate effectiveDate) {
        List<Endorsement> scheduled = endorsementRepository
                .findAllByPolicyIdAndStatusAndEffectiveDateGreaterThanEqualOrderByEffectiveDateAscIdAsc(
                        policy.getId(),
                        EndorsementStatus.SCHEDULED,
                        effectiveDate
                );
        for (Endorsement endorsement : scheduled) {
            endorsement.cancel();
            transactionRepository.save(new PolicyTransaction(
                    policy,
                    PolicyTransactionType.ENDORSEMENT_CANCELLED,
                    endorsement.getEffectiveDate(),
                    "Scheduled endorsement " + endorsement.getEndorsementNumber()
                            + " cancelled with policy cancellation",
                    SYSTEM_ACTOR
            ));
        }
    }

    private List<QuoteCoverageSelection> toQuoteSelections(
            com.fasterxml.jackson.databind.JsonNode coverages
    ) {
        List<SelectedCoverage> selected = objectMapper.convertValue(coverages, new TypeReference<>() {
        });
        return selected.stream()
                .map(coverage -> new QuoteCoverageSelection(
                        coverage.coverageId(),
                        coverage.coverageCode(),
                        coverage.coverageName(),
                        coverage.required(),
                        coverage.baseRate(),
                        coverage.limit()
                ))
                .toList();
    }

    private Policy findPolicyForUpdate(String policyNumber) {
        return policyRepository.findByPolicyNumberForUpdate(policyNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Policy", policyNumber));
    }
}
