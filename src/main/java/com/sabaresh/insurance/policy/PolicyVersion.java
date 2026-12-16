package com.sabaresh.insurance.policy;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
        name = "policy_version",
        indexes = @Index(name = "idx_policy_version_effective", columnList = "policy_id,effective_from,version_number")
)
public class PolicyVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false)
    private Policy policy;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "insured_details", nullable = false, columnDefinition = "json")
    private JsonNode insuredDetails;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "selected_coverages", nullable = false, columnDefinition = "json")
    private JsonNode selectedCoverages;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "insured_items", nullable = false, columnDefinition = "json")
    private JsonNode insuredItems;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "risk_information", nullable = false, columnDefinition = "json")
    private JsonNode riskInformation;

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

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PolicyVersion() {
    }

    public PolicyVersion(
            Policy policy,
            int versionNumber,
            LocalDate effectiveFrom,
            JsonNode insuredDetails,
            JsonNode selectedCoverages,
            JsonNode insuredItems,
            JsonNode riskInformation,
            String currency,
            BigDecimal basePremium,
            BigDecimal coveragePremium,
            BigDecimal riskLoading,
            BigDecimal additionalCharges,
            BigDecimal discountAmount,
            BigDecimal totalPremium
    ) {
        this.policy = policy;
        this.versionNumber = versionNumber;
        this.effectiveFrom = effectiveFrom;
        this.insuredDetails = insuredDetails.deepCopy();
        this.selectedCoverages = selectedCoverages.deepCopy();
        this.insuredItems = insuredItems.deepCopy();
        this.riskInformation = riskInformation.deepCopy();
        this.currency = currency;
        this.basePremium = basePremium;
        this.coveragePremium = coveragePremium;
        this.riskLoading = riskLoading;
        this.additionalCharges = additionalCharges;
        this.discountAmount = discountAmount;
        this.totalPremium = totalPremium;
    }

    public Long getId() {
        return id;
    }

    public Policy getPolicy() {
        return policy;
    }

    public int getVersionNumber() {
        return versionNumber;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public JsonNode getInsuredDetails() {
        return insuredDetails;
    }

    public JsonNode getSelectedCoverages() {
        return selectedCoverages;
    }

    public JsonNode getInsuredItems() {
        return insuredItems;
    }

    public JsonNode getRiskInformation() {
        return riskInformation;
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

    public Instant getCreatedAt() {
        return createdAt;
    }
}
