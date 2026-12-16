package com.sabaresh.insurance.document;

import com.sabaresh.insurance.claim.Claim;
import com.sabaresh.insurance.policy.Policy;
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
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(
        name = "insurance_document",
        indexes = {
                @Index(name = "idx_document_policy_uploaded", columnList = "policy_id,uploaded_at"),
                @Index(name = "idx_document_claim_uploaded", columnList = "claim_id,uploaded_at")
        }
)
public class InsuranceDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "document_number", nullable = false, unique = true, length = 40)
    private String documentNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 16)
    private DocumentType type;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "policy_id")
    private Policy policy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "claim_id")
    private Claim claim;

    @Column(name = "original_file_name", nullable = false, length = 255)
    private String originalFileName;

    @Column(name = "media_type", nullable = false, length = 100)
    private String mediaType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "sha256", nullable = false, length = 64)
    private String sha256;

    @Column(name = "storage_key", nullable = false, unique = true, length = 36)
    private String storageKey;

    @Column(name = "uploaded_by", nullable = false, length = 254)
    private String uploadedBy;

    @CreationTimestamp
    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private Instant uploadedAt;

    protected InsuranceDocument() {
    }

    private InsuranceDocument(
            DocumentType type,
            Policy policy,
            Claim claim,
            String originalFileName,
            String mediaType,
            long sizeBytes,
            String sha256,
            String storageKey,
            String uploadedBy
    ) {
        this.documentNumber = "DOC-" + UUID.randomUUID().toString().toUpperCase(Locale.ROOT);
        this.type = type;
        this.policy = policy;
        this.claim = claim;
        this.originalFileName = originalFileName;
        this.mediaType = mediaType;
        this.sizeBytes = sizeBytes;
        this.sha256 = sha256;
        this.storageKey = storageKey;
        this.uploadedBy = uploadedBy;
    }

    public static InsuranceDocument forPolicy(
            Policy policy,
            String originalFileName,
            String mediaType,
            long sizeBytes,
            String sha256,
            String storageKey,
            String uploadedBy
    ) {
        return new InsuranceDocument(
                DocumentType.POLICY, policy, null, originalFileName, mediaType,
                sizeBytes, sha256, storageKey, uploadedBy
        );
    }

    public static InsuranceDocument forClaim(
            Claim claim,
            String originalFileName,
            String mediaType,
            long sizeBytes,
            String sha256,
            String storageKey,
            String uploadedBy
    ) {
        return new InsuranceDocument(
                DocumentType.CLAIM, null, claim, originalFileName, mediaType,
                sizeBytes, sha256, storageKey, uploadedBy
        );
    }

    public Long getId() {
        return id;
    }

    public String getDocumentNumber() {
        return documentNumber;
    }

    public DocumentType getType() {
        return type;
    }

    public Policy getPolicy() {
        return policy;
    }

    public Claim getClaim() {
        return claim;
    }

    public String getOriginalFileName() {
        return originalFileName;
    }

    public String getMediaType() {
        return mediaType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public String getSha256() {
        return sha256;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public String getUploadedBy() {
        return uploadedBy;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }
}
