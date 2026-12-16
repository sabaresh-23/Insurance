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

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(
        name = "policy_renewal",
        indexes = {
                @Index(name = "idx_policy_renewal_policy_status", columnList = "policy_id,status"),
                @Index(name = "idx_policy_renewal_expiry", columnList = "status,expires_on")
        }
)
public class Renewal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "renewal_number", nullable = false, unique = true, length = 40)
    private String renewalNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false)
    private Policy policy;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "renewed_policy_id", unique = true)
    private Policy renewedPolicy;

    @Column(name = "source_version_number", nullable = false)
    private int sourceVersionNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RenewalStatus status;

    @Column(name = "expires_on", nullable = false)
    private LocalDate expiresOn;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to", nullable = false)
    private LocalDate effectiveTo;

    @Column(name = "duration_days", nullable = false)
    private int durationDays;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "product_snapshot", nullable = false, columnDefinition = "json")
    private JsonNode productSnapshot;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "selected_coverages", nullable = false, columnDefinition = "json")
    private JsonNode selectedCoverages;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "risk_information", nullable = false, columnDefinition = "json")
    private JsonNode riskInformation;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "insured_details", nullable = false, columnDefinition = "json")
    private JsonNode insuredDetails;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "insured_items", nullable = false, columnDefinition = "json")
    private JsonNode insuredItems;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "base_premium", nullable = false, precision = 19, scale = 2)
    private BigDecimal basePremium;

    @Column(name = "coverage_premium", nullable = false, precision = 19, scale = 2)
    private BigDecimal coveragePremium;

    @Column(name = "risk_loading", nullable = false, precision = 19, scale = 2)
    private BigDecimal riskLoading;

    @Column(name = "additional_charges", nullable = false, precision = 19, scale = 2)
    private BigDecimal additionalCharges;

    @Column(name = "discount_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal discountAmount;

    @Column(name = "total_premium", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalPremium;

    @Column(name = "created_by", nullable = false, length = 254)
    private String createdBy;

    @Column(name = "decision_reason", length = 500)
    private String decisionReason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Renewal() {
    }

    public Renewal(
            Policy policy,
            int sourceVersionNumber,
            LocalDate expiresOn,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            JsonNode productSnapshot,
            JsonNode selectedCoverages,
            JsonNode riskInformation,
            JsonNode insuredDetails,
            JsonNode insuredItems,
            String currency,
            BigDecimal basePremium,
            BigDecimal coveragePremium,
            BigDecimal riskLoading,
            BigDecimal additionalCharges,
            BigDecimal discountAmount,
            BigDecimal totalPremium,
            String createdBy
    ) {
        this.renewalNumber = "REN-" + UUID.randomUUID().toString().toUpperCase(Locale.ROOT);
        this.policy = policy;
        this.sourceVersionNumber = sourceVersionNumber;
        this.status = RenewalStatus.OFFERED;
        this.expiresOn = expiresOn;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.durationDays = Math.toIntExact(java.time.temporal.ChronoUnit.DAYS.between(effectiveFrom, effectiveTo) + 1);
        this.productSnapshot = productSnapshot.deepCopy();
        this.selectedCoverages = selectedCoverages.deepCopy();
        this.riskInformation = riskInformation.deepCopy();
        this.insuredDetails = insuredDetails.deepCopy();
        this.insuredItems = insuredItems.deepCopy();
        this.currency = currency;
        this.basePremium = basePremium;
        this.coveragePremium = coveragePremium;
        this.riskLoading = riskLoading;
        this.additionalCharges = additionalCharges;
        this.discountAmount = discountAmount;
        this.totalPremium = totalPremium;
        this.createdBy = createdBy;
    }

    public Long getId() {
        return id;
    }

    public String getRenewalNumber() {
        return renewalNumber;
    }

    public Policy getPolicy() {
        return policy;
    }

    public Policy getRenewedPolicy() {
        return renewedPolicy;
    }

    public int getSourceVersionNumber() {
        return sourceVersionNumber;
    }

    public RenewalStatus getStatus() {
        return status;
    }

    public LocalDate getExpiresOn() {
        return expiresOn;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public LocalDate getEffectiveTo() {
        return effectiveTo;
    }

    public int getDurationDays() {
        return durationDays;
    }

    public JsonNode getProductSnapshot() {
        return productSnapshot;
    }

    public JsonNode getSelectedCoverages() {
        return selectedCoverages;
    }

    public JsonNode getRiskInformation() {
        return riskInformation;
    }

    public JsonNode getInsuredDetails() {
        return insuredDetails;
    }

    public JsonNode getInsuredItems() {
        return insuredItems;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getBasePremium() {
        return basePremium;
    }

    public BigDecimal getCoveragePremium() {
        return coveragePremium;
    }

    public BigDecimal getRiskLoading() {
        return riskLoading;
    }

    public BigDecimal getAdditionalCharges() {
        return additionalCharges;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public BigDecimal getTotalPremium() {
        return totalPremium;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public String getDecisionReason() {
        return decisionReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void accept(Policy renewedPolicy) {
        ensureOffered();
        status = RenewalStatus.ACCEPTED;
        this.renewedPolicy = renewedPolicy;
    }

    public void decline(String reason) {
        ensureOffered();
        status = RenewalStatus.DECLINED;
        decisionReason = reason;
    }

    public void expire() {
        ensureOffered();
        status = RenewalStatus.EXPIRED;
    }

    public void withdraw() {
        ensureOffered();
        status = RenewalStatus.WITHDRAWN;
    }

    private void ensureOffered() {
        if (status != RenewalStatus.OFFERED) {
            throw new InvalidStateTransitionException("Only an offered renewal can be changed");
        }
    }
}
