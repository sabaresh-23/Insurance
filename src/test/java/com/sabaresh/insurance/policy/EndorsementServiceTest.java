package com.sabaresh.insurance.policy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sabaresh.insurance.customer.Customer;
import com.sabaresh.insurance.product.Coverage;
import com.sabaresh.insurance.product.InsuranceProduct;
import com.sabaresh.insurance.product.ProductCoverage;
import com.sabaresh.insurance.product.ProductCoverageRepository;
import com.sabaresh.insurance.product.ProductType;
import com.sabaresh.insurance.quote.PremiumBreakdown;
import com.sabaresh.insurance.quote.PremiumCalculationService;
import com.sabaresh.insurance.quote.Quote;
import com.sabaresh.insurance.quote.SelectedCoverage;
import com.sabaresh.insurance.shared.InvalidRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EndorsementServiceTest {

    private PolicyRepository policyRepository;
    private PolicyVersionRepository versionRepository;
    private EndorsementRepository endorsementRepository;
    private PolicyTransactionRepository transactionRepository;
    private ProductCoverageRepository productCoverageRepository;
    private CancellationRepository cancellationRepository;
    private EndorsementService service;

    @BeforeEach
    void setUp() {
        policyRepository = mock(PolicyRepository.class);
        versionRepository = mock(PolicyVersionRepository.class);
        endorsementRepository = mock(EndorsementRepository.class);
        transactionRepository = mock(PolicyTransactionRepository.class);
        productCoverageRepository = mock(ProductCoverageRepository.class);
        cancellationRepository = mock(CancellationRepository.class);
        service = new EndorsementService(
                policyRepository,
                versionRepository,
                endorsementRepository,
                transactionRepository,
                productCoverageRepository,
                cancellationRepository,
                new PremiumCalculationService(),
                new ObjectMapper(),
                mock(RenewalService.class)
        );
        when(versionRepository.save(any(PolicyVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(endorsementRepository.save(any(Endorsement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(transactionRepository.save(any(PolicyTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void appliesCustomerCoverageAndInsuredItemChangesAsNewVersionWithProratedPremium() {
        PolicyFixture fixture = policyFixture();
        stubPolicy(fixture);

        EndorsementResponse response = service.create(
                fixture.policy().getPolicyNumber(),
                new EndorsementRequest(
                        LocalDate.now(ZoneOffset.UTC),
                        new CustomerInformationUpdateRequest("  Alex  ", null, null, null),
                        List.of(new EndorsementCoverageRequest(5L, new BigDecimal("2000.00"))),
                        List.of(new InsuredItemRequest("car-2", "AUTO", "Second vehicle", new BigDecimal("5000.00")))
                ),
                "agent@example.com"
        );

        assertEquals(EndorsementStatus.APPLIED, response.status());
        assertEquals(2, response.versionNumber());
        assertEquals("Alex", fixture.policy().getInsuredDetails().path("firstName").asText());
        assertEquals(0, fixture.policy().getSelectedCoverages().get(0).path("limit").decimalValue()
                .compareTo(new BigDecimal("2000.00")));
        assertEquals(new BigDecimal("300.00"), fixture.policy().getTotalPremium());
        assertEquals("car-2", fixture.policy().getInsuredItems().get(0).path("itemId").asText());
        assertEquals(0, fixture.policy().getRiskInformation().path("insuredValue").decimalValue()
                .compareTo(new BigDecimal("5000.00")));

        org.mockito.ArgumentCaptor<PolicyVersion> versionCaptor =
                org.mockito.ArgumentCaptor.forClass(PolicyVersion.class);
        verify(versionRepository).save(versionCaptor.capture());
        assertEquals(2, versionCaptor.getValue().getVersionNumber());
        assertEquals(0, versionCaptor.getValue().getRiskInformation().path("insuredValue").decimalValue()
                .compareTo(new BigDecimal("5000.00")));
        org.mockito.ArgumentCaptor<PolicyTransaction> transactionCaptor =
                org.mockito.ArgumentCaptor.forClass(PolicyTransaction.class);
        verify(transactionRepository).save(transactionCaptor.capture());
        assertEquals(PolicyTransactionType.ENDORSEMENT_APPLIED, transactionCaptor.getValue().getTransactionType());
        assertEquals("agent@example.com", transactionCaptor.getValue().getPerformedBy());
    }

    @Test
    void schedulesFutureEndorsementWithoutChangingCurrentPolicyUntilEffectiveDate() {
        PolicyFixture fixture = policyFixture();
        stubPolicy(fixture);
        LocalDate effectiveDate = LocalDate.now(ZoneOffset.UTC).plusDays(30);
        EndorsementResponse response = service.create(
                fixture.policy().getPolicyNumber(),
                new EndorsementRequest(
                        effectiveDate,
                        null,
                        List.of(new EndorsementCoverageRequest(5L, new BigDecimal("2000.00"))),
                        null
                ),
                "agent@example.com"
        );
        org.mockito.ArgumentCaptor<Endorsement> endorsementCaptor =
                org.mockito.ArgumentCaptor.forClass(Endorsement.class);
        verify(endorsementRepository).save(endorsementCaptor.capture());
        Endorsement endorsement = endorsementCaptor.getValue();
        ReflectionTestUtils.setField(endorsement, "id", 1L);
        when(policyRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(fixture.policy()));
        when(endorsementRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(endorsement));
        when(endorsementRepository.findTop100ByStatusAndEffectiveDateLessThanEqualOrderByEffectiveDateAscIdAsc(
                eq(EndorsementStatus.SCHEDULED), eq(effectiveDate)
        )).thenReturn(List.of(endorsement));

        assertEquals(EndorsementStatus.SCHEDULED, response.status());
        assertEquals(0, fixture.policy().getSelectedCoverages().get(0).path("limit").decimalValue()
                .compareTo(new BigDecimal("1000.00")));
        assertEquals(new BigDecimal("200.00"), fixture.policy().getTotalPremium());

        assertEquals(1, service.applyDueEndorsements(effectiveDate));

        assertEquals(EndorsementStatus.APPLIED, endorsement.getStatus());
        assertEquals(0, fixture.policy().getSelectedCoverages().get(0).path("limit").decimalValue()
                .compareTo(new BigDecimal("2000.00")));
        verify(transactionRepository, times(2)).save(any(PolicyTransaction.class));
    }

    @Test
    void rejectsRemovalOfRequiredCoverageWithoutPersistingARevision() {
        PolicyFixture fixture = policyFixture();
        stubPolicy(fixture);

        assertThrows(InvalidRequestException.class, () -> service.create(
                fixture.policy().getPolicyNumber(),
                new EndorsementRequest(LocalDate.now(ZoneOffset.UTC), null, List.of(), null),
                "agent@example.com"
        ));

        verify(versionRepository, never()).save(any(PolicyVersion.class));
        verify(endorsementRepository, never()).save(any(Endorsement.class));
    }

    @Test
    void rejectsBackdatedEndorsements() {
        PolicyFixture fixture = policyFixture();
        stubPolicy(fixture);

        assertThrows(InvalidRequestException.class, () -> service.create(
                fixture.policy().getPolicyNumber(),
                new EndorsementRequest(LocalDate.now(ZoneOffset.UTC).minusDays(1), null, null, null),
                "agent@example.com"
        ));

        verify(versionRepository, never()).save(any(PolicyVersion.class));
    }

    private void stubPolicy(PolicyFixture fixture) {
        when(policyRepository.findByPolicyNumberForUpdate(fixture.policy().getPolicyNumber()))
                .thenReturn(Optional.of(fixture.policy()));
        when(endorsementRepository.existsByPolicyIdAndEffectiveDate(eq(1L), any(LocalDate.class)))
                .thenReturn(false);
        when(endorsementRepository.findTopByPolicyIdOrderByEffectiveDateDesc(1L))
                .thenReturn(Optional.empty());
        when(versionRepository.findTopByPolicyIdOrderByVersionNumberDesc(1L))
                .thenReturn(Optional.of(fixture.version()));
        when(productCoverageRepository.findAllForProduct(9L))
                .thenReturn(List.of(fixture.productCoverage()));
    }

    private PolicyFixture policyFixture() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        ObjectNode premiumConfiguration = JsonNodeFactory.instance.objectNode()
                .put("basePremium", new BigDecimal("100.00"))
                .put("currency", "USD");
        InsuranceProduct product = new InsuranceProduct(
                "AUTO-01",
                "Automobile Protection",
                ProductType.AUTO,
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(),
                premiumConfiguration,
                today.minusDays(30),
                null
        );
        ReflectionTestUtils.setField(product, "id", 9L);
        Coverage coverage = new Coverage("LIABILITY", "Liability", null);
        ReflectionTestUtils.setField(coverage, "id", 5L);
        ProductCoverage productCoverage = new ProductCoverage(
                product,
                coverage,
                true,
                new BigDecimal("0.100000")
        );
        ArrayNode selectedCoverages = JsonNodeFactory.instance.arrayNode();
        selectedCoverages.addObject()
                .put("coverageId", 5)
                .put("coverageCode", "LIABILITY")
                .put("coverageName", "Liability")
                .put("required", true)
                .put("baseRate", new BigDecimal("0.100000"))
                .put("limit", new BigDecimal("1000.00"))
                .put("premium", new BigDecimal("100.00"));
        Quote quote = new Quote(
                new Customer("Jordan", "Taylor", "jordan@example.com", null),
                product,
                today.minusDays(10),
                today.plusDays(364),
                Instant.now().plusSeconds(3600),
                new PremiumBreakdown(
                        "USD",
                        365,
                        new BigDecimal("100.00"),
                        new BigDecimal("100.00"),
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        new BigDecimal("200.00")
                ),
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(),
                selectedCoverages
        );
        Policy policy = new Policy(quote, PolicyStatus.ACTIVE, Instant.now());
        ReflectionTestUtils.setField(policy, "id", 1L);
        List<SelectedCoverage> coverages = List.of(new SelectedCoverage(
                5L,
                "LIABILITY",
                "Liability",
                true,
                new BigDecimal("0.100000"),
                new BigDecimal("1000.00"),
                new BigDecimal("100.00")
        ));
        PolicyVersion version = new PolicyVersion(
                policy,
                1,
                policy.getEffectiveFrom(),
                policy.getInsuredDetails(),
                new ObjectMapper().valueToTree(coverages),
                policy.getInsuredItems(),
                policy.getRiskInformation(),
                "USD",
                new BigDecimal("100.00"),
                new BigDecimal("100.00"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("200.00")
        );
        return new PolicyFixture(policy, version, productCoverage);
    }

    private record PolicyFixture(Policy policy, PolicyVersion version, ProductCoverage productCoverage) {
    }
}
