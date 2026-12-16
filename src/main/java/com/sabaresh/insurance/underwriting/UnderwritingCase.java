package com.sabaresh.insurance.underwriting;

import com.fasterxml.jackson.databind.JsonNode;
import com.sabaresh.insurance.quote.Quote;
import com.sabaresh.insurance.shared.InvalidStateTransitionException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "underwriting_case")
public class UnderwritingCase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quote_id", nullable = false, unique = true)
    private Quote quote;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private UnderwritingCaseStatus status;

    @Column(name = "risk_score", nullable = false, precision = 10, scale = 2)
    private BigDecimal riskScore;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "assessment_result", nullable = false, columnDefinition = "json")
    private JsonNode assessmentResult;

    @Column(name = "assessed_at", nullable = false)
    private Instant assessedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UnderwritingCase() {
    }

    public UnderwritingCase(Quote quote, UnderwritingEvaluation evaluation, JsonNode assessmentResult, Instant assessedAt) {
        this.quote = quote;
        this.status = switch (evaluation.outcome()) {
            case APPROVE -> UnderwritingCaseStatus.APPROVED;
            case DECLINE -> UnderwritingCaseStatus.DECLINED;
            case REFER -> UnderwritingCaseStatus.PENDING_REVIEW;
        };
        this.riskScore = evaluation.riskScore();
        this.assessmentResult = assessmentResult.deepCopy();
        this.assessedAt = assessedAt;
    }

    public Long getId() {
        return id;
    }

    public Quote getQuote() {
        return quote;
    }

    public UnderwritingCaseStatus getStatus() {
        return status;
    }

    public BigDecimal getRiskScore() {
        return riskScore;
    }

    public JsonNode getAssessmentResult() {
        return assessmentResult;
    }

    public Instant getAssessedAt() {
        return assessedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void approveManually() {
        requirePendingReview();
        status = UnderwritingCaseStatus.APPROVED;
    }

    public void declineManually() {
        requirePendingReview();
        status = UnderwritingCaseStatus.DECLINED;
    }

    private void requirePendingReview() {
        if (status != UnderwritingCaseStatus.PENDING_REVIEW) {
            throw new InvalidStateTransitionException("Only a pending underwriting case can be decided manually");
        }
    }
}
