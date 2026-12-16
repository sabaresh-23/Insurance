package com.sabaresh.insurance.quote;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@Validated
@RequestMapping("/api/v1/quotes")
@Tag(name = "Quotes")
@SecurityRequirement(name = "bearerAuth")
public class QuoteController {

    private final QuoteService quoteService;

    public QuoteController(QuoteService quoteService) {
        this.quoteService = quoteService;
    }

    @PostMapping
    @PreAuthorize("@quoteAuthorization.canCreate(authentication, #request.customerId())")
    public ResponseEntity<QuoteResponse> create(@Valid @RequestBody QuoteRequest request) {
        QuoteResponse quote = quoteService.createQuote(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{quoteId}")
                .buildAndExpand(quote.id())
                .toUri();
        return ResponseEntity.created(location).body(quote);
    }

    @GetMapping("/{quoteId}")
    @PreAuthorize("@quoteAuthorization.canAccess(authentication, #quoteId)")
    public QuoteResponse get(@PathVariable @Positive Long quoteId) {
        return quoteService.getQuote(quoteId);
    }
}
