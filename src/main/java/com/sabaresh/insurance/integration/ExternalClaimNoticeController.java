package com.sabaresh.insurance.integration;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Size;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@Validated
@RestController
@RequestMapping("/api/v1/integrations/claims")
@Tag(name = "External integrations")
@SecurityRequirement(name = "bearerAuth")
public class ExternalClaimNoticeController {

    private final ExternalClaimNoticeService noticeService;
    private final ExternalClaimAcknowledgementWriter acknowledgementWriter;

    public ExternalClaimNoticeController(
            ExternalClaimNoticeService noticeService,
            ExternalClaimAcknowledgementWriter acknowledgementWriter
    ) {
        this.noticeService = noticeService;
        this.acknowledgementWriter = acknowledgementWriter;
    }

    @PostMapping(consumes = MediaType.APPLICATION_XML_VALUE, produces = MediaType.APPLICATION_XML_VALUE)
    @PreAuthorize("@integrationAuthorization.canSubmitClaimNotice(authentication)")
    public ResponseEntity<String> submitClaimNotice(
            @RequestBody @Size(max = 1_000_000) String xml,
            @AuthenticationPrincipal Jwt jwt
    ) {
        ExternalClaimAcknowledgement acknowledgement = noticeService.receive(xml, jwt.getSubject());
        String responseXml = acknowledgementWriter.write(acknowledgement);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/claims/{claimNumber}")
                .buildAndExpand(acknowledgement.claimNumber())
                .toUri();
        return ResponseEntity.created(location)
                .contentType(MediaType.APPLICATION_XML)
                .body(responseXml);
    }
}
