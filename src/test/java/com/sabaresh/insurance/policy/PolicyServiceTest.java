package com.sabaresh.insurance.policy;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.sabaresh.insurance.customer.Customer;
import com.sabaresh.insurance.product.InsuranceProduct;
import com.sabaresh.insurance.product.ProductType;
import com.sabaresh.insurance.quote.PremiumBreakdown;
import com.sabaresh.insurance.quote.Quote;
import com.sabaresh.insurance.quote.QuoteRepository;
import com.sabaresh.insurance.quote.QuoteStatus;
import com.sabaresh.insurance.shared.DuplicateResourceException;
import com.sabaresh.insurance.shared.InvalidStateTransitionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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

class PolicyServiceTest {

    private PolicyRepository policyRepository;
    private PolicyVersionRepository versionRepository;
    private PolicyTransactionRepository transactionRepository;
    private QuoteRepository quoteRepository;
    private PolicyService service;

    @BeforeEach
    void setUp() {
        policyRepository = mock(PolicyRepository.class);
        versionRepository = mock(PolicyVersionRepository.class);
        transactionRepository = mock(PolicyTransactionRepository.class);
        quoteRepository = mock(QuoteRepository.class);
        service = new PolicyService(policyRepository, versionRepository, transactionRepository, quoteRepository);
        when(policyRepository.save(any(Policy.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(versionRepository.save(any(PolicyVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(transactionRepository.save(any(PolicyTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void issuesFutureApprovedQuoteAsBoundPolicyAndConvertsQuote() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Quote quote = approvedQuote(today.plusDays(2), today.plusDays(366));
        when(policyRepository.existsBySourceQuote_Id(81L)).thenReturn(false);
        when(quoteRepository.findByIdForUpdate(81L)).thenReturn(Optional.of(quote));

        PolicyResponse policy = service.issue(81L, "customer@example.com");

        assertEquals(PolicyStatus.BOUND, policy.status());
        assertEquals(QuoteStatus.CONVERTED, quote.getStatus());
        assertEquals(quote.getTotalPremium(), policy.totalPremium());
        org.mockito.ArgumentCaptor<Policy> policyCaptor = org.mockito.ArgumentCaptor.forClass(Policy.class);
        verify(policyRepository).save(policyCaptor.capture());
        assertEquals(quote.getSelectedCoverages(), policyCaptor.getValue().getSelectedCoverages());
        org.mockito.ArgumentCaptor<PolicyVersion> versionCaptor =
                org.mockito.ArgumentCaptor.forClass(PolicyVersion.class);
        verify(versionRepository).save(versionCaptor.capture());
        assertEquals(1, versionCaptor.getValue().getVersionNumber());
        org.mockito.ArgumentCaptor<PolicyTransaction> transactionCaptor =
                org.mockito.ArgumentCaptor.forClass(PolicyTransaction.class);
        verify(transactionRepository).save(transactionCaptor.capture());
        assertEquals(PolicyTransactionType.ISSUED, transactionCaptor.getValue().getTransactionType());
        assertEquals("customer@example.com", transactionCaptor.getValue().getPerformedBy());
    }

    @Test
    void issuesPolicyAsActiveWhenCoverageHasAlreadyStarted() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Quote quote = approvedQuote(today, today.plusDays(30));
        when(policyRepository.existsBySourceQuote_Id(81L)).thenReturn(false);
        when(quoteRepository.findByIdForUpdate(81L)).thenReturn(Optional.of(quote));

        PolicyResponse policy = service.issue(81L, "agent@example.com");

        assertEquals(PolicyStatus.ACTIVE, policy.status());
        assertEquals(QuoteStatus.CONVERTED, quote.getStatus());
    }

    @Test
    void rejectsIssuanceWhenQuoteIsNotApproved() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Quote quote = quote(today, today.plusDays(30), Instant.now().plusSeconds(3600));
        when(policyRepository.existsBySourceQuote_Id(81L)).thenReturn(false);
        when(quoteRepository.findByIdForUpdate(81L)).thenReturn(Optional.of(quote));

        assertThrows(InvalidStateTransitionException.class, () -> service.issue(81L, "agent@example.com"));

        assertEquals(QuoteStatus.PENDING_UNDERWRITING, quote.getStatus());
        verify(policyRepository, never()).save(any(Policy.class));
        verify(transactionRepository, never()).save(any(PolicyTransaction.class));
    }

    @Test
    void rejectsRepeatedIssuance() {
        when(policyRepository.existsBySourceQuote_Id(81L)).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> service.issue(81L, "agent@example.com"));

        verify(quoteRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void advancesBoundPoliciesToActiveAndRecordsLifecycleHistory() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Policy policy = new Policy(
                approvedQuote(today, today.plusDays(10)),
                PolicyStatus.BOUND,
                Instant.now()
        );
        when(policyRepository.findTop100ByStatusAndEffectiveToBeforeOrderByIdAsc(
                eq(PolicyStatus.BOUND), any(LocalDate.class)
        )).thenReturn(List.of());
        when(policyRepository.findTop100ByStatusAndEffectiveFromLessThanEqualOrderByIdAsc(
                eq(PolicyStatus.BOUND), any(LocalDate.class)
        )).thenAnswer(invocation -> policy.getStatus() == PolicyStatus.BOUND ? List.of(policy) : List.of());
        when(policyRepository.findTop100ByStatusAndEffectiveToBeforeOrderByIdAsc(
                eq(PolicyStatus.ACTIVE), any(LocalDate.class)
        )).thenReturn(List.of());

        int transitioned = service.advanceLifecycle();

        assertEquals(1, transitioned);
        assertEquals(PolicyStatus.ACTIVE, policy.getStatus());
        org.mockito.ArgumentCaptor<PolicyTransaction> transactionCaptor =
                org.mockito.ArgumentCaptor.forClass(PolicyTransaction.class);
        verify(transactionRepository).save(transactionCaptor.capture());
        assertEquals(PolicyTransactionType.ACTIVATED, transactionCaptor.getValue().getTransactionType());
        assertEquals("SYSTEM", transactionCaptor.getValue().getPerformedBy());
    }

    @Test
    void expiresActivePoliciesOnlyAfterTheirInclusiveEffectiveEndDate() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Policy policy = new Policy(
                approvedQuote(today.minusDays(30), today.minusDays(1)),
                PolicyStatus.ACTIVE,
                Instant.now()
        );
        when(policyRepository.findTop100ByStatusAndEffectiveToBeforeOrderByIdAsc(
                eq(PolicyStatus.BOUND), any(LocalDate.class)
        )).thenReturn(List.of());
        when(policyRepository.findTop100ByStatusAndEffectiveFromLessThanEqualOrderByIdAsc(
                eq(PolicyStatus.BOUND), any(LocalDate.class)
        )).thenReturn(List.of());
        when(policyRepository.findTop100ByStatusAndEffectiveToBeforeOrderByIdAsc(
                eq(PolicyStatus.ACTIVE), any(LocalDate.class)
        )).thenAnswer(invocation -> policy.getStatus() == PolicyStatus.ACTIVE ? List.of(policy) : List.of());

        int transitioned = service.advanceLifecycle();

        assertEquals(1, transitioned);
        assertEquals(PolicyStatus.EXPIRED, policy.getStatus());
        verify(transactionRepository, times(1)).save(any(PolicyTransaction.class));
    }

    private Quote approvedQuote(LocalDate effectiveFrom, LocalDate effectiveTo) {
        Quote quote = quote(effectiveFrom, effectiveTo, Instant.now().plusSeconds(3600));
        quote.approveUnderwriting(Instant.now());
        return quote;
    }

    private Quote quote(LocalDate effectiveFrom, LocalDate effectiveTo, Instant expiresAt) {
        return new Quote(
                new Customer("Jordan", "Taylor", "jordan@example.com", null),
                new InsuranceProduct(
                        "AUTO-01",
                        "Automobile Protection",
                        ProductType.AUTO,
                        JsonNodeFactory.instance.objectNode(),
                        JsonNodeFactory.instance.objectNode(),
                        JsonNodeFactory.instance.objectNode(),
                        effectiveFrom.minusDays(1),
                        null
                ),
                effectiveFrom,
                effectiveTo,
                expiresAt,
                new PremiumBreakdown(
                        "USD",
                        java.time.temporal.ChronoUnit.DAYS.between(effectiveFrom, effectiveTo) + 1,
                        new BigDecimal("100.00"),
                        new BigDecimal("25.00"),
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        new BigDecimal("125.00")
                ),
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.arrayNode()
        );
    }
}
