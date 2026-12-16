CREATE TABLE insurance_claim (
    id BIGINT NOT NULL AUTO_INCREMENT,
    claim_number VARCHAR(40) NOT NULL,
    policy_id BIGINT NOT NULL,
    status VARCHAR(24) NOT NULL,
    incident_date DATE NOT NULL,
    description VARCHAR(2000) NOT NULL,
    requested_amount DECIMAL(19, 2) NOT NULL,
    approved_amount DECIMAL(19, 2),
    settlement_reference VARCHAR(100),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_insurance_claim_number UNIQUE (claim_number),
    CONSTRAINT chk_insurance_claim_status
        CHECK (status IN ('SUBMITTED', 'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'SETTLED', 'CLOSED')),
    CONSTRAINT chk_insurance_claim_amounts CHECK (
        requested_amount > 0
        AND (approved_amount IS NULL OR (approved_amount > 0 AND approved_amount <= requested_amount))
    ),
    CONSTRAINT chk_insurance_claim_approval CHECK (
        (status IN ('APPROVED', 'SETTLED', 'CLOSED') AND approved_amount IS NOT NULL)
        OR (status NOT IN ('APPROVED', 'SETTLED', 'CLOSED') AND approved_amount IS NULL)
    ),
    CONSTRAINT chk_insurance_claim_settlement CHECK (
        (status IN ('SETTLED', 'CLOSED') AND settlement_reference IS NOT NULL)
        OR (status NOT IN ('SETTLED', 'CLOSED') AND settlement_reference IS NULL)
    ),
    INDEX idx_claim_policy_created (policy_id, created_at),
    INDEX idx_claim_status_created (status, created_at),
    CONSTRAINT fk_insurance_claim_policy
        FOREIGN KEY (policy_id) REFERENCES insurance_policy (id)
);

CREATE TABLE claim_transaction (
    id BIGINT NOT NULL AUTO_INCREMENT,
    claim_id BIGINT NOT NULL,
    transaction_type VARCHAR(24) NOT NULL,
    claim_status VARCHAR(24) NOT NULL,
    amount DECIMAL(19, 2),
    description VARCHAR(1000) NOT NULL,
    performed_by VARCHAR(254) NOT NULL,
    recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT chk_claim_transaction_type CHECK (
        transaction_type IN ('SUBMITTED', 'REVIEW_STARTED', 'APPROVED', 'REJECTED', 'SETTLED', 'CLOSED')
    ),
    CONSTRAINT chk_claim_transaction_status CHECK (
        claim_status IN ('SUBMITTED', 'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'SETTLED', 'CLOSED')
    ),
    CONSTRAINT chk_claim_transaction_amount CHECK (amount IS NULL OR amount > 0),
    INDEX idx_claim_transaction_history (claim_id, recorded_at, id),
    CONSTRAINT fk_claim_transaction_claim
        FOREIGN KEY (claim_id) REFERENCES insurance_claim (id)
);
