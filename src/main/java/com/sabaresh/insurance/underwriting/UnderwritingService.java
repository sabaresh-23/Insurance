package com.sabaresh.insurance.underwriting;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.List;
import java.util.stream.Collectors;

@Service
public class UnderwritingService {

    private static final String SYSTEM_ACTOR = "SYSTEM";

    private final UnderwritingCaseRepository caseRepository;
    private final UnderwritingDecisionRepository decisionRepository;
    private final QuoteRepository quoteRepository;
    private final UnderwritingRules underwritingRules;
    private final ObjectMapper objectMapper;

    public UnderwritingService(
            UnderwritingCaseRepository caseRepository,
            UnderwritingDecisionRepository decisionRepository,
            QuoteRepository quoteRepository,
            UnderwritingRules underwritingRules,
            ObjectMapper objectMapper
    ) {
        this.caseRepository = caseRepository;
        this.decisionRepository = decisionRepository;
        this.quoteRepository = quoteRepository;
        this.underwritingRules = underwritingRules;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public UnderwritingCaseResponse assessQuote(Long quoteId) {
        if (caseRepository.findByQuoteId(quoteId).isPresent()) {
            throw new DuplicateResourceException("Quote has already been assessed");
        }
        Quote quote = quoteRepository.findByIdForUpdate(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Quote", quoteId));
        if (quote.getStatus() != QuoteStatus.PENDING_UNDERWRITING
                || !Instant.now().isBefore(quote.getExpiresAt())) {
            throw new InvalidStateTransitionException("Quote is not available for underwriting");
        }

        UnderwritingEvaluation evaluation = underwritingRules.evaluate(
                quote.getProductSnapshot().path("eligibilityRules"),
                quote.getRiskInformation()
        );
        Instant assessedAt = Instant.now();
        UnderwritingCase underwritingCase = new UnderwritingCase(
                quote,
                evaluation,
                objectMapper.valueToTree(evaluation),
                assessedAt
        );

        UnderwritingDecisionType decisionType = switch (evaluation.outcome()) {
            case APPROVE -> {
                quote.approveUnderwriting(assessedAt);
                yield UnderwritingDecisionType.AUTO_APPROVED;
            }
            case DECLINE -> {
                quote.declineUnderwriting(assessedAt);
                yield UnderwritingDecisionType.AUTO_DECLINED;
            }
            case REFER -> {
                quote.referToUnderwriting(assessedAt);
                yield UnderwritingDecisionType.REFERRED;
            }
        };
        UnderwritingCase savedCase = caseRepository.save(underwritingCase);
        decisionRepository.save(new UnderwritingDecision(
                savedCase,
                decisionType,
                decisionSummary(evaluation),
                SYSTEM_ACTOR
        ));
        return toResponse(savedCase);
    }

    @Transactional
    public UnderwritingCaseResponse approve(Long caseId, String reviewer, String reason) {
        String decisionReason = normalizeReason(reason);
        UnderwritingCase underwritingCase = findCaseForUpdate(caseId);
        Instant now = Instant.now();
        underwritingCase.approveManually();
        underwritingCase.getQuote().approveUnderwriting(now);
        decisionRepository.save(new UnderwritingDecision(
                underwritingCase,
                UnderwritingDecisionType.MANUAL_APPROVED,
                decisionReason,
                reviewer
        ));
        return toResponse(underwritingCase);
    }

    @Transactional
    public UnderwritingCaseResponse decline(Long caseId, String reviewer, String reason) {
        String decisionReason = normalizeReason(reason);
        UnderwritingCase underwritingCase = findCaseForUpdate(caseId);
        Instant now = Instant.now();
        underwritingCase.declineManually();
        underwritingCase.getQuote().declineUnderwriting(now);
        decisionRepository.save(new UnderwritingDecision(
                underwritingCase,
                UnderwritingDecisionType.MANUAL_DECLINED,
                decisionReason,
                reviewer
        ));
        return toResponse(underwritingCase);
    }

    @Transactional(readOnly = true)
    public UnderwritingCaseResponse getCase(Long caseId) {
        return toResponse(findCase(caseId));
    }

    @Transactional(readOnly = true)
    public UnderwritingCasePageResponse listCases(UnderwritingCaseStatus status, int page, int size) {
        Page<UnderwritingCase> cases = caseRepository.findAllByStatus(
                status,
                PageRequest.of(page, size, Sort.by("createdAt").ascending())
        );
        List<UnderwritingCaseResponse> results = cases.getContent().stream()
                .map(this::toResponse)
                .toList();
        return new UnderwritingCasePageResponse(
                results,
                cases.getNumber(),
                cases.getSize(),
                cases.getTotalElements(),
                cases.getTotalPages()
        );
    }

    private UnderwritingCase findCase(Long caseId) {
        return caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Underwriting case", caseId));
    }

    private UnderwritingCase findCaseForUpdate(Long caseId) {
        return caseRepository.findByIdForUpdate(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Underwriting case", caseId));
    }

    private String normalizeReason(String reason) {
        String normalized = reason.strip();
        if (normalized.length() < 10) {
            throw new InvalidRequestException("Underwriting decision reason must contain at least 10 non-whitespace characters");
        }
        return normalized;
    }

    private UnderwritingCaseResponse toResponse(UnderwritingCase underwritingCase) {
        List<UnderwritingDecisionResponse> history = decisionRepository
                .findAllByUnderwritingCaseIdOrderByCreatedAtAscIdAsc(underwritingCase.getId())
                .stream()
                .map(UnderwritingDecisionResponse::from)
                .toList();
        Quote quote = underwritingCase.getQuote();
        return new UnderwritingCaseResponse(
                underwritingCase.getId(),
                quote.getId(),
                quote.getQuoteNumber(),
                underwritingCase.getStatus(),
                underwritingCase.getRiskScore(),
                underwritingCase.getAssessmentResult(),
                underwritingCase.getAssessedAt(),
                history,
                underwritingCase.getCreatedAt(),
                underwritingCase.getUpdatedAt()
        );
    }

    private String decisionSummary(UnderwritingEvaluation evaluation) {
        if (evaluation.reasons().isEmpty()) {
            return switch (evaluation.outcome()) {
                case APPROVE -> "Automatically approved by configured eligibility rules";
                case DECLINE -> "Automatically declined by configured eligibility rules";
                case REFER -> "Referred for manual underwriting review";
            };
        }
        String summary = evaluation.reasons().stream()
                .map(reason -> reason.code() + ": " + reason.description())
                .collect(Collectors.joining("; "));
        if (summary.length() > 2000) {
            throw new InvalidRequestException("Underwriting decision summary exceeds the supported length");
        }
        return summary;
    }
}
