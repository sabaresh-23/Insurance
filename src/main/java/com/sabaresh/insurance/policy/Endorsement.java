package com.sabaresh.insurance.policy;

import com.fasterxml.jackson.databind.JsonNode;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(
        name = "policy_endorsement",
        indexes = @Index(name = "idx_endorsement_effective", columnList = "status,effective_date")
)
public class Endorsement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "endorsement_number", nullable = false, unique = true, length = 40)
    private String endorsementNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false)
    private Policy policy;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_version_id", nullable = false, unique = true)
    private PolicyVersion policyVersion;

    @Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private EndorsementStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "changes", nullable = false, columnDefinition = "json")
    private JsonNode changes;

    @Column(name = "created_by", nullable = false, length = 254)
    private String createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Endorsement() {
    }

    public Endorsement(
            Policy policy,
            PolicyVersion policyVersion,
            LocalDate effectiveDate,
            EndorsementStatus status,
            JsonNode changes,
            String createdBy
    ) {
        this.endorsementNumber = "END-" + UUID.randomUUID().toString().toUpperCase(Locale.ROOT);
        this.policy = policy;
        this.policyVersion = policyVersion;
        this.effectiveDate = effectiveDate;
        this.status = status;
        this.changes = changes.deepCopy();
        this.createdBy = createdBy;
    }

    public Long getId() {
        return id;
    }

    public String getEndorsementNumber() {
        return endorsementNumber;
    }

    public Policy getPolicy() {
        return policy;
    }

    public PolicyVersion getPolicyVersion() {
        return policyVersion;
    }

    public LocalDate getEffectiveDate() {
        return effectiveDate;
    }

    public EndorsementStatus getStatus() {
        return status;
    }

    public JsonNode getChanges() {
        return changes;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void markApplied() {
        if (status != EndorsementStatus.SCHEDULED) {
            throw new InvalidStateTransitionException("Only a scheduled endorsement can be applied");
        }
        status = EndorsementStatus.APPLIED;
    }

    public void cancel() {
        if (status != EndorsementStatus.SCHEDULED) {
            throw new InvalidStateTransitionException("Only a scheduled endorsement can be cancelled");
        }
        status = EndorsementStatus.CANCELLED;
    }
}
