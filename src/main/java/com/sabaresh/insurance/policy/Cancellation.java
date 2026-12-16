package com.sabaresh.insurance.policy;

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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(
        name = "policy_cancellation",
        indexes = @Index(name = "idx_policy_cancellation_effective", columnList = "status,effective_date")
)
public class Cancellation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cancellation_number", nullable = false, unique = true, length = 40)
    private String cancellationNumber;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false, unique = true)
    private Policy policy;

    @Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CancellationStatus status;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(name = "refund_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal refundAmount;

    @Column(name = "requested_by", nullable = false, length = 254)
    private String requestedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Cancellation() {
    }

    public Cancellation(
            Policy policy,
            LocalDate effectiveDate,
            CancellationStatus status,
            String reason,
            BigDecimal refundAmount,
            String requestedBy
    ) {
        this.cancellationNumber = "CAN-" + UUID.randomUUID().toString().toUpperCase(Locale.ROOT);
        this.policy = policy;
        this.effectiveDate = effectiveDate;
        this.status = status;
        this.reason = reason;
        this.refundAmount = refundAmount;
        this.requestedBy = requestedBy;
    }

    public Long getId() {
        return id;
    }

    public String getCancellationNumber() {
        return cancellationNumber;
    }

    public Policy getPolicy() {
        return policy;
    }

    public LocalDate getEffectiveDate() {
        return effectiveDate;
    }

    public CancellationStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public BigDecimal getRefundAmount() {
        return refundAmount;
    }

    public String getRequestedBy() {
        return requestedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void complete() {
        if (status != CancellationStatus.SCHEDULED) {
            throw new InvalidStateTransitionException("Only a scheduled cancellation can be completed");
        }
        status = CancellationStatus.COMPLETED;
    }
}
