package com.sabaresh.insurance.quote;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.sabaresh.insurance.customer.Customer;
import com.sabaresh.insurance.product.InsuranceProduct;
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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "insurance_quote")
public class Quote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "quote_number", nullable = false, unique = true, length = 40)
    private String quoteNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private InsuranceProduct product;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private QuoteStatus status;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to", nullable = false)
    private LocalDate effectiveTo;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "duration_days", nullable = false)
    private int durationDays;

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

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "risk_information", nullable = false, columnDefinition = "json")
    private JsonNode riskInformation;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "product_snapshot", nullable = false, columnDefinition = "json")
    private JsonNode productSnapshot;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "selected_coverages", nullable = false, columnDefinition = "json")
    private JsonNode selectedCoverages;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Quote() {
    }

    public Quote(
            Customer customer,
            InsuranceProduct product,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            Instant expiresAt,
            PremiumBreakdown premium,
            JsonNode riskInformation,
            JsonNode productSnapshot,
            ArrayNode selectedCoverages
    ) {
        this.quoteNumber = "Q-" + UUID.randomUUID().toString().toUpperCase(java.util.Locale.ROOT);
        this.customer = customer;
        this.product = product;
        this.status = QuoteStatus.PENDING_UNDERWRITING;
        this.effectiveFrom = effectiveFrom;
        this.effectiveTo = effectiveTo;
        this.expiresAt = expiresAt;
        this.durationDays = Math.toIntExact(premium.durationDays());
        this.currency = premium.currency();
        this.basePremium = premium.basePremium();
        this.coveragePremium = premium.coveragePremium();
        this.riskLoading = premium.riskLoading();
        this.additionalCharges = premium.additionalCharges();
        this.discountAmount = premium.discountAmount();
        this.totalPremium = premium.totalPremium();
        this.riskInformation = riskInformation.deepCopy();
        this.productSnapshot = productSnapshot.deepCopy();
        this.selectedCoverages = selectedCoverages.deepCopy();
    }

    public Long getId() {
        return id;
    }

    public String getQuoteNumber() {
        return quoteNumber;
    }

    public Customer getCustomer() {
        return customer;
    }

    public InsuranceProduct getProduct() {
        return product;
    }

    public QuoteStatus getStatus() {
        return status;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public LocalDate getEffectiveTo() {
        return effectiveTo;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public int getDurationDays() {
        return durationDays;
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

    public JsonNode getRiskInformation() {
        return riskInformation;
    }

    public JsonNode getProductSnapshot() {
        return productSnapshot;
    }

    public JsonNode getSelectedCoverages() {
        return selectedCoverages;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean expireIfPast(Instant now) {
        if (now.isBefore(expiresAt)
                || (status != QuoteStatus.PENDING_UNDERWRITING
                && status != QuoteStatus.APPROVED
                && status != QuoteStatus.MANUAL_REVIEW)) {
            return false;
        }
        status = QuoteStatus.EXPIRED;
        return true;
    }

    public void approveUnderwriting(Instant now) {
        requireUnderwritingDecisionAllowed(now);
        status = QuoteStatus.APPROVED;
    }

    public void declineUnderwriting(Instant now) {
        requireUnderwritingDecisionAllowed(now);
        status = QuoteStatus.DECLINED;
    }

    public void convertToPolicy(Instant now) {
        if (status != QuoteStatus.APPROVED || !now.isBefore(expiresAt)) {
            throw new InvalidStateTransitionException("Only a current approved quote can be converted into a policy");
        }
        status = QuoteStatus.CONVERTED;
    }

    public void referToUnderwriting(Instant now) {
        if (status != QuoteStatus.PENDING_UNDERWRITING || !now.isBefore(expiresAt)) {
            throw new InvalidStateTransitionException("Quote cannot be referred for underwriting");
        }
        status = QuoteStatus.MANUAL_REVIEW;
    }

    private void requireUnderwritingDecisionAllowed(Instant now) {
        if ((status != QuoteStatus.PENDING_UNDERWRITING && status != QuoteStatus.MANUAL_REVIEW)
                || !now.isBefore(expiresAt)) {
            throw new InvalidStateTransitionException("Quote cannot receive an underwriting decision");
        }
    }
}
