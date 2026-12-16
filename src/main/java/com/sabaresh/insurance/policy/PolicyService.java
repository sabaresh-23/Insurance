package com.sabaresh.insurance.policy;

import com.fasterxml.jackson.databind.JsonNode;
import com.sabaresh.insurance.quote.Quote;
import com.sabaresh.insurance.quote.QuoteRepository;
import com.sabaresh.insurance.quote.QuoteStatus;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class PolicyService {

    private static final String SYSTEM_ACTOR = "SYSTEM";

    private final PolicyRepository policyRepository;
    private final PolicyVersionRepository versionRepository;
    private final PolicyTransactionRepository transactionRepository;
    private final QuoteRepository quoteRepository;

    public PolicyService(
            PolicyRepository policyRepository,
            PolicyVersionRepository versionRepository,
            PolicyTransactionRepository transactionRepository,
            QuoteRepository quoteRepository
    ) {
        this.policyRepository = policyRepository;
        this.versionRepository = versionRepository;
        this.transactionRepository = transactionRepository;
        this.quoteRepository = quoteRepository;
    }

    @Transactional
    public PolicyResponse issue(Long quoteId, String actor) {
        if (policyRepository.existsBySourceQuote_Id(quoteId)) {
            throw new DuplicateResourceException("An issued policy already exists for this quote");
        }
        Quote quote = quoteRepository.findByIdForUpdate(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Quote", quoteId));
        Instant now = Instant.now();
        LocalDate today = now.atZone(ZoneOffset.UTC).toLocalDate();
        if (quote.getStatus() != QuoteStatus.APPROVED || !now.isBefore(quote.getExpiresAt())) {
            throw new InvalidStateTransitionException("Only a current approved quote can be issued");
        }
        if (quote.getEffectiveTo().isBefore(today)) {
            throw new InvalidStateTransitionException("A policy cannot be issued after its coverage term has ended");
        }
        validateInitialInsuredItems(quote.getRiskInformation().get("insuredItems"));

        PolicyStatus initialStatus = quote.getEffectiveFrom().isAfter(today)
                ? PolicyStatus.BOUND
                : PolicyStatus.ACTIVE;
        quote.convertToPolicy(now);
        Policy policy = policyRepository.save(new Policy(quote, initialStatus, now));
        versionRepository.save(new PolicyVersion(
                policy,
                1,
                policy.getEffectiveFrom(),
                policy.getInsuredDetails(),
                policy.getSelectedCoverages(),
                policy.getInsuredItems(),
                policy.getRiskInformation(),
                policy.getCurrency(),
                policy.getBasePremium(),
                policy.getCoveragePremium(),
                policy.getRiskLoading(),
                policy.getAdditionalCharges(),
                policy.getDiscountAmount(),
                policy.getTotalPremium()
        ));
        transactionRepository.save(new PolicyTransaction(
                policy,
                PolicyTransactionType.ISSUED,
                quote.getEffectiveFrom(),
                "Policy issued from approved quote",
                actor
        ));
        return PolicyResponse.from(policy);
    }

    @Transactional(readOnly = true)
    public PolicyResponse getPolicy(String policyNumber) {
        return PolicyResponse.from(findPolicy(policyNumber));
    }

    @Transactional(readOnly = true)
    public PolicyPageResponse listPolicies(PolicyStatus status, Long customerId, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Policy> policies;
        if (customerId != null && status != null) {
            policies = policyRepository.findAllByCustomerIdAndStatus(
                    customerId, status, pageable
            );
        } else if (customerId != null) {
            policies = policyRepository.findAllByCustomerId(customerId, pageable);
        } else if (status != null) {
            policies = policyRepository.findAllByStatus(status, pageable);
        } else {
            policies = policyRepository.findAll(pageable);
        }
        List<PolicyResponse> results = policies.getContent().stream()
                .map(PolicyResponse::from)
                .toList();
        return new PolicyPageResponse(
                results,
                policies.getNumber(),
                policies.getSize(),
                policies.getTotalElements(),
                policies.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public List<PolicyTransactionResponse> getTransactions(String policyNumber) {
        findPolicy(policyNumber);
        return transactionRepository
                .findAllByPolicy_PolicyNumberIgnoreCaseOrderByRecordedAtAscIdAsc(policyNumber)
                .stream()
                .map(PolicyTransactionResponse::from)
                .toList();
    }

    @Transactional
    public int advanceLifecycle() {
        return advanceLifecycle(LocalDate.now(ZoneOffset.UTC));
    }

    @Transactional
    public int advanceLifecycle(LocalDate today) {
        int transitioned = expireEndedBoundPolicies(today);
        transitioned += activateStartedPolicies(today);
        transitioned += expireEndedActivePolicies(today);
        return transitioned;
    }

    private int expireEndedBoundPolicies(LocalDate today) {
        List<Policy> batch = policyRepository.findTop100ByStatusAndEffectiveToBeforeOrderByIdAsc(
                PolicyStatus.BOUND, today
        );
        for (Policy policy : batch) {
            policy.expire(today);
            recordLifecycleTransaction(
                    policy,
                    PolicyTransactionType.EXPIRED,
                    policy.getEffectiveTo().plusDays(1),
                    "Policy term ended before activation"
            );
        }
        return batch.size();
    }

    private int activateStartedPolicies(LocalDate today) {
        List<Policy> batch = policyRepository.findTop100ByStatusAndEffectiveFromLessThanEqualOrderByIdAsc(
                PolicyStatus.BOUND, today
        );
        for (Policy policy : batch) {
            policy.activate(today);
            recordLifecycleTransaction(
                    policy, PolicyTransactionType.ACTIVATED, policy.getEffectiveFrom(),
                    "Policy coverage period started"
            );
        }
        return batch.size();
    }

    private int expireEndedActivePolicies(LocalDate today) {
        List<Policy> batch = policyRepository.findTop100ByStatusAndEffectiveToBeforeOrderByIdAsc(
                PolicyStatus.ACTIVE, today
        );
        for (Policy policy : batch) {
            policy.expire(today);
            recordLifecycleTransaction(
                    policy, PolicyTransactionType.EXPIRED, policy.getEffectiveTo().plusDays(1),
                    "Policy coverage period ended"
            );
        }
        return batch.size();
    }

    private void recordLifecycleTransaction(
            Policy policy,
            PolicyTransactionType type,
            LocalDate effectiveOn,
            String description
    ) {
        transactionRepository.save(new PolicyTransaction(
                policy,
                type,
                effectiveOn,
                description,
                SYSTEM_ACTOR
        ));
    }

    private void validateInitialInsuredItems(JsonNode items) {
        if (items == null) {
            return;
        }
        if (!items.isArray()) {
            throw new InvalidRequestException("riskInformation.insuredItems must be an array");
        }
        Set<String> itemIds = new HashSet<>();
        for (JsonNode item : items) {
            JsonNode itemId = item.path("itemId");
            JsonNode itemType = item.path("itemType");
            JsonNode description = item.path("description");
            JsonNode insuredValue = item.path("insuredValue");
            if (!item.isObject()
                    || !nonBlankText(itemId, 64)
                    || !nonBlankText(itemType, 64)
                    || !nonBlankText(description, 200)
                    || !insuredValue.isNumber()
                    || insuredValue.decimalValue().signum() <= 0) {
                throw new InvalidRequestException("Each insured item must include a valid itemId, itemType, description, and positive insuredValue");
            }
            if (!itemIds.add(itemId.textValue().strip())) {
                throw new InvalidRequestException("Insured item IDs must be unique within a policy");
            }
        }
    }

    private boolean nonBlankText(JsonNode value, int maxLength) {
        return value.isTextual()
                && !value.textValue().isBlank()
                && value.textValue().strip().length() <= maxLength;
    }

    private Policy findPolicy(String policyNumber) {
        return policyRepository.findByPolicyNumberIgnoreCase(policyNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Policy", policyNumber));
    }
}
