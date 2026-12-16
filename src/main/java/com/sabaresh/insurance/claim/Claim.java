package com.sabaresh.insurance.claim;

import com.sabaresh.insurance.policy.Policy;
import com.sabaresh.insurance.shared.InvalidStateTransitionException;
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
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(
        name = "insurance_claim",
        indexes = {
                @Index(name = "idx_claim_policy_created", columnList = "policy_id,created_at"),
                @Index(name = "idx_claim_status_created", columnList = "status,created_at")
        }
)
public class Claim {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "claim_number", nullable = false, unique = true, length = 40)
    private String claimNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false)
    private Policy policy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ClaimStatus status;

    @Column(name = "incident_date", nullable = false)
    private LocalDate incidentDate;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(name = "requested_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal requestedAmount;

    @Column(name = "approved_amount", precision = 19, scale = 2)
    private BigDecimal approvedAmount;

    @Column(name = "settlement_reference", length = 100)
    private String settlementReference;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Claim() {
    }

    public Claim(Policy policy, LocalDate incidentDate, String description, BigDecimal requestedAmount) {
        this.claimNumber = "CLM-" + UUID.randomUUID().toString().toUpperCase(Locale.ROOT);
        this.policy = policy;
        this.status = ClaimStatus.SUBMITTED;
        this.incidentDate = incidentDate;
        this.description = description;
        this.requestedAmount = requestedAmount;
    }

    public Long getId() {
        return id;
    }

    public String getClaimNumber() {
        return claimNumber;
    }

    public Policy getPolicy() {
        return policy;
    }

    public ClaimStatus getStatus() {
        return status;
    }

    public LocalDate getIncidentDate() {
        return incidentDate;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getRequestedAmount() {
        return requestedAmount;
    }

    public BigDecimal getApprovedAmount() {
        return approvedAmount;
    }

    public String getSettlementReference() {
        return settlementReference;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void beginReview() {
        requireStatus(ClaimStatus.SUBMITTED, "Only submitted claims can enter review");
        status = ClaimStatus.UNDER_REVIEW;
    }

    public void approve(BigDecimal amount) {
        requireStatus(ClaimStatus.UNDER_REVIEW, "Only claims under review can be approved");
        if (amount == null
                || amount.signum() <= 0
                || amount.stripTrailingZeros().scale() > 2
                || amount.compareTo(requestedAmount) > 0) {
            throw new InvalidStateTransitionException(
                    "Approved amount must be positive, use cents precision, and not exceed the requested amount"
            );
        }
        approvedAmount = amount.setScale(2);
        status = ClaimStatus.APPROVED;
    }

    public void reject() {
        requireStatus(ClaimStatus.UNDER_REVIEW, "Only claims under review can be rejected");
        status = ClaimStatus.REJECTED;
    }

    public void settle(String settlementReference) {
        requireStatus(ClaimStatus.APPROVED, "Only approved claims can be settled");
        this.settlementReference = settlementReference;
        status = ClaimStatus.SETTLED;
    }

    public void close() {
        requireStatus(ClaimStatus.SETTLED, "Only settled claims can be closed");
        status = ClaimStatus.CLOSED;
    }

    private void requireStatus(ClaimStatus requiredStatus, String message) {
        if (status != requiredStatus) {
            throw new InvalidStateTransitionException(message);
        }
    }
}
