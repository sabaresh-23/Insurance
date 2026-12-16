package com.sabaresh.insurance.claim;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.sabaresh.insurance.customer.Customer;
import com.sabaresh.insurance.policy.Cancellation;
import com.sabaresh.insurance.policy.CancellationRepository;
import com.sabaresh.insurance.policy.CancellationStatus;
import com.sabaresh.insurance.policy.Policy;
import com.sabaresh.insurance.policy.PolicyRepository;
import com.sabaresh.insurance.policy.PolicyStatus;
import com.sabaresh.insurance.product.InsuranceProduct;
import com.sabaresh.insurance.product.ProductType;
import com.sabaresh.insurance.quote.PremiumBreakdown;
import com.sabaresh.insurance.quote.Quote;
import com.sabaresh.insurance.shared.InvalidRequestException;
import com.sabaresh.insurance.shared.InvalidStateTransitionException;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClaimServiceTest {

    private PolicyRepository policyRepository;
    private CancellationRepository cancellationRepository;
    private ClaimRepository claimRepository;
    private ClaimTransactionRepository transactionRepository;
    private ClaimService service;

    @BeforeEach
    void setUp() {
        policyRepository = mock(PolicyRepository.class);
        cancellationRepository = mock(CancellationRepository.class);
        claimRepository = mock(ClaimRepository.class);
        transactionRepository = mock(ClaimTransactionRepository.class);
        service = new ClaimService(
                policyRepository,
                cancellationRepository,
                claimRepository,
                transactionRepository
        );
        when(claimRepository.save(any(Claim.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(transactionRepository.save(any(ClaimTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void submitsClaimAndRunsReviewApprovalSettlementAndClosureWithImmutableHistory() {
        Policy policy = policy(PolicyStatus.ACTIVE);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        when(policyRepository.findByPolicyNumberForUpdate(policy.getPolicyNumber()))
                .thenReturn(Optional.of(policy));

        ClaimResponse submitted = service.submit(
                new ClaimRequest(
                        policy.getPolicyNumber(),
                        today,
                        "Rear-end collision caused damage to the insured vehicle.",
                        new BigDecimal("1000.00")
                ),
                "customer@example.com"
        );
        org.mockito.ArgumentCaptor<Claim> claimCaptor = org.mockito.ArgumentCaptor.forClass(Claim.class);
        verify(claimRepository).save(claimCaptor.capture());
        Claim claim = claimCaptor.getValue();
        ReflectionTestUtils.setField(claim, "id", 1L);
        when(claimRepository.findByClaimNumberForUpdate(submitted.claimNumber())).thenReturn(Optional.of(claim));

        assertEquals(ClaimStatus.SUBMITTED, submitted.status());
        assertEquals(ClaimStatus.UNDER_REVIEW, service.beginReview(
                submitted.claimNumber(), "Initial review completed", "adjuster@example.com"
        ).status());
        assertEquals(ClaimStatus.APPROVED, service.approve(
                submitted.claimNumber(),
                new BigDecimal("750.00"),
                "Damage assessment supports partial approval",
                "adjuster@example.com"
        ).status());
        assertEquals(ClaimStatus.SETTLED, service.settle(
                submitted.claimNumber(), "PAY-12345", "adjuster@example.com"
        ).status());
        assertEquals(ClaimStatus.CLOSED, service.close(submitted.claimNumber(), "adjuster@example.com").status());

        org.mockito.ArgumentCaptor<ClaimTransaction> transactionCaptor =
                org.mockito.ArgumentCaptor.forClass(ClaimTransaction.class);
        verify(transactionRepository, org.mockito.Mockito.times(5)).save(transactionCaptor.capture());
        assertEquals(
                List.of(
                        ClaimTransactionType.SUBMITTED,
                        ClaimTransactionType.REVIEW_STARTED,
                        ClaimTransactionType.APPROVED,
                        ClaimTransactionType.SETTLED,
                        ClaimTransactionType.CLOSED
                ),
                transactionCaptor.getAllValues().stream().map(ClaimTransaction::getType).toList()
        );
        assertEquals(ClaimStatus.APPROVED, transactionCaptor.getAllValues().get(2).getClaimStatus());
        assertEquals(new BigDecimal("750.00"), claim.getApprovedAmount());
        assertEquals("PAY-12345", claim.getSettlementReference());
    }

    @Test
    void preventsApprovingMoreThanRequestedAndRejectsInvalidPolicyTermIncidents() {
        Policy policy = policy(PolicyStatus.ACTIVE);
        when(policyRepository.findByPolicyNumberForUpdate(policy.getPolicyNumber()))
                .thenReturn(Optional.of(policy));
        Claim claim = new Claim(
                policy,
                LocalDate.now(ZoneOffset.UTC),
                "The insured property was damaged in a covered event.",
                new BigDecimal("100.00")
        );
        ReflectionTestUtils.setField(claim, "id", 1L);
        claim.beginReview();
        when(claimRepository.findByClaimNumberForUpdate(claim.getClaimNumber())).thenReturn(Optional.of(claim));

        assertThrows(InvalidStateTransitionException.class, () -> service.approve(
                claim.getClaimNumber(),
                new BigDecimal("100.01"),
                "Supporting evidence confirms the claim",
                "adjuster@example.com"
        ));
        assertEquals(ClaimStatus.UNDER_REVIEW, claim.getStatus());

        assertThrows(InvalidRequestException.class, () -> service.submit(
                new ClaimRequest(
                        policy.getPolicyNumber(),
                        policy.getEffectiveFrom().minusDays(1),
                        "The insured property was damaged in a covered event.",
                        new BigDecimal("100.00")
                ),
                "customer@example.com"
        ));
        assertThrows(InvalidRequestException.class, () -> service.submit(
                new ClaimRequest(
                        policy.getPolicyNumber(),
                        LocalDate.now(ZoneOffset.UTC).plusDays(1),
                        "The insured property was damaged in a covered event.",
                        new BigDecimal("100.00")
                ),
                "customer@example.com"
        ));
        verify(claimRepository, never()).save(any(Claim.class));
    }

    @Test
    void rejectedClaimIsTerminalAndCannotBeSettled() {
        Policy policy = policy(PolicyStatus.ACTIVE);
        Claim claim = new Claim(
                policy,
                LocalDate.now(ZoneOffset.UTC),
                "The insured property was damaged in a covered event.",
                new BigDecimal("100.00")
        );
        ReflectionTestUtils.setField(claim, "id", 1L);
        claim.beginReview();
        when(claimRepository.findByClaimNumberForUpdate(claim.getClaimNumber())).thenReturn(Optional.of(claim));

        assertEquals(ClaimStatus.REJECTED, service.reject(
                claim.getClaimNumber(),
                "The reported event is excluded from coverage",
                "adjuster@example.com"
        ).status());
        assertThrows(InvalidStateTransitionException.class, () -> service.settle(
                claim.getClaimNumber(), "PAY-12345", "adjuster@example.com"
        ));
    }

    @Test
    void cancellationDateIsNotCoveredAndInvalidStatusTransitionsAreRejected() {
        Policy policy = policy(PolicyStatus.CANCELLED);
        LocalDate cancellationDate = LocalDate.now(ZoneOffset.UTC).minusDays(2);
        when(policyRepository.findByPolicyNumberForUpdate(policy.getPolicyNumber()))
                .thenReturn(Optional.of(policy));
        when(cancellationRepository.findByPolicyId(11L)).thenReturn(Optional.of(new Cancellation(
                policy,
                cancellationDate,
                CancellationStatus.COMPLETED,
                "Policy cancelled at customer request",
                BigDecimal.ZERO,
                "customer@example.com"
        )));

        assertThrows(InvalidRequestException.class, () -> service.submit(
                new ClaimRequest(
                        policy.getPolicyNumber(),
                        cancellationDate,
                        "The insured property was damaged in a covered event.",
                        new BigDecimal("100.00")
                ),
                "customer@example.com"
        ));
        ClaimResponse priorIncident = service.submit(
                new ClaimRequest(
                        policy.getPolicyNumber(),
                        cancellationDate.minusDays(1),
                        "The insured property was damaged in a covered event.",
                        new BigDecimal("100.00")
                ),
                "customer@example.com"
        );
        assertEquals(ClaimStatus.SUBMITTED, priorIncident.status());

        Claim claim = new Claim(
                policy,
                cancellationDate.minusDays(1),
                "The insured property was damaged in a covered event.",
                new BigDecimal("100.00")
        );
        assertThrows(InvalidStateTransitionException.class, () -> claim.settle("PAY-123"));
        verify(claimRepository).save(any(Claim.class));
    }

    @Test
    void scheduledCancellationAlsoExcludesIncidentsOnOrAfterItsEffectiveDate() {
        Policy policy = policy(PolicyStatus.ACTIVE);
        LocalDate effectiveDate = LocalDate.now(ZoneOffset.UTC).minusDays(2);
        when(policyRepository.findByPolicyNumberForUpdate(policy.getPolicyNumber()))
                .thenReturn(Optional.of(policy));
        when(cancellationRepository.findByPolicyId(11L)).thenReturn(Optional.of(new Cancellation(
                policy,
                effectiveDate,
                CancellationStatus.SCHEDULED,
                "Policy cancellation is scheduled by the customer",
                BigDecimal.TEN,
                "customer@example.com"
        )));

        assertThrows(InvalidRequestException.class, () -> service.submit(
                new ClaimRequest(
                        policy.getPolicyNumber(),
                        effectiveDate.plusDays(1),
                        "The insured property was damaged in a covered event.",
                        new BigDecimal("100.00")
                ),
                "customer@example.com"
        ));
        verify(claimRepository, never()).save(any(Claim.class));
    }

    private Policy policy(PolicyStatus status) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        InsuranceProduct product = new InsuranceProduct(
                "CLAIM-TEST",
                "Claim Test Product",
                ProductType.AUTO,
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode().put("basePremium", 100).put("currency", "USD"),
                today.minusDays(365),
                null
        );
        Quote quote = new Quote(
                new Customer("Casey", "Miller", "casey@example.com", null),
                product,
                today.minusDays(30),
                today.plusDays(30),
                Instant.now().plusSeconds(3600),
                new PremiumBreakdown(
                        "USD", 61, BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.TEN
                ),
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.arrayNode()
        );
        Policy policy = new Policy(quote, status, Instant.now());
        ReflectionTestUtils.setField(policy, "id", 11L);
        return policy;
    }
}
