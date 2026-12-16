ALTER TABLE customer_address
    MODIFY COLUMN country_code VARCHAR(2) NOT NULL;

ALTER TABLE insurance_quote
    MODIFY COLUMN currency VARCHAR(3) NOT NULL;

ALTER TABLE insurance_policy
    MODIFY COLUMN currency VARCHAR(3) NOT NULL;

ALTER TABLE policy_version
    MODIFY COLUMN currency VARCHAR(3) NOT NULL;

ALTER TABLE policy_renewal
    MODIFY COLUMN currency VARCHAR(3) NOT NULL;

ALTER TABLE insurance_document
    MODIFY COLUMN sha256 VARCHAR(64) NOT NULL,
    MODIFY COLUMN storage_key VARCHAR(36) NOT NULL;
