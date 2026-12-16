CREATE TABLE insurance_document (
    id BIGINT NOT NULL AUTO_INCREMENT,
    document_number VARCHAR(40) NOT NULL,
    document_type VARCHAR(16) NOT NULL,
    policy_id BIGINT,
    claim_id BIGINT,
    original_file_name VARCHAR(255) NOT NULL,
    media_type VARCHAR(100) NOT NULL,
    size_bytes BIGINT NOT NULL,
    sha256 CHAR(64) NOT NULL,
    storage_key CHAR(36) NOT NULL,
    uploaded_by VARCHAR(254) NOT NULL,
    uploaded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_insurance_document_number UNIQUE (document_number),
    CONSTRAINT uq_insurance_document_storage_key UNIQUE (storage_key),
    CONSTRAINT chk_insurance_document_type
        CHECK (document_type IN ('POLICY', 'CLAIM')),
    CONSTRAINT chk_insurance_document_reference CHECK (
        (document_type = 'POLICY' AND policy_id IS NOT NULL AND claim_id IS NULL)
        OR (document_type = 'CLAIM' AND policy_id IS NULL AND claim_id IS NOT NULL)
    ),
    CONSTRAINT chk_insurance_document_media_type
        CHECK (media_type IN ('application/pdf', 'image/jpeg', 'image/png')),
    CONSTRAINT chk_insurance_document_size
        CHECK (size_bytes BETWEEN 1 AND 10485760),
    INDEX idx_document_policy_uploaded (policy_id, uploaded_at),
    INDEX idx_document_claim_uploaded (claim_id, uploaded_at),
    CONSTRAINT fk_insurance_document_policy
        FOREIGN KEY (policy_id) REFERENCES insurance_policy (id),
    CONSTRAINT fk_insurance_document_claim
        FOREIGN KEY (claim_id) REFERENCES insurance_claim (id)
);
