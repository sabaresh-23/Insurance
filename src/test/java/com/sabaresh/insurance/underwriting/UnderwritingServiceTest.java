package com.sabaresh.insurance.underwriting;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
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
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UnderwritingServiceTest {

    private UnderwritingCaseRepository caseRepository;
    private UnderwritingDecisionRepository decisionRepository;
    private QuoteRepository quoteRepository;
    private UnderwritingService service;

    @BeforeEach
    void setUp() {
        caseRepository = mock(UnderwritingCaseRepository.class);
        decisionRepository = mock(UnderwritingDecisionRepository.class);
        quoteRepository = mock(QuoteRepository.class);
        service = new UnderwritingService(
                caseRepository,
                decisionRepository,
                quoteRepository,
                new UnderwritingRules(),
                new ObjectMapper()
        );
        when(caseRepository.save(any(UnderwritingCase.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(decisionRepository.save(any(UnderwritingDecision.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(decisionRepository.findAllByUnderwritingCaseIdOrderByCreatedAtAscIdAsc(any()))
                .thenReturn(List.of());
    }

    @Test
    void assessmentRefersMissingRequiredAnswersAndManualApprovalAddsHistory() {
        ObjectNode eligibility = JsonNodeFactory.instance.objectNode();
        eligibility.putArray("requiredQuestions").add("priorFraud");
        Quote quote = quote(eligibility, JsonNodeFactory.instance.objectNode(), Instant.now().plusSeconds(3600));
        when(caseRepository.findByQuoteId(42L)).thenReturn(Optional.empty());
        when(quoteRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(quote));

        UnderwritingCaseResponse assessment = service.assessQuote(42L);
        org.mockito.ArgumentCaptor<UnderwritingCase> caseCaptor =
                org.mockito.ArgumentCaptor.forClass(UnderwritingCase.class);
        verify(caseRepository).save(caseCaptor.capture());
        UnderwritingCase underwritingCase = caseCaptor.getValue();

        assertEquals(UnderwritingCaseStatus.PENDING_REVIEW, assessment.status());
        assertEquals(QuoteStatus.MANUAL_REVIEW, quote.getStatus());
        assertEquals("priorFraud",
                assessment.assessmentResult().path("missingQuestions").get(0).asText());

        when(caseRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(underwritingCase));
        UnderwritingCaseResponse approved = service.approve(
                9L,
                "reviewer@example.com",
                "  Reviewed supporting documents  "
        );

        assertEquals(UnderwritingCaseStatus.APPROVED, approved.status());
        assertEquals(QuoteStatus.APPROVED, quote.getStatus());
        org.mockito.ArgumentCaptor<UnderwritingDecision> decisionCaptor =
                org.mockito.ArgumentCaptor.forClass(UnderwritingDecision.class);
        verify(decisionRepository, times(2)).save(decisionCaptor.capture());
        assertEquals("Reviewed supporting documents", decisionCaptor.getAllValues().get(1).getReason());
    }

    @Test
    void rejectsDuplicateAssessmentBeforeLoadingQuote() {
        when(caseRepository.findByQuoteId(42L)).thenReturn(Optional.of(mock(UnderwritingCase.class)));

        assertThrows(DuplicateResourceException.class, () -> service.assessQuote(42L));

        verify(quoteRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void rejectsExpiredQuoteWithConflictAndDoesNotCreateCase() {
        Quote quote = quote(
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(),
                Instant.now().minusSeconds(1)
        );
        when(caseRepository.findByQuoteId(42L)).thenReturn(Optional.empty());
        when(quoteRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(quote));

        assertThrows(InvalidStateTransitionException.class, () -> service.assessQuote(42L));

        verify(caseRepository, never()).save(any(UnderwritingCase.class));
        assertEquals(QuoteStatus.PENDING_UNDERWRITING, quote.getStatus());
    }

    @Test
    void doesNotAllowManualDecisionForAnAutomaticallyApprovedCase() {
        ObjectNode eligibility = JsonNodeFactory.instance.objectNode();
        Quote quote = quote(eligibility, JsonNodeFactory.instance.objectNode(), Instant.now().plusSeconds(3600));
        when(caseRepository.findByQuoteId(42L)).thenReturn(Optional.empty());
        when(quoteRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(quote));
        service.assessQuote(42L);
        org.mockito.ArgumentCaptor<UnderwritingCase> caseCaptor =
                org.mockito.ArgumentCaptor.forClass(UnderwritingCase.class);
        verify(caseRepository).save(caseCaptor.capture());
        UnderwritingCase underwritingCase = caseCaptor.getValue();
        when(caseRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(underwritingCase));

        assertThrows(InvalidStateTransitionException.class,
                () -> service.decline(9L, "reviewer@example.com", "Not eligible"));

        assertEquals(QuoteStatus.APPROVED, quote.getStatus());
        verify(decisionRepository, times(1)).save(any(UnderwritingDecision.class));
    }

    private Quote quote(ObjectNode eligibilityRules, ObjectNode riskInformation, Instant expiresAt) {
        ObjectNode productSnapshot = JsonNodeFactory.instance.objectNode()
                .set("eligibilityRules", eligibilityRules);
        return new Quote(
                new Customer("Taylor", "Jones", "taylor@example.com", null),
                new InsuranceProduct(
                        "AUTO-01",
                        "Auto",
                        ProductType.AUTO,
                        JsonNodeFactory.instance.objectNode(),
                        eligibilityRules,
                        JsonNodeFactory.instance.objectNode(),
                        LocalDate.now(),
                        null
                ),
                LocalDate.now(),
                LocalDate.now().plusDays(364),
                expiresAt,
                new PremiumBreakdown(
                        "USD", 365, BigDecimal.ZERO, BigDecimal.ZERO,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
                ),
                riskInformation,
                productSnapshot,
                JsonNodeFactory.instance.arrayNode()
        );
    }
}
