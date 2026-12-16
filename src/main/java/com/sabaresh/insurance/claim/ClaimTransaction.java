package com.sabaresh.insurance.claim;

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

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
        name = "claim_transaction",
        indexes = @Index(name = "idx_claim_transaction_history", columnList = "claim_id,recorded_at,id")
)
public class ClaimTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claim_id", nullable = false, updatable = false)
    private Claim claim;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 24, updatable = false)
    private ClaimTransactionType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "claim_status", nullable = false, length = 24, updatable = false)
    private ClaimStatus claimStatus;

    @Column(precision = 19, scale = 2, updatable = false)
    private BigDecimal amount;

    @Column(nullable = false, length = 1000, updatable = false)
    private String description;

    @Column(name = "performed_by", nullable = false, length = 254, updatable = false)
    private String performedBy;

    @CreationTimestamp
    @Column(name = "recorded_at", nullable = false, updatable = false)
    private Instant recordedAt;

    protected ClaimTransaction() {
    }

    public ClaimTransaction(
            Claim claim,
            ClaimTransactionType type,
            ClaimStatus claimStatus,
            BigDecimal amount,
            String description,
            String performedBy
    ) {
        this.claim = claim;
        this.type = type;
        this.claimStatus = claimStatus;
        this.amount = amount;
        this.description = description;
        this.performedBy = performedBy;
    }

    public ClaimTransactionType getType() {
        return type;
    }

    public ClaimStatus getClaimStatus() {
        return claimStatus;
    }

    public BigDecimal getAmount() {
        return amount;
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
