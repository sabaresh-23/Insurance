package com.sabaresh.insurance.policy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.sabaresh.insurance.quote.PremiumCalculationService;
import com.sabaresh.insurance.shared.InvalidStateTransitionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CancellationServiceTest {

    private PolicyRepository policyRepository;
    private CancellationRepository cancellationRepository;
    private EndorsementRepository endorsementRepository;
    private RenewalService renewalService;
    private PolicyTransactionRepository transactionRepository;
    private CancellationService service;

    @BeforeEach
    void setUp() {
        policyRepository = mock(PolicyRepository.class);
        cancellationRepository = mock(CancellationRepository.class);
        endorsementRepository = mock(EndorsementRepository.class);
        renewalService = mock(RenewalService.class);
        transactionRepository = mock(PolicyTransactionRepository.class);
        service = new CancellationService(
                policyRepository,
                cancellationRepository,
                endorsementRepository,
                renewalService,
                transactionRepository,
                new PremiumCalculationService(),
                new ObjectMapper()
        );
        when(cancellationRepository.save(any(Cancellation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(transactionRepository.save(any(PolicyTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void immediateCancellationCompletesPolicyAndEstimatesFullTermRefund() {
        PolicyWorkflowTestFixtures.Fixture fixture = PolicyWorkflowTestFixtures.activePolicy();
        stubPolicy(fixture);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        CancellationResponse response = service.request(
                fixture.policy().getPolicyNumber(),
                new CancellationRequest(today, "Customer requested cancellation"),
                "customer@example.com"
        );

        assertEquals(CancellationStatus.COMPLETED, response.status());
        assertEquals("200.00", response.estimatedRefund().toPlainString());
        assertEquals(PolicyStatus.CANCELLED, fixture.policy().getStatus());
        verify(renewalService).withdrawOpenOffer(
                fixture.policy(), today, "policy cancellation requested"
        );
    }

    @Test
    void scheduledCancellationAppliesOnEffectiveDateAndCancelsLaterEndorsements() {
        PolicyWorkflowTestFixtures.Fixture fixture = PolicyWorkflowTestFixtures.activePolicy();
        stubPolicy(fixture);
        LocalDate effectiveDate = LocalDate.now(ZoneOffset.UTC).plusDays(30);
        Endorsement scheduledEndorsement = new Endorsement(
                fixture.policy(),
                fixture.version(),
                effectiveDate,
                EndorsementStatus.SCHEDULED,
                JsonNodeFactory.instance.objectNode(),
                "agent@example.com"
        );
        when(endorsementRepository.findAllByPolicyIdAndStatusAndEffectiveDateGreaterThanEqualOrderByEffectiveDateAscIdAsc(
                1L, EndorsementStatus.SCHEDULED, effectiveDate
        )).thenReturn(List.of(scheduledEndorsement));

        CancellationResponse response = service.request(
                fixture.policy().getPolicyNumber(),
                new CancellationRequest(effectiveDate, "Customer requested cancellation"),
                "agent@example.com"
        );
        org.mockito.ArgumentCaptor<Cancellation> cancellationCaptor =
                org.mockito.ArgumentCaptor.forClass(Cancellation.class);
        verify(cancellationRepository).save(cancellationCaptor.capture());
        Cancellation cancellation = cancellationCaptor.getValue();
        ReflectionTestUtils.setField(cancellation, "id", 2L);
        when(cancellationRepository.findTop100ByStatusAndEffectiveDateLessThanEqualOrderByEffectiveDateAscIdAsc(
                eq(CancellationStatus.SCHEDULED), eq(effectiveDate)
        )).thenReturn(List.of(cancellation));
        when(policyRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(fixture.policy()));
        when(cancellationRepository.findByIdForUpdate(cancellation.getId()))
                .thenReturn(Optional.of(cancellation));

        assertEquals(CancellationStatus.SCHEDULED, response.status());
        assertEquals("183.56", response.estimatedRefund().toPlainString());
        assertEquals(PolicyStatus.ACTIVE, fixture.policy().getStatus());
        assertEquals(EndorsementStatus.CANCELLED, scheduledEndorsement.getStatus());
        assertEquals(1, service.applyDueCancellations(effectiveDate));
        assertEquals(CancellationStatus.COMPLETED, cancellation.getStatus());
        assertEquals(PolicyStatus.CANCELLED, fixture.policy().getStatus());
    }

    @Test
    void rejectsCancellationWhenEarlierEndorsementIsStillScheduled() {
        PolicyWorkflowTestFixtures.Fixture fixture = PolicyWorkflowTestFixtures.activePolicy();
        stubPolicy(fixture);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate effectiveDate = today.plusDays(30);
        when(endorsementRepository.existsByPolicyIdAndStatusAndEffectiveDateLessThan(
                1L, EndorsementStatus.SCHEDULED, effectiveDate
        )).thenReturn(true);

        assertThrows(InvalidStateTransitionException.class, () -> service.request(
                fixture.policy().getPolicyNumber(),
                new CancellationRequest(effectiveDate, "Customer requested cancellation"),
                "customer@example.com"
        ));

        verify(cancellationRepository, never()).save(any(Cancellation.class));
    }

    private void stubPolicy(PolicyWorkflowTestFixtures.Fixture fixture) {
        when(policyRepository.findByPolicyNumberForUpdate(fixture.policy().getPolicyNumber()))
                .thenReturn(Optional.of(fixture.policy()));
        when(cancellationRepository.findByPolicyId(1L)).thenReturn(Optional.empty());
    }
}
