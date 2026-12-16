package com.sabaresh.insurance.document;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Documents")
@SecurityRequirement(name = "bearerAuth")
public class InsuranceDocumentController {

    private final InsuranceDocumentService documentService;

    public InsuranceDocumentController(InsuranceDocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping(path = "/policies/{policyNumber}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@documentAuthorization.canManagePolicy(authentication, #policyNumber)")
    public InsuranceDocumentResponse uploadPolicyDocument(
            @PathVariable String policyNumber,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return documentService.uploadToPolicy(policyNumber, file, jwt.getSubject());
    }

    @GetMapping("/policies/{policyNumber}/documents")
    @PreAuthorize("@documentAuthorization.canAccessPolicy(authentication, #policyNumber)")
    public List<InsuranceDocumentResponse> listPolicyDocuments(@PathVariable String policyNumber) {
        return documentService.listForPolicy(policyNumber);
    }

    @GetMapping("/policies/{policyNumber}/documents/{documentNumber}")
    @PreAuthorize("@documentAuthorization.canAccessPolicy(authentication, #policyNumber)")
    public ResponseEntity<Resource> downloadPolicyDocument(
            @PathVariable String policyNumber,
            @PathVariable String documentNumber
    ) {
        return download(documentService.getForPolicy(policyNumber, documentNumber));
    }

    @PostMapping(path = "/claims/{claimNumber}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@documentAuthorization.canManageClaim(authentication, #claimNumber)")
    public InsuranceDocumentResponse uploadClaimDocument(
            @PathVariable String claimNumber,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return documentService.uploadToClaim(claimNumber, file, jwt.getSubject());
    }

    @GetMapping("/claims/{claimNumber}/documents")
    @PreAuthorize("@documentAuthorization.canAccessClaim(authentication, #claimNumber)")
    public List<InsuranceDocumentResponse> listClaimDocuments(@PathVariable String claimNumber) {
        return documentService.listForClaim(claimNumber);
    }

    @GetMapping("/claims/{claimNumber}/documents/{documentNumber}")
    @PreAuthorize("@documentAuthorization.canAccessClaim(authentication, #claimNumber)")
    public ResponseEntity<Resource> downloadClaimDocument(
            @PathVariable String claimNumber,
            @PathVariable String documentNumber
    ) {
        return download(documentService.getForClaim(claimNumber, documentNumber));
    }

    private ResponseEntity<Resource> download(InsuranceDocumentService.StoredDocument document) {
        InsuranceDocumentResponse metadata = document.metadata();
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(metadata.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(metadata.mediaType()))
                .contentLength(metadata.sizeBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(document.resource());
    }
}
