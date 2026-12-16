package com.sabaresh.insurance.underwriting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "underwriting_decision")
public class UnderwritingDecision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "underwriting_case_id", nullable = false)
    private UnderwritingCase underwritingCase;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision_type", nullable = false, length = 32)
    private UnderwritingDecisionType decisionType;

    @Column(nullable = false, length = 2000)
    private String reason;

    @Column(name = "decided_by", nullable = false, length = 254)
    private String decidedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected UnderwritingDecision() {
    }

    public UnderwritingDecision(
            UnderwritingCase underwritingCase,
            UnderwritingDecisionType decisionType,
            String reason,
            String decidedBy
    ) {
        this.underwritingCase = underwritingCase;
        this.decisionType = decisionType;
        this.reason = reason;
        this.decidedBy = decidedBy;
    }

    public Long getId() {
        return id;
    }

    public UnderwritingDecisionType getDecisionType() {
        return decisionType;
    }

    public String getReason() {
        return reason;
    }

    public String getDecidedBy() {
        return decidedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
