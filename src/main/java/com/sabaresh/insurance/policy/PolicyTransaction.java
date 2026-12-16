package com.sabaresh.insurance.policy;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
        name = "policy_transaction",
        indexes = @Index(name = "idx_policy_transaction_history", columnList = "policy_id,recorded_at,id")
)
public class PolicyTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false)
    private Policy policy;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 24)
    private PolicyTransactionType transactionType;

    @Column(name = "effective_on", nullable = false)
    private LocalDate effectiveOn;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(name = "performed_by", nullable = false, length = 254)
    private String performedBy;

    @CreationTimestamp
    @Column(name = "recorded_at", nullable = false, updatable = false)
    private Instant recordedAt;

    protected PolicyTransaction() {
    }

    public PolicyTransaction(
            Policy policy,
            PolicyTransactionType transactionType,
            LocalDate effectiveOn,
            String description,
            String performedBy
    ) {
        this.policy = policy;
        this.transactionType = transactionType;
        this.effectiveOn = effectiveOn;
        this.description = description;
        this.performedBy = performedBy;
    }

    public Long getId() {
        return id;
    }

    public Policy getPolicy() {
        return policy;
    }

    public PolicyTransactionType getTransactionType() {
        return transactionType;
    }

    public LocalDate getEffectiveOn() {
        return effectiveOn;
    }

    public String getDescription() {
        return description;
    }

    public String getPerformedBy() {
        return performedBy;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }
}
