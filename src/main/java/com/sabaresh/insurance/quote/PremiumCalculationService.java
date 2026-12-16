package com.sabaresh.insurance.quote;

import com.fasterxml.jackson.databind.JsonNode;
import com.sabaresh.insurance.product.InsuranceProduct;
import com.sabaresh.insurance.shared.InvalidRequestException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Map;

@Service
public class PremiumCalculationService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final BigDecimal DAYS_PER_YEAR = BigDecimal.valueOf(365);
    private static final BigDecimal MAX_DATABASE_AMOUNT = new BigDecimal("99999999999999999.99");
    private static final int CURRENCY_SCALE = 2;
    private static final int CALCULATION_SCALE = 12;

    public PremiumCalculationResult calculate(
            InsuranceProduct product,
            JsonNode riskInformation,
            List<QuoteCoverageSelection> selectedCoverages,
            long durationDays
    ) {
        JsonNode configuration = product.getPremiumConfiguration();
        BigDecimal annualBasePremium = requiredNonNegativeAmount(configuration, "basePremium");
        String currency = requiredCurrency(configuration);
        BigDecimal discountRate = optionalNonNegativeAmount(configuration, "discountRate", ZERO);
        if (discountRate.compareTo(ONE) > 0) {
            throw new InvalidRequestException("Product discountRate must be between 0 and 1");
        }

        BigDecimal riskLoadingRate = calculateRiskLoadingRate(
                configuration.path("riskFactorRates"),
                riskInformation
        );
        BigDecimal annualCoveragePremium = ZERO;
        List<SelectedCoverage> ratedCoverages = new ArrayList<>();
        for (QuoteCoverageSelection selection : selectedCoverages) {
            BigDecimal annualCoverageAmount = selection.limit().multiply(selection.baseRate());
            annualCoveragePremium = annualCoveragePremium.add(annualCoverageAmount);
            ratedCoverages.add(new SelectedCoverage(
                    selection.coverageId(),
                    selection.coverageCode(),
                    selection.coverageName(),
                    selection.required(),
                    selection.baseRate(),
                    selection.limit(),
                    prorate(annualCoverageAmount, durationDays)
            ));
        }

        BigDecimal annualRiskLoading = annualBasePremium.multiply(riskLoadingRate);
        BigDecimal annualAdditionalCharges = sumCharges(configuration.path("additionalCharges"));
        BigDecimal annualGross = annualBasePremium
                .add(annualCoveragePremium)
                .add(annualRiskLoading)
                .add(annualAdditionalCharges);
        BigDecimal annualDiscount = annualGross.multiply(discountRate);

        BigDecimal basePremium = prorate(annualBasePremium, durationDays);
        BigDecimal coveragePremium = ratedCoverages.stream()
                .map(SelectedCoverage::premium)
                .reduce(ZERO, BigDecimal::add);
        BigDecimal riskLoading = prorate(annualRiskLoading, durationDays);
        BigDecimal additionalCharges = prorate(annualAdditionalCharges, durationDays);
        BigDecimal discountAmount = prorate(annualDiscount, durationDays);
        BigDecimal totalPremium = basePremium
                .add(coveragePremium)
                .add(riskLoading)
                .add(additionalCharges)
                .subtract(discountAmount)
                .setScale(CURRENCY_SCALE, RoundingMode.HALF_UP);
        ensureDatabaseRange("basePremium", basePremium);
        ensureDatabaseRange("coveragePremium", coveragePremium);
        ensureDatabaseRange("riskLoading", riskLoading);
        ensureDatabaseRange("additionalCharges", additionalCharges);
        ensureDatabaseRange("discountAmount", discountAmount);
        ensureDatabaseRange("totalPremium", totalPremium);
        for (SelectedCoverage coverage : ratedCoverages) {
            ensureDatabaseRange("coverage premium", coverage.premium());
        }

        return new PremiumCalculationResult(
                new PremiumBreakdown(
                        currency,
                        durationDays,
                        basePremium,
                        coveragePremium,
                        riskLoading,
                        additionalCharges,
                        discountAmount,
                        totalPremium
                ),
                List.copyOf(ratedCoverages)
        );
    }

    private BigDecimal calculateRiskLoadingRate(JsonNode rates, JsonNode riskInformation) {
        if (rates.isMissingNode() || rates.isNull()) {
            return ZERO;
        }
        if (!rates.isObject()) {
            throw new InvalidRequestException("Product riskFactorRates must be a JSON object");
        }

        BigDecimal totalRate = ZERO;
        var fields = rates.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            BigDecimal coefficient = decimal(entry.getValue(), "riskFactorRates." + entry.getKey());
            if (coefficient.signum() < 0) {
                throw new InvalidRequestException("Risk factor rates cannot be negative");
            }
            JsonNode riskValueNode = riskInformation.get(entry.getKey());
            if (riskValueNode == null || !riskValueNode.isNumber()) {
                throw new InvalidRequestException("Risk information must include numeric " + entry.getKey());
            }
            BigDecimal riskValue = riskValueNode.decimalValue();
            if (riskValue.signum() < 0) {
                throw new InvalidRequestException("Risk factor values cannot be negative");
            }
            totalRate = totalRate.add(riskValue.multiply(coefficient));
        }
        return totalRate;
    }

    private BigDecimal sumCharges(JsonNode charges) {
        if (charges.isMissingNode() || charges.isNull()) {
            return ZERO;
        }
        if (!charges.isObject()) {
            throw new InvalidRequestException("Product additionalCharges must be a JSON object");
        }
        BigDecimal sum = ZERO;
        var fields = charges.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            BigDecimal amount = decimal(entry.getValue(), "additionalCharges." + entry.getKey());
            if (amount.signum() < 0) {
                throw new InvalidRequestException("Additional charges cannot be negative");
            }
            sum = sum.add(amount);
        }
        return sum;
    }

    private BigDecimal requiredNonNegativeAmount(JsonNode configuration, String field) {
        JsonNode value = configuration.get(field);
        if (value == null || !value.isNumber()) {
            throw new InvalidRequestException("Product premiumConfiguration." + field + " must be a number");
        }
        BigDecimal amount = value.decimalValue();
        if (amount.signum() < 0) {
            throw new InvalidRequestException("Product premiumConfiguration." + field + " cannot be negative");
        }
        return amount;
    }

    private BigDecimal optionalNonNegativeAmount(JsonNode configuration, String field, BigDecimal defaultValue) {
        JsonNode value = configuration.get(field);
        if (value == null) {
            return defaultValue;
        }
        BigDecimal amount = decimal(value, "premiumConfiguration." + field);
        if (amount.signum() < 0) {
            throw new InvalidRequestException("Product premiumConfiguration." + field + " cannot be negative");
        }
        return amount;
    }

    private BigDecimal decimal(JsonNode value, String field) {
        if (!value.isNumber()) {
            throw new InvalidRequestException("Product " + field + " must be a number");
        }
        return value.decimalValue();
    }

    private String requiredCurrency(JsonNode configuration) {
        JsonNode currencyNode = configuration.get("currency");
        if (currencyNode == null || !currencyNode.isTextual()) {
            throw new InvalidRequestException("Product premiumConfiguration.currency must be a supported ISO currency code");
        }
        try {
            return Currency.getInstance(currencyNode.textValue()).getCurrencyCode();
        } catch (IllegalArgumentException exception) {
            throw new InvalidRequestException("Product premiumConfiguration.currency must be a supported ISO currency code");
        }
    }

    private BigDecimal prorate(BigDecimal annualAmount, long durationDays) {
        return annualAmount
                .multiply(BigDecimal.valueOf(durationDays))
                .divide(DAYS_PER_YEAR, CALCULATION_SCALE, RoundingMode.HALF_UP)
                .setScale(CURRENCY_SCALE, RoundingMode.HALF_UP);
    }

    private void ensureDatabaseRange(String field, BigDecimal amount) {
        if (amount.compareTo(MAX_DATABASE_AMOUNT) > 0) {
            throw new InvalidRequestException("Calculated " + field + " exceeds the supported amount");
        }
    }
}
