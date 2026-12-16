package com.sabaresh.insurance.policy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sabaresh.insurance.customer.Customer;
import com.sabaresh.insurance.product.InsuranceProduct;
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
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(
        name = "insurance_policy",
        indexes = {
                @Index(name = "idx_policy_customer_created", columnList = "customer_id,created_at"),
                @Index(name = "idx_policy_status_dates", columnList = "status,effective_from,effective_to")
        }
)
public class Policy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_number", nullable = false, unique = true, length = 40)
    private String policyNumber;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_quote_id", unique = true)
    private Quote sourceQuote;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "renewed_from_policy_id", unique = true)
    private Policy renewedFromPolicy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private InsuranceProduct product;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private PolicyStatus status;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to", nullable = false)
    private LocalDate effectiveTo;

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

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Policy() {
    }

    public Policy(Quote quote, PolicyStatus status, Instant issuedAt) {
        this.policyNumber = "POL-" + UUID.randomUUID().toString().toUpperCase(Locale.ROOT);
        this.sourceQuote = quote;
        this.customer = quote.getCustomer();
        this.product = quote.getProduct();
        this.status = status;
        this.effectiveFrom = quote.getEffectiveFrom();
        this.effectiveTo = quote.getEffectiveTo();
        this.durationDays = quote.getDurationDays();
        this.currency = quote.getCurrency();
        this.basePremium = quote.getBasePremium();
        this.coveragePremium = quote.getCoveragePremium();
        this.riskLoading = quote.getRiskLoading();
        this.additionalCharges = quote.getAdditionalCharges();
        this.discountAmount = quote.getDiscountAmount();
        this.totalPremium = quote.getTotalPremium();
        this.productSnapshot = quote.getProductSnapshot().deepCopy();
        this.selectedCoverages = quote.getSelectedCoverages().deepCopy();
        this.riskInformation = quote.getRiskInformation().deepCopy();
        this.insuredDetails = insuredDetails(quote.getCustomer());
        JsonNode items = quote.getRiskInformation().get("insuredItems");
        this.insuredItems = items != null && items.isArray()
                ? items.deepCopy()
                : JsonNodeFactory.instance.arrayNode();
        this.issuedAt = issuedAt;
    }

    public Policy(Policy previousPolicy, Renewal renewal, Instant issuedAt) {
        this.policyNumber = "POL-" + UUID.randomUUID().toString().toUpperCase(Locale.ROOT);
        this.renewedFromPolicy = previousPolicy;
        this.customer = previousPolicy.getCustomer();
        this.product = previousPolicy.getProduct();
        this.status = PolicyStatus.BOUND;
        this.effectiveFrom = renewal.getEffectiveFrom();
        this.effectiveTo = renewal.getEffectiveTo();
        this.durationDays = renewal.getDurationDays();
        this.currency = renewal.getCurrency();
        this.basePremium = renewal.getBasePremium();
        this.coveragePremium = renewal.getCoveragePremium();
        this.riskLoading = renewal.getRiskLoading();
        this.additionalCharges = renewal.getAdditionalCharges();
        this.discountAmount = renewal.getDiscountAmount();
        this.totalPremium = renewal.getTotalPremium();
        this.productSnapshot = renewal.getProductSnapshot().deepCopy();
        this.selectedCoverages = renewal.getSelectedCoverages().deepCopy();
        this.riskInformation = renewal.getRiskInformation().deepCopy();
        this.insuredDetails = renewal.getInsuredDetails().deepCopy();
        this.insuredItems = renewal.getInsuredItems().deepCopy();
        this.issuedAt = issuedAt;
    }

    public Long getId() {
        return id;
    }

    public String getPolicyNumber() {
        return policyNumber;
    }

    public Quote getSourceQuote() {
        return sourceQuote;
    }

    public Policy getRenewedFromPolicy() {
        return renewedFromPolicy;
    }

    public Customer getCustomer() {
        return customer;
    }

    public InsuranceProduct getProduct() {
        return product;
    }

    public PolicyStatus getStatus() {
        return status;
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

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void activate(LocalDate effectiveOn) {
        if (status != PolicyStatus.BOUND
                || effectiveOn.isBefore(effectiveFrom)
                || effectiveOn.isAfter(effectiveTo)) {
            throw new InvalidStateTransitionException("Policy cannot be activated on this date");
        }
        status = PolicyStatus.ACTIVE;
    }

    public void expire(LocalDate effectiveOn) {
        if ((status != PolicyStatus.BOUND && status != PolicyStatus.ACTIVE)
                || !effectiveOn.isAfter(effectiveTo)) {
            throw new InvalidStateTransitionException("Policy cannot be expired on this date");
        }
        status = PolicyStatus.EXPIRED;
    }

    public void cancel(LocalDate effectiveOn) {
        if ((status != PolicyStatus.BOUND && status != PolicyStatus.ACTIVE)
                || effectiveOn.isBefore(effectiveFrom)
                || effectiveOn.isAfter(effectiveTo)) {
            throw new InvalidStateTransitionException("Policy cannot be cancelled on this date");
        }
        status = PolicyStatus.CANCELLED;
    }

    public void markRenewed() {
        if (status != PolicyStatus.ACTIVE) {
            throw new InvalidStateTransitionException("Only an active policy can be renewed");
        }
        status = PolicyStatus.RENEWED;
    }

    public void applyVersion(PolicyVersion version) {
        if (!version.getPolicy().equals(this)) {
            throw new InvalidStateTransitionException("Policy version belongs to a different policy");
        }
        insuredDetails = version.getInsuredDetails().deepCopy();
        selectedCoverages = version.getSelectedCoverages().deepCopy();
        insuredItems = version.getInsuredItems().deepCopy();
        riskInformation = version.getRiskInformation().deepCopy();
        currency = version.getCurrency();
        basePremium = version.getBasePremium();
        coveragePremium = version.getCoveragePremium();
        riskLoading = version.getRiskLoading();
        additionalCharges = version.getAdditionalCharges();
        discountAmount = version.getDiscountAmount();
        totalPremium = version.getTotalPremium();
    }

    private ObjectNode insuredDetails(Customer customer) {
        ObjectNode details = JsonNodeFactory.instance.objectNode();
        details.put("firstName", customer.getFirstName());
        details.put("lastName", customer.getLastName());
        details.put("email", customer.getEmail());
        if (customer.getPhoneNumber() == null) {
            details.putNull("phoneNumber");
        } else {
            details.put("phoneNumber", customer.getPhoneNumber());
        }
        return details;
    }
}
