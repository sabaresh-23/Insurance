package com.sabaresh.insurance.product;

import com.sabaresh.insurance.shared.DuplicateResourceException;
import com.sabaresh.insurance.shared.InvalidRequestException;
import com.sabaresh.insurance.shared.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ProductService {

    private final InsuranceProductRepository productRepository;
    private final CoverageRepository coverageRepository;
    private final ProductCoverageRepository productCoverageRepository;

    public ProductService(
            InsuranceProductRepository productRepository,
            CoverageRepository coverageRepository,
            ProductCoverageRepository productCoverageRepository
    ) {
        this.productRepository = productRepository;
        this.coverageRepository = coverageRepository;
        this.productCoverageRepository = productCoverageRepository;
    }

    @Transactional
    public ProductResponse createProduct(ProductRequest request) {
        validateProductRequest(request);
        String productCode = normalizeCode(request.productCode());
        if (productRepository.existsByProductCodeIgnoreCase(productCode)) {
            throw new DuplicateResourceException("Product code already exists: " + productCode);
        }

        InsuranceProduct product = productRepository.save(new InsuranceProduct(
                productCode,
                request.productName().strip(),
                request.productType(),
                request.coverageDetails(),
                request.eligibilityRules(),
                request.premiumConfiguration(),
                request.effectiveFrom(),
                request.effectiveTo()
        ));
        replaceCoverages(product, request.coverages());
        return toResponse(product);
    }

    @Transactional
    public ProductResponse updateDraft(String productCode, ProductRequest request) {
        validateProductRequest(request);
        InsuranceProduct product = findProduct(productCode);
        String normalizedCode = normalizeCode(productCode);
        if (!normalizeCode(request.productCode()).equals(normalizedCode)) {
            throw new InvalidRequestException("Product code cannot be changed");
        }
        product.updateDraft(
                request.productName().strip(),
                request.productType(),
                request.coverageDetails(),
                request.eligibilityRules(),
                request.premiumConfiguration(),
                request.effectiveFrom(),
                request.effectiveTo()
        );
        replaceCoverages(product, request.coverages());
        return toResponse(product);
    }

    @Transactional
    public ProductResponse activate(String productCode) {
        InsuranceProduct product = findProduct(productCode);
        if (product.getEffectiveTo() != null
                && product.getEffectiveTo().isBefore(LocalDate.now(ZoneOffset.UTC))) {
            throw new InvalidRequestException("An expired product cannot be activated");
        }
        if (productCoverageRepository.findAllForProduct(product.getId()).isEmpty()) {
            throw new InvalidRequestException("A product must include at least one coverage before activation");
        }
        product.activate();
        return toResponse(product);
    }

    @Transactional
    public ProductResponse deactivate(String productCode) {
        InsuranceProduct product = findProduct(productCode);
        product.deactivate();
        return toResponse(product);
    }

    @Transactional(readOnly = true)
    public ProductResponse getProduct(String productCode) {
        return toResponse(findProduct(productCode));
    }

    @Transactional(readOnly = true)
    public ProductPageResponse listAvailableProducts(LocalDate effectiveOn, int page, int size) {
        LocalDate date = effectiveOn == null ? LocalDate.now(ZoneOffset.UTC) : effectiveOn;
        Page<ProductResponse> responsePage = productRepository.findAvailableOn(
                date,
                PageRequest.of(page, size, Sort.by("productName").ascending())
        ).map(this::toResponse);
        return new ProductPageResponse(
                responsePage.getContent(),
                responsePage.getNumber(),
                responsePage.getSize(),
                responsePage.getTotalElements(),
                responsePage.getTotalPages()
        );
    }

    @Transactional
    public CoverageResponse createCoverage(CoverageRequest request) {
        String code = normalizeCode(request.coverageCode());
        if (coverageRepository.existsByCoverageCodeIgnoreCase(code)) {
            throw new DuplicateResourceException("Coverage code already exists: " + code);
        }
        Coverage coverage = coverageRepository.save(new Coverage(
                code,
                request.coverageName().strip(),
                normalizeOptional(request.description())
        ));
        return CoverageResponse.from(coverage);
    }

    @Transactional(readOnly = true)
    public List<CoverageResponse> listCoverages() {
        return coverageRepository.findAllByOrderByCoverageCode().stream()
                .map(CoverageResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CoverageResponse getCoverage(String coverageCode) {
        return CoverageResponse.from(findCoverage(coverageCode));
    }

    private void validateProductRequest(ProductRequest request) {
        if (request.effectiveTo() != null && request.effectiveTo().isBefore(request.effectiveFrom())) {
            throw new InvalidRequestException("Product effectiveTo must be on or after effectiveFrom");
        }
        if (!request.coverageDetails().isObject()
                || !request.eligibilityRules().isObject()
                || !request.premiumConfiguration().isObject()) {
            throw new InvalidRequestException("Coverage details, eligibility rules, and premium configuration must be JSON objects");
        }
        List<Long> coverageIds = request.coverages().stream()
                .map(ProductCoverageRequest::coverageId)
                .toList();
        if (new HashSet<>(coverageIds).size() != coverageIds.size()) {
            throw new InvalidRequestException("A coverage can only be selected once for a product");
        }
    }

    private void replaceCoverages(InsuranceProduct product, List<ProductCoverageRequest> requestedCoverages) {
        List<Long> ids = requestedCoverages.stream().map(ProductCoverageRequest::coverageId).toList();
        Map<Long, Coverage> coverageById = coverageRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Coverage::getId, Function.identity()));
        for (Long id : ids) {
            if (!coverageById.containsKey(id)) {
                throw new ResourceNotFoundException("Coverage", id);
            }
        }

        productCoverageRepository.deleteAllForProduct(product.getId());
        List<ProductCoverage> productCoverages = requestedCoverages.stream()
                .map(request -> new ProductCoverage(
                        product,
                        coverageById.get(request.coverageId()),
                        request.required(),
                        request.baseRate()
                ))
                .toList();
        productCoverageRepository.saveAll(productCoverages);
    }

    private ProductResponse toResponse(InsuranceProduct product) {
        return ProductResponse.from(
                product,
                productCoverageRepository.findAllForProduct(product.getId())
        );
    }

    private InsuranceProduct findProduct(String productCode) {
        return productRepository.findByProductCodeIgnoreCase(normalizeCode(productCode))
                .orElseThrow(() -> new ResourceNotFoundException("Product", productCode));
    }

    private Coverage findCoverage(String coverageCode) {
        return coverageRepository.findByCoverageCodeIgnoreCase(normalizeCode(coverageCode))
                .orElseThrow(() -> new ResourceNotFoundException("Coverage", coverageCode));
    }

    private String normalizeCode(String code) {
        return code.strip().toUpperCase(Locale.ROOT);
    }

    private String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
