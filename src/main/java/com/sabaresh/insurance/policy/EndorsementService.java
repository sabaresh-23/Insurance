package com.sabaresh.insurance.policy;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sabaresh.insurance.product.ProductCoverage;
import com.sabaresh.insurance.product.ProductCoverageRepository;
import com.sabaresh.insurance.quote.PremiumBreakdown;
import com.sabaresh.insurance.quote.PremiumCalculationResult;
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
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class EndorsementService {

    private static final String SYSTEM_ACTOR = "SYSTEM";
    private static final BigDecimal MAX_DATABASE_AMOUNT = new BigDecimal("99999999999999999.99");

    private final PolicyRepository policyRepository;
    private final PolicyVersionRepository versionRepository;
    private final EndorsementRepository endorsementRepository;
    private final PolicyTransactionRepository transactionRepository;
    private final ProductCoverageRepository productCoverageRepository;
    private final CancellationRepository cancellationRepository;
    private final PremiumCalculationService premiumCalculationService;
    private final ObjectMapper objectMapper;
    private final RenewalService renewalService;

    public EndorsementService(
            PolicyRepository policyRepository,
            PolicyVersionRepository versionRepository,
            EndorsementRepository endorsementRepository,
            PolicyTransactionRepository transactionRepository,
            ProductCoverageRepository productCoverageRepository,
            CancellationRepository cancellationRepository,
            PremiumCalculationService premiumCalculationService,
            ObjectMapper objectMapper,
            RenewalService renewalService
    ) {
        this.policyRepository = policyRepository;
        this.versionRepository = versionRepository;
        this.endorsementRepository = endorsementRepository;
        this.transactionRepository = transactionRepository;
        this.productCoverageRepository = productCoverageRepository;
        this.cancellationRepository = cancellationRepository;
        this.premiumCalculationService = premiumCalculationService;
        this.objectMapper = objectMapper;
        this.renewalService = renewalService;
    }

    @Transactional
    public EndorsementResponse create(String policyNumber, EndorsementRequest request, String actor) {
        Policy policy = findPolicyForUpdate(policyNumber);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        validateEndorsement(policy, request, today);

        PolicyVersion baseVersion = versionRepository.findTopByPolicyIdOrderByVersionNumberDesc(policy.getId())
                .orElseThrow(() -> new InvalidStateTransitionException("Policy has no current version to endorse"));
        JsonNodeState currentState = new JsonNodeState(
                baseVersion.getInsuredDetails(),
                baseVersion.getSelectedCoverages(),
                baseVersion.getInsuredItems()
        );
        ObjectNode insuredDetails = updateCustomerInformation(
                currentState.insuredDetails(),
                request.customerInformation()
        );
        List<QuoteCoverageSelection> currentSelections = toQuoteSelections(currentState.coverages());
        List<QuoteCoverageSelection> revisedSelections = request.coverages() == null
                ? currentSelections
                : resolveCoverageChanges(policy, request.coverages());
        ArrayNode insuredItems = request.insuredItems() == null
                ? (ArrayNode) currentState.insuredItems().deepCopy()
                : objectMapper.valueToTree(normalizeInsuredItems(request.insuredItems()));
        ObjectNode riskInformation = revisedRiskInformation(
                baseVersion.getRiskInformation(),
                request.insuredItems(),
                insuredItems
        );

        int remainingDays = Math.toIntExact(
                ChronoUnit.DAYS.between(request.effectiveDate(), policy.getEffectiveTo()) + 1
        );
        PremiumCalculationResult existingRemaining = premiumCalculationService.calculate(
                policy.getProduct(),
                baseVersion.getRiskInformation(),
                currentSelections,
                remainingDays
        );
        PremiumCalculationResult revisedRemaining = premiumCalculationService.calculate(
                policy.getProduct(),
                riskInformation,
                revisedSelections,
                remainingDays
        );
        List<SelectedCoverage> revisedCoverageSnapshots = cumulativeCoverages(
                currentState.coverages(),
                existingRemaining.coverages(),
                revisedRemaining.coverages()
        );
        PremiumBreakdown revisedPremium = cumulativePremium(
                baseVersion,
                existingRemaining.breakdown(),
                revisedRemaining.breakdown(),
                revisedCoverageSnapshots
        );

        int versionNumber = baseVersion.getVersionNumber() + 1;
        PolicyVersion version = versionRepository.save(new PolicyVersion(
                policy,
                versionNumber,
                request.effectiveDate(),
                insuredDetails,
                objectMapper.valueToTree(revisedCoverageSnapshots),
                insuredItems,
                riskInformation,
                revisedPremium.currency(),
                revisedPremium.basePremium(),
                revisedPremium.coveragePremium(),
                revisedPremium.riskLoading(),
                revisedPremium.additionalCharges(),
                revisedPremium.discountAmount(),
                revisedPremium.totalPremium()
        ));
        EndorsementStatus status = request.effectiveDate().isAfter(today)
                ? EndorsementStatus.SCHEDULED
                : EndorsementStatus.APPLIED;
        Endorsement endorsement = endorsementRepository.save(new Endorsement(
                policy,
                version,
                request.effectiveDate(),
                status,
                changeSummary(
                        request,
                        revisedCoverageSnapshots,
                        insuredItems,
                        revisedPremium.totalPremium().subtract(baseVersion.getTotalPremium())
                ),
                actor
        ));
        renewalService.withdrawOpenOffer(policy, request.effectiveDate(), "policy terms changed");

        if (status == EndorsementStatus.APPLIED) {
            policy.applyVersion(version);
        }
        transactionRepository.save(new PolicyTransaction(
                policy,
                status == EndorsementStatus.APPLIED
                        ? PolicyTransactionType.ENDORSEMENT_APPLIED
                        : PolicyTransactionType.ENDORSEMENT_SCHEDULED,
                request.effectiveDate(),
                status == EndorsementStatus.APPLIED
                        ? "Policy endorsement applied"
                        : "Policy endorsement scheduled",
                actor
        ));
        return EndorsementResponse.from(endorsement);
    }

    @Transactional(readOnly = true)
    public List<EndorsementResponse> list(String policyNumber) {
        findPolicy(policyNumber);
        return endorsementRepository
                .findAllByPolicy_PolicyNumberIgnoreCaseOrderByEffectiveDateAscIdAsc(policyNumber)
                .stream()
                .map(EndorsementResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public EndorsementResponse get(String policyNumber, String endorsementNumber) {
        findPolicy(policyNumber);
        Endorsement endorsement = endorsementRepository.findForPolicy(policyNumber, endorsementNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Endorsement", endorsementNumber));
        return EndorsementResponse.from(endorsement);
    }

    @Transactional(readOnly = true)
    public List<PolicyVersionResponse> versions(String policyNumber) {
        Policy policy = findPolicy(policyNumber);
        return versionRepository.findAllByPolicyIdOrderByVersionNumberAsc(policy.getId())
                .stream()
                .map(PolicyVersionResponse::from)
                .toList();
    }

    @Transactional
    public int applyDueEndorsements(LocalDate today) {
        List<Endorsement> due = endorsementRepository
                .findTop100ByStatusAndEffectiveDateLessThanEqualOrderByEffectiveDateAscIdAsc(
                        EndorsementStatus.SCHEDULED,
                        today
                );
        for (Endorsement endorsement : due) {
            Policy policy = policyRepository.findByIdForUpdate(endorsement.getPolicy().getId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Policy", endorsement.getPolicy().getPolicyNumber()
                    ));
                    Endorsement lockedEndorsement = endorsementRepository.findByIdForUpdate(endorsement.getId())
                            .orElseThrow(() -> new ResourceNotFoundException(
                                    "Endorsement", endorsement.getEndorsementNumber()
                            ));
                    if (lockedEndorsement.getStatus() != EndorsementStatus.SCHEDULED
                            || lockedEndorsement.getEffectiveDate().isAfter(today)) {
                        continue;
                    }
                    lockedEndorsement.markApplied();
                    policy.applyVersion(lockedEndorsement.getPolicyVersion());
            transactionRepository.save(new PolicyTransaction(
                    policy,
                    PolicyTransactionType.ENDORSEMENT_APPLIED,
                            lockedEndorsement.getEffectiveDate(),
                    "Scheduled policy endorsement applied",
                    SYSTEM_ACTOR
            ));
        }
        return due.size();
    }

    private void validateEndorsement(Policy policy, EndorsementRequest request, LocalDate today) {
        if (policy.getStatus() != PolicyStatus.BOUND && policy.getStatus() != PolicyStatus.ACTIVE) {
            throw new InvalidStateTransitionException("Only bound or active policies can be endorsed");
        }
        if (cancellationRepository.findByPolicyId(policy.getId()).isPresent()) {
            throw new InvalidStateTransitionException("A policy with a cancellation request cannot be endorsed");
        }
        if (request.effectiveDate().isBefore(today)) {
            throw new InvalidRequestException("Endorsement effectiveDate cannot be in the past");
        }
        if (request.effectiveDate().isBefore(policy.getEffectiveFrom())
                || request.effectiveDate().isAfter(policy.getEffectiveTo())) {
            throw new InvalidRequestException("Endorsement effectiveDate must fall within the policy term");
        }
        boolean hasCustomerChanges = request.customerInformation() != null
                && request.customerInformation().hasChanges();
        if (!hasCustomerChanges && request.coverages() == null && request.insuredItems() == null) {
            throw new InvalidRequestException("An endorsement must include at least one policy change");
        }
        if (endorsementRepository.existsByPolicyIdAndEffectiveDate(policy.getId(), request.effectiveDate())) {
            throw new DuplicateResourceException("An endorsement already exists for this effective date");
        }
        endorsementRepository.findTopByPolicyIdOrderByEffectiveDateDesc(policy.getId())
                .filter(latest -> request.effectiveDate().isBefore(latest.getEffectiveDate()))
                .ifPresent(latest -> {
                    throw new InvalidRequestException(
                            "Endorsement effective dates must be submitted in chronological order"
                    );
                });
    }

    private ObjectNode updateCustomerInformation(
            JsonNode current,
            CustomerInformationUpdateRequest update
    ) {
        if (update == null || !update.hasChanges()) {
            return (ObjectNode) current.deepCopy();
        }
        if (!current.isObject()) {
            throw new InvalidStateTransitionException("Policy insured details are not a JSON object");
        }
        ObjectNode revised = (ObjectNode) current.deepCopy();
        if (update.firstName() != null) {
            revised.put("firstName", requiredText(update.firstName(), 100, "firstName"));
        }
        if (update.lastName() != null) {
            revised.put("lastName", requiredText(update.lastName(), 100, "lastName"));
        }
        if (update.email() != null) {
            revised.put("email", update.email().strip().toLowerCase(Locale.ROOT));
        }
        if (update.phoneNumber() != null) {
            String phone = update.phoneNumber().strip();
            if (phone.isEmpty()) {
                revised.putNull("phoneNumber");
            } else {
                revised.put("phoneNumber", phone);
            }
        }
        return revised;
    }

    private List<QuoteCoverageSelection> toQuoteSelections(JsonNode coverages) {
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

    private List<QuoteCoverageSelection> resolveCoverageChanges(
            Policy policy,
            List<EndorsementCoverageRequest> requested
    ) {
        List<ProductCoverage> productCoverages = productCoverageRepository.findAllForProduct(
                policy.getProduct().getId()
        );
        Map<Long, ProductCoverage> available = new HashMap<>();
        for (ProductCoverage productCoverage : productCoverages) {
            available.put(productCoverage.getCoverage().getId(), productCoverage);
        }
        Set<Long> selectedIds = new HashSet<>();
        List<QuoteCoverageSelection> selections = new ArrayList<>();
        for (EndorsementCoverageRequest coverage : requested) {
            if (!selectedIds.add(coverage.coverageId())) {
                throw new InvalidRequestException("A coverage can only be included once in an endorsement");
            }
            ProductCoverage productCoverage = available.get(coverage.coverageId());
            if (productCoverage == null) {
                throw new InvalidRequestException("Endorsed coverage is not offered by this product");
            }
            selections.add(new QuoteCoverageSelection(
                    productCoverage.getCoverage().getId(),
                    productCoverage.getCoverage().getCoverageCode(),
                    productCoverage.getCoverage().getCoverageName(),
                    productCoverage.isRequired(),
                    productCoverage.getBaseRate(),
                    coverage.limit()
            ));
        }
        for (ProductCoverage productCoverage : productCoverages) {
            if (productCoverage.isRequired() && !selectedIds.contains(productCoverage.getCoverage().getId())) {
                throw new InvalidRequestException(
                        "Required coverage cannot be removed: " + productCoverage.getCoverage().getCoverageCode()
                );
            }
        }
        return List.copyOf(selections);
    }

    private List<InsuredItemRequest> normalizeInsuredItems(List<InsuredItemRequest> items) {
        Set<String> itemIds = new HashSet<>();
        List<InsuredItemRequest> normalized = new ArrayList<>();
        for (InsuredItemRequest item : items) {
            String itemId = requiredText(item.itemId(), 64, "itemId");
            if (!itemIds.add(itemId)) {
                throw new InvalidRequestException("Insured item IDs must be unique within a policy");
            }
            if (item.insuredValue() == null || item.insuredValue().signum() <= 0) {
                throw new InvalidRequestException("Insured item values must be greater than zero");
            }
            normalized.add(new InsuredItemRequest(
                    itemId,
                    requiredText(item.itemType(), 64, "itemType"),
                    requiredText(item.description(), 200, "description"),
                    item.insuredValue()
            ));
        }
        return List.copyOf(normalized);
    }

    private ObjectNode revisedRiskInformation(
            JsonNode current,
            List<InsuredItemRequest> requestedItems,
            ArrayNode insuredItems
    ) {
        if (requestedItems == null) {
            return (ObjectNode) current.deepCopy();
        }
        if (!current.isObject()) {
            throw new InvalidStateTransitionException("Policy risk information is not a JSON object");
        }
        BigDecimal insuredValue = BigDecimal.ZERO;
        for (JsonNode item : insuredItems) {
            insuredValue = insuredValue.add(item.path("insuredValue").decimalValue());
        }
        ObjectNode revised = (ObjectNode) current.deepCopy();
        revised.put("insuredValue", insuredValue);
        return revised;
    }

    private String requiredText(String value, int maxLength, String field) {
        if (value == null || value.isBlank() || value.strip().length() > maxLength) {
            throw new InvalidRequestException(field + " must contain 1 to "
                    + maxLength + " non-whitespace characters");
        }
        return value.strip();
    }

    private List<SelectedCoverage> cumulativeCoverages(
            JsonNode previousCoverageNode,
            List<SelectedCoverage> previousRemaining,
            List<SelectedCoverage> revisedRemaining
    ) {
        List<SelectedCoverage> previous = objectMapper.convertValue(
                previousCoverageNode,
                new TypeReference<>() {
                }
        );
        Map<Long, SelectedCoverage> previousById = indexByCoverageId(previous);
        Map<Long, BigDecimal> previousRemainingById = new HashMap<>();
        for (SelectedCoverage coverage : previousRemaining) {
            previousRemainingById.put(coverage.coverageId(), coverage.premium());
        }

        List<SelectedCoverage> cumulative = new ArrayList<>();
        for (SelectedCoverage revised : revisedRemaining) {
            SelectedCoverage prior = previousById.get(revised.coverageId());
            BigDecimal priorTotal = prior == null ? BigDecimal.ZERO : prior.premium();
            BigDecimal remainingPrior = previousRemainingById.getOrDefault(
                    revised.coverageId(), BigDecimal.ZERO
            );
            BigDecimal total = priorTotal.subtract(remainingPrior).add(revised.premium());
            if (total.signum() < 0 || total.compareTo(MAX_DATABASE_AMOUNT) > 0) {
                throw new InvalidRequestException("Endorsed coverage premium is outside the supported range");
            }
            cumulative.add(new SelectedCoverage(
                    revised.coverageId(),
                    revised.coverageCode(),
                    revised.coverageName(),
                    revised.required(),
                    revised.baseRate(),
                    revised.limit(),
                    total.setScale(2, RoundingMode.HALF_UP)
            ));
        }
        return List.copyOf(cumulative);
    }

    private Map<Long, SelectedCoverage> indexByCoverageId(List<SelectedCoverage> coverages) {
        Map<Long, SelectedCoverage> indexed = new HashMap<>();
        for (SelectedCoverage coverage : coverages) {
            indexed.put(coverage.coverageId(), coverage);
        }
        return indexed;
    }

    private PremiumBreakdown cumulativePremium(
            PolicyVersion previous,
            PremiumBreakdown previousRemaining,
            PremiumBreakdown revisedRemaining,
            List<SelectedCoverage> coverages
    ) {
        BigDecimal base = adjust(previous.getBasePremium(), previousRemaining.basePremium(),
                revisedRemaining.basePremium(), "base premium");
        BigDecimal coverage = coverages.stream()
                .map(SelectedCoverage::premium)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal risk = adjust(previous.getRiskLoading(), previousRemaining.riskLoading(),
                revisedRemaining.riskLoading(), "risk loading");
        BigDecimal charges = adjust(previous.getAdditionalCharges(), previousRemaining.additionalCharges(),
                revisedRemaining.additionalCharges(), "additional charges");
        BigDecimal discount = adjust(previous.getDiscountAmount(), previousRemaining.discountAmount(),
                revisedRemaining.discountAmount(), "discount");
        BigDecimal total = base.add(coverage).add(risk).add(charges).subtract(discount)
                .setScale(2, RoundingMode.HALF_UP);
        validateAmount("total premium", total);
        return new PremiumBreakdown(
                previous.getCurrency(),
                previous.getPolicy().getDurationDays(),
                base,
                coverage,
                risk,
                charges,
                discount,
                total
        );
    }

    private BigDecimal adjust(BigDecimal previous, BigDecimal previousRemaining, BigDecimal revisedRemaining, String name) {
        BigDecimal amount = previous.subtract(previousRemaining).add(revisedRemaining)
                .setScale(2, RoundingMode.HALF_UP);
        validateAmount(name, amount);
        return amount;
    }

    private void validateAmount(String name, BigDecimal amount) {
        if (amount.signum() < 0 || amount.compareTo(MAX_DATABASE_AMOUNT) > 0) {
            throw new InvalidRequestException("Endorsed " + name + " is outside the supported range");
        }
    }

    private ObjectNode changeSummary(
            EndorsementRequest request,
            List<SelectedCoverage> coverages,
            ArrayNode insuredItems,
            BigDecimal premiumDelta
    ) {
        ObjectNode summary = objectMapper.createObjectNode();
        if (request.customerInformation() != null && request.customerInformation().hasChanges()) {
            summary.put("customerInformationUpdated", true);
        }
        if (request.coverages() != null) {
            summary.set("coverages", objectMapper.valueToTree(coverages));
        }
        if (request.insuredItems() != null) {
            summary.set("insuredItems", insuredItems.deepCopy());
        }
        summary.put("premiumChange", premiumDelta);
        return summary;
    }

    private Policy findPolicy(String policyNumber) {
        return policyRepository.findByPolicyNumberIgnoreCase(policyNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Policy", policyNumber));
    }

    private Policy findPolicyForUpdate(String policyNumber) {
        return policyRepository.findByPolicyNumberForUpdate(policyNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Policy", policyNumber));
    }

    private record JsonNodeState(
            com.fasterxml.jackson.databind.JsonNode insuredDetails,
            com.fasterxml.jackson.databind.JsonNode coverages,
            com.fasterxml.jackson.databind.JsonNode insuredItems
    ) {
    }
}
