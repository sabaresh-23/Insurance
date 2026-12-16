package com.sabaresh.insurance.quote;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sabaresh.insurance.customer.Customer;
import com.sabaresh.insurance.customer.CustomerRepository;
import com.sabaresh.insurance.product.InsuranceProduct;
import com.sabaresh.insurance.product.InsuranceProductRepository;
import com.sabaresh.insurance.product.ProductCoverage;
import com.sabaresh.insurance.product.ProductCoverageRepository;
import com.sabaresh.insurance.product.ProductStatus;
import com.sabaresh.insurance.shared.InvalidRequestException;
import com.sabaresh.insurance.shared.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class QuoteService {

    private static final long MAX_TERM_DAYS = 366;
    private static final Duration QUOTE_TTL = Duration.ofDays(30);

    private final QuoteRepository quoteRepository;
    private final CustomerRepository customerRepository;
    private final InsuranceProductRepository productRepository;
    private final ProductCoverageRepository productCoverageRepository;
    private final PremiumCalculationService premiumCalculationService;
    private final ObjectMapper objectMapper;

    public QuoteService(
            QuoteRepository quoteRepository,
            CustomerRepository customerRepository,
            InsuranceProductRepository productRepository,
            ProductCoverageRepository productCoverageRepository,
            PremiumCalculationService premiumCalculationService,
            ObjectMapper objectMapper
    ) {
        this.quoteRepository = quoteRepository;
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.productCoverageRepository = productCoverageRepository;
        this.premiumCalculationService = premiumCalculationService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public QuoteResponse createQuote(QuoteRequest request) {
        validateTerm(request);
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer", request.customerId()));
        InsuranceProduct product = productRepository.findByProductCodeIgnoreCase(request.productCode())
                .orElseThrow(() -> new ResourceNotFoundException("Product", request.productCode()));
        validateProduct(product, request);

        List<ProductCoverage> productCoverages = productCoverageRepository.findAllForProduct(product.getId());
        List<QuoteCoverageSelection> selections = resolveSelections(productCoverages, request.coverages());
        PremiumCalculationResult calculation = premiumCalculationService.calculate(
                product,
                request.riskInformation(),
                selections,
                ChronoUnit.DAYS.between(request.effectiveFrom(), request.effectiveTo()) + 1
        );

        Instant now = Instant.now();
        Quote quote = new Quote(
                customer,
                product,
                request.effectiveFrom(),
                request.effectiveTo(),
                now.plus(QUOTE_TTL),
                calculation.breakdown(),
                request.riskInformation(),
                productSnapshot(product),
                objectMapper.valueToTree(calculation.coverages())
        );
        return toResponse(quoteRepository.save(quote));
    }

    @Transactional
    public QuoteResponse getQuote(Long quoteId) {
        Quote quote = quoteRepository.findById(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Quote", quoteId));
        quote.expireIfPast(Instant.now());
        return toResponse(quote);
    }

    private void validateTerm(QuoteRequest request) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        if (request.effectiveTo().isBefore(request.effectiveFrom())) {
            throw new InvalidRequestException("Quote effectiveTo must be on or after effectiveFrom");
        }
        if (request.effectiveFrom().isBefore(today)) {
            throw new InvalidRequestException("Quote effectiveFrom cannot be in the past");
        }
        long days = ChronoUnit.DAYS.between(request.effectiveFrom(), request.effectiveTo()) + 1;
        if (days < 1 || days > MAX_TERM_DAYS) {
            throw new InvalidRequestException("Quote term must be between 1 and 366 days");
        }
        if (request.riskInformation() == null || !request.riskInformation().isObject()) {
            throw new InvalidRequestException("riskInformation must be a JSON object");
        }
    }

    private void validateProduct(InsuranceProduct product, QuoteRequest request) {
        if (product.getStatus() != ProductStatus.ACTIVE) {
            throw new InvalidRequestException("Quotes can only be created for active products");
        }
        if (!product.isEffectiveOn(request.effectiveFrom()) || !product.isEffectiveOn(request.effectiveTo())) {
            throw new InvalidRequestException("Product is not effective for the full quote term");
        }
    }

    private List<QuoteCoverageSelection> resolveSelections(
            List<ProductCoverage> productCoverages,
            List<QuoteCoverageRequest> requestedCoverages
    ) {
        Map<Long, ProductCoverage> available = new HashMap<>();
        for (ProductCoverage productCoverage : productCoverages) {
            available.put(productCoverage.getCoverage().getId(), productCoverage);
        }

        Set<Long> selectedIds = new HashSet<>();
        List<QuoteCoverageSelection> selections = requestedCoverages.stream()
                .map(request -> {
                    if (!selectedIds.add(request.coverageId())) {
                        throw new InvalidRequestException("A coverage can only be selected once");
                    }
                    ProductCoverage productCoverage = available.get(request.coverageId());
                    if (productCoverage == null) {
                        throw new InvalidRequestException("Selected coverage is not offered by this product");
                    }
                    return new QuoteCoverageSelection(
                            productCoverage.getCoverage().getId(),
                            productCoverage.getCoverage().getCoverageCode(),
                            productCoverage.getCoverage().getCoverageName(),
                            productCoverage.isRequired(),
                            productCoverage.getBaseRate(),
                            request.limit()
                    );
                })
                .toList();

        for (ProductCoverage productCoverage : productCoverages) {
            if (productCoverage.isRequired() && !selectedIds.contains(productCoverage.getCoverage().getId())) {
                throw new InvalidRequestException(
                        "Required coverage was not selected: " + productCoverage.getCoverage().getCoverageCode()
                );
            }
        }
        return selections;
    }

    private ObjectNode productSnapshot(InsuranceProduct product) {
        ObjectNode snapshot = objectMapper.createObjectNode();
        snapshot.put("productCode", product.getProductCode());
        snapshot.put("productName", product.getProductName());
        snapshot.put("productType", product.getProductType().name());
        snapshot.set("coverageDetails", product.getCoverageDetails().deepCopy());
        snapshot.set("eligibilityRules", product.getEligibilityRules().deepCopy());
        snapshot.set("premiumConfiguration", product.getPremiumConfiguration().deepCopy());
        snapshot.put("effectiveFrom", product.getEffectiveFrom().toString());
        if (product.getEffectiveTo() != null) {
            snapshot.put("effectiveTo", product.getEffectiveTo().toString());
        } else {
            snapshot.putNull("effectiveTo");
        }
        return snapshot;
    }

    private QuoteResponse toResponse(Quote quote) {
        List<SelectedCoverage> selectedCoverages = objectMapper.convertValue(
                quote.getSelectedCoverages(),
                new TypeReference<>() {
                }
        );
        return new QuoteResponse(
                quote.getId(),
                quote.getQuoteNumber(),
                quote.getCustomer().getId(),
                quote.getProduct().getProductCode(),
                quote.getStatus(),
                quote.getEffectiveFrom(),
                quote.getEffectiveTo(),
                quote.getExpiresAt(),
                quote.getCurrency(),
                quote.getDurationDays(),
                quote.getBasePremium(),
                quote.getCoveragePremium(),
                quote.getRiskLoading(),
                quote.getAdditionalCharges(),
                quote.getDiscountAmount(),
                quote.getTotalPremium(),
                quote.getRiskInformation(),
                quote.getProductSnapshot(),
                selectedCoverages,
                quote.getCreatedAt()
        );
    }
}
