package com.sabaresh.insurance.policy;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sabaresh.insurance.quote.PremiumCalculationService;
import com.sabaresh.insurance.quote.PremiumCalculationResult;
import com.sabaresh.insurance.quote.QuoteCoverageSelection;
import com.sabaresh.insurance.quote.SelectedCoverage;
import com.sabaresh.insurance.shared.DuplicateResourceException;
import com.sabaresh.insurance.shared.InvalidRequestException;
import com.sabaresh.insurance.shared.InvalidStateTransitionException;
import com.sabaresh.insurance.shared.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

@Service
public class RenewalService {

    private static final String SYSTEM_ACTOR = "SYSTEM";
    private static final List<RenewalStatus> FINAL_OFFER_STATUSES = List.of(
            RenewalStatus.ACCEPTED,
            RenewalStatus.DECLINED,
            RenewalStatus.EXPIRED
    );

    private final PolicyRepository policyRepository;
    private final RenewalRepository renewalRepository;
    private final PolicyVersionRepository versionRepository;
    private final CancellationRepository cancellationRepository;
    private final EndorsementRepository endorsementRepository;
    private final PolicyTransactionRepository transactionRepository;
    private final PremiumCalculationService premiumCalculationService;
    private final ObjectMapper objectMapper;

    public RenewalService(
            PolicyRepository policyRepository,
            RenewalRepository renewalRepository,
            PolicyVersionRepository versionRepository,
            CancellationRepository cancellationRepository,
            EndorsementRepository endorsementRepository,
            PolicyTransactionRepository transactionRepository,
            PremiumCalculationService premiumCalculationService,
            ObjectMapper objectMapper
    ) {
        this.policyRepository = policyRepository;
        this.renewalRepository = renewalRepository;
        this.versionRepository = versionRepository;
        this.cancellationRepository = cancellationRepository;
        this.endorsementRepository = endorsementRepository;
        this.transactionRepository = transactionRepository;
        this.premiumCalculationService = premiumCalculationService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public RenewalResponse createOffer(String policyNumber, String actor) {
        Policy policy = findPolicyForUpdate(policyNumber);
        return RenewalResponse.from(createOffer(policy, actor, LocalDate.now(ZoneOffset.UTC)));
    }

    @Transactional(readOnly = true)
    public List<RenewalResponse> list(String policyNumber) {
        findPolicy(policyNumber);
        return renewalRepository
                .findAllByPolicy_PolicyNumberIgnoreCaseOrderByCreatedAtAscIdAsc(policyNumber)
                .stream()
                .map(RenewalResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public RenewalResponse get(String policyNumber, String renewalNumber) {
        findPolicy(policyNumber);
        return renewalRepository.findForPolicy(policyNumber, renewalNumber)
                .map(RenewalResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Renewal", renewalNumber));
    }

    @Transactional
    public RenewalResponse accept(String policyNumber, String renewalNumber, String actor) {
        Policy policy = findPolicyForUpdate(policyNumber);
        Renewal renewal = renewalRepository.findForPolicyForUpdate(policyNumber, renewalNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Renewal", renewalNumber));
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        validateOfferForDecision(policy, renewal, today);
        if (endorsementRepository.existsByPolicyIdAndStatus(policy.getId(), EndorsementStatus.SCHEDULED)) {
            throw new InvalidStateTransitionException(
                    "Scheduled endorsements must be applied before accepting this renewal"
            );
        }
        PolicyVersion currentVersion = versionRepository
                .findTopByPolicyIdOrderByVersionNumberDesc(policy.getId())
                .orElseThrow(() -> new InvalidStateTransitionException("Policy has no version to renew"));
        if (currentVersion.getVersionNumber() != renewal.getSourceVersionNumber()) {
            throw new InvalidStateTransitionException(
                    "Policy terms changed after the renewal offer was created"
            );
        }
        if (cancellationRepository.findByPolicyId(policy.getId()).isPresent()) {
            throw new InvalidStateTransitionException("A policy with a cancellation request cannot be renewed");
        }

        Instant now = Instant.now();
        Policy renewedPolicy = policyRepository.save(new Policy(policy, renewal, now));
        versionRepository.save(new PolicyVersion(
                renewedPolicy,
                1,
                renewal.getEffectiveFrom(),
                renewal.getInsuredDetails(),
                renewal.getSelectedCoverages(),
                renewal.getInsuredItems(),
                renewal.getRiskInformation(),
                renewal.getCurrency(),
                renewal.getBasePremium(),
                renewal.getCoveragePremium(),
                renewal.getRiskLoading(),
                renewal.getAdditionalCharges(),
                renewal.getDiscountAmount(),
                renewal.getTotalPremium()
        ));
        renewal.accept(renewedPolicy);
        policy.markRenewed();
        transactionRepository.save(new PolicyTransaction(
                policy,
                PolicyTransactionType.RENEWAL_ACCEPTED,
                renewal.getEffectiveFrom(),
                "Renewal offer accepted; replacement policy " + renewedPolicy.getPolicyNumber(),
                actor
        ));
        transactionRepository.save(new PolicyTransaction(
                renewedPolicy,
                PolicyTransactionType.RENEWAL_ISSUED,
                renewal.getEffectiveFrom(),
                "Renewal policy issued from " + policy.getPolicyNumber(),
                actor
        ));
        return RenewalResponse.from(renewal);
    }

    @Transactional
    public RenewalResponse decline(
            String policyNumber,
            String renewalNumber,
            String reason,
            String actor
    ) {
        String decisionReason = reason == null ? "" : reason.strip();
        if (decisionReason.length() < 10 || decisionReason.length() > 500) {
            throw new InvalidRequestException("Renewal decline reason must contain 10 to 500 characters");
        }
        Policy policy = findPolicyForUpdate(policyNumber);
        Renewal renewal = renewalRepository.findForPolicyForUpdate(policyNumber, renewalNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Renewal", renewalNumber));
        validateOfferForDecision(policy, renewal, LocalDate.now(ZoneOffset.UTC));
        renewal.decline(decisionReason);
        transactionRepository.save(new PolicyTransaction(
                policy,
                PolicyTransactionType.RENEWAL_DECLINED,
                renewal.getEffectiveFrom(),
                "Renewal offer declined",
                actor
        ));
        return RenewalResponse.from(renewal);
    }

    @Transactional
    public int generateUpcomingOffers(LocalDate today, int leadDays) {
        if (leadDays < 1 || leadDays > 366) {
            throw new InvalidRequestException("Renewal offer lead days must be between 1 and 366");
        }
        LocalDate lastEligibleDate = today.plusDays(leadDays);
        int generated = 0;
        int pageNumber = 0;
        Page<Policy> policies;
        do {
            policies = policyRepository.findAllByStatusAndEffectiveToBetween(
                        PolicyStatus.ACTIVE,
                        today,
                        lastEligibleDate,
                        PageRequest.of(
                                pageNumber,
                                100,
                                Sort.by(Sort.Order.asc("effectiveTo"), Sort.Order.asc("id"))
                        )
                );
            for (Policy policy : policies.getContent()) {
                if (!renewalRepository.existsByPolicyIdAndStatus(policy.getId(), RenewalStatus.OFFERED)
                        && !renewalRepository.existsByPolicyIdAndStatusIn(policy.getId(), FINAL_OFFER_STATUSES)
                        && cancellationRepository.findByPolicyId(policy.getId()).isEmpty()
                        && !endorsementRepository.existsByPolicyIdAndStatus(
                        policy.getId(), EndorsementStatus.SCHEDULED
                )) {
                    createOffer(policy, SYSTEM_ACTOR, today);
                    generated++;
                }
            }
            pageNumber++;
        } while (policies.hasNext());
        return generated;
    }

    @Transactional
    public int expireOffers(LocalDate today) {
        List<Renewal> expired = renewalRepository
                .findTop100ByStatusAndExpiresOnBeforeOrderByExpiresOnAscIdAsc(RenewalStatus.OFFERED, today);
        for (Renewal renewal : expired) {
            renewal.expire();
            transactionRepository.save(new PolicyTransaction(
                    renewal.getPolicy(),
                    PolicyTransactionType.RENEWAL_EXPIRED,
                    renewal.getExpiresOn(),
                    "Renewal offer " + renewal.getRenewalNumber() + " expired",
                    SYSTEM_ACTOR
            ));
        }
        return expired.size();
    }

    @Transactional
    public void withdrawOpenOffer(Policy policy, LocalDate effectiveOn, String reason) {
        renewalRepository.findFirstByPolicyIdAndStatusOrderByCreatedAtDesc(
                policy.getId(), RenewalStatus.OFFERED
        ).ifPresent(renewal -> {
            renewal.withdraw();
            transactionRepository.save(new PolicyTransaction(
                    policy,
                    PolicyTransactionType.RENEWAL_WITHDRAWN,
                    effectiveOn,
                    "Renewal offer withdrawn: " + reason,
                    SYSTEM_ACTOR
            ));
        });
    }

    private Renewal createOffer(Policy policy, String actor, LocalDate today) {
        if (policy.getStatus() != PolicyStatus.ACTIVE) {
            throw new InvalidStateTransitionException("Only active policies can receive renewal offers");
        }
        if (policy.getEffectiveTo().isBefore(today)) {
            throw new InvalidStateTransitionException("Expired policies cannot receive renewal offers");
        }
        if (renewalRepository.existsByPolicyIdAndStatus(policy.getId(), RenewalStatus.OFFERED)) {
            throw new DuplicateResourceException("An active renewal offer already exists");
        }
        if (renewalRepository.existsByPolicyIdAndStatusIn(policy.getId(), FINAL_OFFER_STATUSES)) {
            throw new InvalidStateTransitionException("A renewal offer was already finalized for this policy");
        }
        if (cancellationRepository.findByPolicyId(policy.getId()).isPresent()) {
            throw new InvalidStateTransitionException("A policy with a cancellation request cannot be renewed");
        }
        if (endorsementRepository.existsByPolicyIdAndStatus(policy.getId(), EndorsementStatus.SCHEDULED)) {
            throw new InvalidStateTransitionException(
                    "Scheduled endorsements must be applied before generating a renewal offer"
            );
        }

        PolicyVersion currentVersion = versionRepository
                .findTopByPolicyIdOrderByVersionNumberDesc(policy.getId())
                .orElseThrow(() -> new InvalidStateTransitionException("Policy has no version to renew"));
        LocalDate effectiveFrom = policy.getEffectiveTo().plusDays(1);
        LocalDate effectiveTo = effectiveFrom.plusDays(policy.getDurationDays() - 1L);
        List<QuoteCoverageSelection> selections = toQuoteSelections(currentVersion.getSelectedCoverages());
        PremiumCalculationResult premium = premiumCalculationService.calculate(
                policy.getProduct(),
                currentVersion.getRiskInformation(),
                selections,
                policy.getDurationDays()
        );
        Renewal renewal = renewalRepository.save(new Renewal(
                policy,
                currentVersion.getVersionNumber(),
                policy.getEffectiveTo(),
                effectiveFrom,
                effectiveTo,
                policy.getProductSnapshot(),
                objectMapper.valueToTree(premium.coverages()),
                currentVersion.getRiskInformation(),
                currentVersion.getInsuredDetails(),
                currentVersion.getInsuredItems(),
                premium.breakdown().currency(),
                premium.breakdown().basePremium(),
                premium.breakdown().coveragePremium(),
                premium.breakdown().riskLoading(),
                premium.breakdown().additionalCharges(),
                premium.breakdown().discountAmount(),
                premium.breakdown().totalPremium(),
                actor
        ));
        transactionRepository.save(new PolicyTransaction(
                policy,
                PolicyTransactionType.RENEWAL_OFFERED,
                effectiveFrom,
                "Renewal offer " + renewal.getRenewalNumber() + " created",
                actor
        ));
        return renewal;
    }

    private void validateOfferForDecision(Policy policy, Renewal renewal, LocalDate today) {
        if (!renewal.getPolicy().equals(policy)) {
            throw new ResourceNotFoundException("Renewal", renewal.getRenewalNumber());
        }
        if (renewal.getStatus() != RenewalStatus.OFFERED) {
            throw new InvalidStateTransitionException("Only an offered renewal can be accepted or declined");
        }
        if (today.isAfter(renewal.getExpiresOn())) {
            throw new InvalidStateTransitionException("Renewal offer has expired");
        }
        if (policy.getStatus() != PolicyStatus.ACTIVE) {
            throw new InvalidStateTransitionException("Only an active policy can be renewed");
        }
    }

    private List<QuoteCoverageSelection> toQuoteSelections(com.fasterxml.jackson.databind.JsonNode coverages) {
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

    private Policy findPolicy(String policyNumber) {
        return policyRepository.findByPolicyNumberIgnoreCase(policyNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Policy", policyNumber));
    }

    private Policy findPolicyForUpdate(String policyNumber) {
        return policyRepository.findByPolicyNumberForUpdate(policyNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Policy", policyNumber));
    }
}
