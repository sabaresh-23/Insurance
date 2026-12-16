package com.sabaresh.insurance.product;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Products and coverages")
@SecurityRequirement(name = "bearerAuth")
public class ProductController {

    private static final String PRODUCT_CODE_PATTERN = "[A-Za-z0-9][A-Za-z0-9_-]{0,39}";

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping("/products")
    public ProductPageResponse listProducts(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate effectiveOn,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return productService.listAvailableProducts(effectiveOn, page, size);
    }

    @GetMapping("/products/{productCode}")
    public ProductResponse getProduct(
            @PathVariable @Pattern(regexp = PRODUCT_CODE_PATTERN) String productCode
    ) {
        return productService.getProduct(productCode);
    }

    @PostMapping("/products")
    @PreAuthorize("hasAnyRole('ADMIN', 'POLICY_AGENT')")
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody ProductRequest request) {
        ProductResponse product = productService.createProduct(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{productCode}")
                .buildAndExpand(product.productCode())
                .toUri();
        return ResponseEntity.created(location).body(product);
    }

    @PutMapping("/products/{productCode}")
    @PreAuthorize("hasAnyRole('ADMIN', 'POLICY_AGENT')")
    public ProductResponse updateDraft(
            @PathVariable @Pattern(regexp = PRODUCT_CODE_PATTERN) String productCode,
            @Valid @RequestBody ProductRequest request
    ) {
        return productService.updateDraft(productCode, request);
    }

    @PostMapping("/products/{productCode}/activate")
    @PreAuthorize("hasAnyRole('ADMIN', 'POLICY_AGENT')")
    public ProductResponse activate(@PathVariable @Pattern(regexp = PRODUCT_CODE_PATTERN) String productCode) {
        return productService.activate(productCode);
    }

    @PostMapping("/products/{productCode}/deactivate")
    @PreAuthorize("hasAnyRole('ADMIN', 'POLICY_AGENT')")
    public ProductResponse deactivate(@PathVariable @Pattern(regexp = PRODUCT_CODE_PATTERN) String productCode) {
        return productService.deactivate(productCode);
    }

    @GetMapping("/coverages")
    public List<CoverageResponse> listCoverages() {
        return productService.listCoverages();
    }

    @GetMapping("/coverages/{coverageCode}")
    public CoverageResponse getCoverage(
            @PathVariable @Pattern(regexp = PRODUCT_CODE_PATTERN) String coverageCode
    ) {
        return productService.getCoverage(coverageCode);
    }

    @PostMapping("/coverages")
    @PreAuthorize("hasAnyRole('ADMIN', 'POLICY_AGENT')")
    public ResponseEntity<CoverageResponse> createCoverage(@Valid @RequestBody CoverageRequest request) {
        CoverageResponse coverage = productService.createCoverage(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{coverageCode}")
                .buildAndExpand(coverage.coverageCode())
                .toUri();
        return ResponseEntity.created(location).body(coverage);
    }
}
