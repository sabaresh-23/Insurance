package com.sabaresh.insurance.policy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sabaresh.insurance.quote.PremiumCalculationService;
import com.sabaresh.insurance.shared.InvalidStateTransitionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RenewalServiceTest {

    private PolicyRepository policyRepository;
    private RenewalRepository renewalRepository;
    private PolicyVersionRepository versionRepository;
    private CancellationRepository cancellationRepository;
    private EndorsementRepository endorsementRepository;
    private PolicyTransactionRepository transactionRepository;
    private RenewalService service;

    @BeforeEach
    void setUp() {
        policyRepository = mock(PolicyRepository.class);
        renewalRepository = mock(RenewalRepository.class);
        versionRepository = mock(PolicyVersionRepository.class);
        cancellationRepository = mock(CancellationRepository.class);
        endorsementRepository = mock(EndorsementRepository.class);
        transactionRepository = mock(PolicyTransactionRepository.class);
        service = new RenewalService(
                policyRepository,
                renewalRepository,
                versionRepository,
                cancellationRepository,
                endorsementRepository,
                transactionRepository,
                new PremiumCalculationService(),
                new ObjectMapper()
        );
        when(renewalRepository.save(any(Renewal.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(policyRepository.save(any(Policy.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(versionRepository.save(any(PolicyVersion.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(transactionRepository.save(any(PolicyTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void createsOfferWithRepricedPremiumAndNextTermDates() {
        PolicyWorkflowTestFixtures.Fixture fixture = PolicyWorkflowTestFixtures.activePolicy();
        stubPolicy(fixture);

        RenewalResponse response = service.createOffer(fixture.policy().getPolicyNumber(), "agent@example.com");

        assertEquals(RenewalStatus.OFFERED, response.status());
        assertEquals(fixture.policy().getEffectiveTo().plusDays(1), response.effectiveFrom());
        assertEquals(response.effectiveFrom().plusDays(364), response.effectiveTo());
        assertEquals("200.00", response.premium().totalPremium().toPlainString());
        assertEquals(fixture.policy().getEffectiveTo(), response.expiresOn());
    }

    @Test
    void acceptingOfferCreatesLinkedBoundPolicyAndPreservesOfferTerms() {
        PolicyWorkflowTestFixtures.Fixture fixture = PolicyWorkflowTestFixtures.activePolicy();
        stubPolicy(fixture);
        RenewalResponse offered = service.createOffer(fixture.policy().getPolicyNumber(), "agent@example.com");
        org.mockito.ArgumentCaptor<Renewal> renewalCaptor = org.mockito.ArgumentCaptor.forClass(Renewal.class);
        verify(renewalRepository).save(renewalCaptor.capture());
        Renewal renewal = renewalCaptor.getValue();
        when(renewalRepository.findForPolicyForUpdate(fixture.policy().getPolicyNumber(), offered.renewalNumber()))
                .thenReturn(Optional.of(renewal));

        RenewalResponse accepted = service.accept(
                fixture.policy().getPolicyNumber(),
                offered.renewalNumber(),
                "customer@example.com"
        );

        assertEquals(RenewalStatus.ACCEPTED, accepted.status());
        assertNotNull(accepted.renewedPolicyNumber());
        assertEquals(PolicyStatus.RENEWED, fixture.policy().getStatus());
        org.mockito.ArgumentCaptor<Policy> policyCaptor = org.mockito.ArgumentCaptor.forClass(Policy.class);
        verify(policyRepository).save(policyCaptor.capture());
        Policy renewedPolicy = policyCaptor.getValue();
        assertEquals(PolicyStatus.BOUND, renewedPolicy.getStatus());
        assertEquals(fixture.policy(), renewedPolicy.getRenewedFromPolicy());
        assertEquals(renewal.getEffectiveFrom(), renewedPolicy.getEffectiveFrom());
        assertEquals(
                fixture.policy().getPolicyNumber(),
                PolicyResponse.from(renewedPolicy).renewedFromPolicyNumber()
        );
        assertNull(PolicyResponse.from(renewedPolicy).quoteId());
        verify(versionRepository).save(any(PolicyVersion.class));
    }

    @Test
    void rejectsExpiredRenewalOffer() {
        PolicyWorkflowTestFixtures.Fixture fixture = PolicyWorkflowTestFixtures.activePolicy();
        stubPolicy(fixture);
        Renewal renewal = new Renewal(
                fixture.policy(),
                1,
                LocalDate.now(ZoneOffset.UTC).minusDays(1),
                fixture.policy().getEffectiveTo().plusDays(1),
                fixture.policy().getEffectiveTo().plusDays(365),
                fixture.policy().getProductSnapshot(),
                fixture.version().getSelectedCoverages(),
                fixture.version().getRiskInformation(),
                fixture.version().getInsuredDetails(),
                fixture.version().getInsuredItems(),
                "USD",
                fixture.version().getBasePremium(),
                fixture.version().getCoveragePremium(),
                fixture.version().getRiskLoading(),
                fixture.version().getAdditionalCharges(),
                fixture.version().getDiscountAmount(),
                fixture.version().getTotalPremium(),
                "SYSTEM"
        );
        when(renewalRepository.findForPolicyForUpdate(fixture.policy().getPolicyNumber(), renewal.getRenewalNumber()))
                .thenReturn(Optional.of(renewal));

        assertThrows(InvalidStateTransitionException.class, () -> service.accept(
                fixture.policy().getPolicyNumber(),
                renewal.getRenewalNumber(),
                "customer@example.com"
        ));

        verify(policyRepository, never()).save(any(Policy.class));
    }

    @Test
    void recordsRenewalDeclineReasonWithoutCreatingPolicy() {
        PolicyWorkflowTestFixtures.Fixture fixture = PolicyWorkflowTestFixtures.activePolicy();
        stubPolicy(fixture);
        RenewalResponse offered = service.createOffer(fixture.policy().getPolicyNumber(), "agent@example.com");
        org.mockito.ArgumentCaptor<Renewal> renewalCaptor = org.mockito.ArgumentCaptor.forClass(Renewal.class);
        verify(renewalRepository).save(renewalCaptor.capture());
        Renewal renewal = renewalCaptor.getValue();
        when(renewalRepository.findForPolicyForUpdate(fixture.policy().getPolicyNumber(), offered.renewalNumber()))
                .thenReturn(Optional.of(renewal));

        RenewalResponse declined = service.decline(
                fixture.policy().getPolicyNumber(),
                offered.renewalNumber(),
                "Customer declined renewal",
                "customer@example.com"
        );

        assertEquals(RenewalStatus.DECLINED, declined.status());
        assertEquals("Customer declined renewal", declined.decisionReason());
        verify(policyRepository, never()).save(any(Policy.class));
    }

    @Test
    void schedulerGeneratesOffersOnlyForItsExpirationWindow() {
        PolicyWorkflowTestFixtures.Fixture fixture = PolicyWorkflowTestFixtures.activePolicy();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        ReflectionTestUtils.setField(fixture.policy(), "effectiveTo", today.plusDays(20));
        when(policyRepository.findAllByStatusAndEffectiveToBetween(
                eq(PolicyStatus.ACTIVE),
                eq(today),
                eq(today.plusDays(30)),
                any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(fixture.policy())));
        when(versionRepository.findTopByPolicyIdOrderByVersionNumberDesc(1L))
                .thenReturn(Optional.of(fixture.version()));

        assertEquals(1, service.generateUpcomingOffers(today, 30));

        verify(renewalRepository).save(any(Renewal.class));
    }

    private void stubPolicy(PolicyWorkflowTestFixtures.Fixture fixture) {
        when(policyRepository.findByPolicyNumberForUpdate(fixture.policy().getPolicyNumber()))
                .thenReturn(Optional.of(fixture.policy()));
        when(versionRepository.findTopByPolicyIdOrderByVersionNumberDesc(1L))
                .thenReturn(Optional.of(fixture.version()));
    }
}
