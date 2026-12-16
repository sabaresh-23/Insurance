package com.sabaresh.insurance.document;

import com.sabaresh.insurance.claim.Claim;
import com.sabaresh.insurance.claim.ClaimRepository;
import com.sabaresh.insurance.policy.Policy;
import com.sabaresh.insurance.policy.PolicyRepository;
import com.sabaresh.insurance.shared.InvalidRequestException;
import com.sabaresh.insurance.shared.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class InsuranceDocumentService {

    private static final Logger log = LoggerFactory.getLogger(InsuranceDocumentService.class);
    private static final long MAX_DOCUMENT_SIZE = 10 * 1024 * 1024;

    private final PolicyRepository policyRepository;
    private final ClaimRepository claimRepository;
    private final InsuranceDocumentRepository documentRepository;
    private final DocumentStorage documentStorage;

    public InsuranceDocumentService(
            PolicyRepository policyRepository,
            ClaimRepository claimRepository,
            InsuranceDocumentRepository documentRepository,
            DocumentStorage documentStorage
    ) {
        this.policyRepository = policyRepository;
        this.claimRepository = claimRepository;
        this.documentRepository = documentRepository;
        this.documentStorage = documentStorage;
    }

    @Transactional
    public InsuranceDocumentResponse uploadToPolicy(
            String policyNumber,
            MultipartFile file,
            String actor
    ) {
        Policy policy = policyRepository.findByPolicyNumberIgnoreCase(policyNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Policy", policyNumber));
        return store(DocumentType.POLICY, policy, null, file, actor);
    }

    @Transactional
    public InsuranceDocumentResponse uploadToClaim(
            String claimNumber,
            MultipartFile file,
            String actor
    ) {
        Claim claim = claimRepository.findByClaimNumberIgnoreCase(claimNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Claim", claimNumber));
        return store(DocumentType.CLAIM, null, claim, file, actor);
    }

    @Transactional(readOnly = true)
    public List<InsuranceDocumentResponse> listForPolicy(String policyNumber) {
        requirePolicy(policyNumber);
        return documentRepository
                .findAllByPolicy_PolicyNumberIgnoreCaseOrderByUploadedAtDescIdDesc(policyNumber)
                .stream()
                .map(InsuranceDocumentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InsuranceDocumentResponse> listForClaim(String claimNumber) {
        requireClaim(claimNumber);
        return documentRepository
                .findAllByClaim_ClaimNumberIgnoreCaseOrderByUploadedAtDescIdDesc(claimNumber)
                .stream()
                .map(InsuranceDocumentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public StoredDocument getForPolicy(String policyNumber, String documentNumber) {
        InsuranceDocument document = documentRepository
                .findByDocumentNumberIgnoreCaseAndPolicy_PolicyNumberIgnoreCase(
                        documentNumber, policyNumber
                )
                .orElseThrow(() -> new ResourceNotFoundException("Policy document", documentNumber));
        return load(document);
    }

    @Transactional(readOnly = true)
    public StoredDocument getForClaim(String claimNumber, String documentNumber) {
        InsuranceDocument document = documentRepository
                .findByDocumentNumberIgnoreCaseAndClaim_ClaimNumberIgnoreCase(
                        documentNumber, claimNumber
                )
                .orElseThrow(() -> new ResourceNotFoundException("Claim document", documentNumber));
        return load(document);
    }

    private InsuranceDocumentResponse store(
            DocumentType type,
            Policy policy,
            Claim claim,
            MultipartFile file,
            String actor
    ) {
        if (file == null || file.isEmpty() || file.getSize() > MAX_DOCUMENT_SIZE) {
            throw new InvalidRequestException("Document size must be between 1 byte and 10 MiB");
        }

        String mediaType = validateMediaType(file.getContentType(), file.getOriginalFilename());
        String fileName = validateFileName(file.getOriginalFilename());
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException exception) {
            throw new DocumentStorageException("Could not read uploaded document", exception);
        }
        if (content.length == 0 || content.length > MAX_DOCUMENT_SIZE) {
            throw new InvalidRequestException("Document size must be between 1 byte and 10 MiB");
        }
        validateFileSignature(content, mediaType);

        String storageKey = UUID.randomUUID().toString();
        String sha256 = sha256(content);
        documentStorage.store(storageKey, content);
        try {
            InsuranceDocument document = type == DocumentType.POLICY
                    ? InsuranceDocument.forPolicy(
                            policy, fileName, mediaType, content.length, sha256, storageKey, actor
                    )
                    : InsuranceDocument.forClaim(
                            claim, fileName, mediaType, content.length, sha256, storageKey, actor
                    );
            InsuranceDocument saved = documentRepository.save(document);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        try {
                            documentStorage.delete(storageKey);
                        } catch (RuntimeException exception) {
                            log.error("Failed to remove a document file after its database transaction rolled back",
                                    exception);
                        }
                    }
                }
            });
            return InsuranceDocumentResponse.from(saved);
        } catch (RuntimeException exception) {
            try {
                documentStorage.delete(storageKey);
            } catch (RuntimeException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }
    }

    private String validateMediaType(String contentType, String originalFileName) {
        if (contentType == null) {
            throw new InvalidRequestException("Only PDF, JPEG, and PNG documents are accepted");
        }
        String mediaType = contentType.split(";", 2)[0].strip().toLowerCase(Locale.ROOT);
        String fileName = originalFileName == null
                ? ""
                : originalFileName.replace('\\', '/').toLowerCase(Locale.ROOT);
        boolean validExtension = switch (mediaType) {
            case "application/pdf" -> fileName.endsWith(".pdf");
            case "image/jpeg" -> fileName.endsWith(".jpg") || fileName.endsWith(".jpeg");
            case "image/png" -> fileName.endsWith(".png");
            default -> false;
        };
        if (!validExtension) {
            throw new InvalidRequestException("Only matching PDF, JPEG, and PNG documents are accepted");
        }
        return mediaType;
    }

    private String validateFileName(String originalFileName) {
        if (originalFileName == null) {
            throw new InvalidRequestException("A document file name is required");
        }
        String fileName = originalFileName.replace('\\', '/');
        fileName = fileName.substring(fileName.lastIndexOf('/') + 1);
        if (fileName.isBlank()
                || fileName.length() > 255
                || fileName.chars().anyMatch(Character::isISOControl)) {
            throw new InvalidRequestException("Document file name must contain 1 to 255 valid characters");
        }
        return fileName;
    }

    private void validateFileSignature(byte[] content, String mediaType) {
        boolean valid = switch (mediaType) {
            case "application/pdf" -> startsWith(content, new byte[]{'%', 'P', 'D', 'F', '-'});
            case "image/png" -> startsWith(
                    content, new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}
            );
            case "image/jpeg" -> startsWith(content, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});
            default -> false;
        };
        if (!valid) {
            throw new InvalidRequestException("Document content does not match its declared file type");
        }
    }

    private boolean startsWith(byte[] content, byte[] signature) {
        if (content.length < signature.length) {
            return false;
        }
        for (int index = 0; index < signature.length; index++) {
            if (content[index] != signature[index]) {
                return false;
            }
        }
        return true;
    }

    private String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", exception);
        }
    }

    private StoredDocument load(InsuranceDocument document) {
        return new StoredDocument(
                InsuranceDocumentResponse.from(document),
                documentStorage.load(document.getStorageKey())
        );
    }

    private void requirePolicy(String policyNumber) {
        if (!policyRepository.existsByPolicyNumberIgnoreCase(policyNumber)) {
            throw new ResourceNotFoundException("Policy", policyNumber);
        }
    }

    private void requireClaim(String claimNumber) {
        if (!claimRepository.existsByClaimNumberIgnoreCase(claimNumber)) {
            throw new ResourceNotFoundException("Claim", claimNumber);
        }
    }

    public record StoredDocument(InsuranceDocumentResponse metadata, org.springframework.core.io.Resource resource) {
    }
}
