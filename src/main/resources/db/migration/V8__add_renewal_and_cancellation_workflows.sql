ALTER TABLE insurance_policy
    MODIFY COLUMN source_quote_id BIGINT NULL,
    ADD COLUMN renewed_from_policy_id BIGINT NULL AFTER source_quote_id,
    ADD CONSTRAINT uq_insurance_policy_renewed_from UNIQUE (renewed_from_policy_id),
    ADD CONSTRAINT fk_insurance_policy_renewed_from
        FOREIGN KEY (renewed_from_policy_id) REFERENCES insurance_policy (id);

ALTER TABLE policy_endorsement
    DROP CHECK chk_policy_endorsement_status;

ALTER TABLE policy_endorsement
    ADD CONSTRAINT chk_policy_endorsement_status
        CHECK (status IN ('SCHEDULED', 'APPLIED', 'CANCELLED'));

ALTER TABLE policy_transaction
    DROP CHECK chk_policy_transaction_type;

ALTER TABLE policy_transaction
    ADD CONSTRAINT chk_policy_transaction_type
        CHECK (transaction_type IN (
            'ISSUED',
            'ACTIVATED',
            'EXPIRED',
            'ENDORSEMENT_SCHEDULED',
            'ENDORSEMENT_APPLIED',
            'ENDORSEMENT_CANCELLED',
            'RENEWAL_OFFERED',
            'RENEWAL_EXPIRED',
            'RENEWAL_ACCEPTED',
            'RENEWAL_DECLINED',
            'RENEWAL_WITHDRAWN',
            'RENEWAL_ISSUED',
            'CANCELLATION_SCHEDULED',
            'CANCELLATION_APPLIED'
        ));

CREATE TABLE policy_renewal (
    id BIGINT NOT NULL AUTO_INCREMENT,
    renewal_number VARCHAR(40) NOT NULL,
    policy_id BIGINT NOT NULL,
    renewed_policy_id BIGINT NULL,
    source_version_number INT NOT NULL,
    status VARCHAR(16) NOT NULL,
    expires_on DATE NOT NULL,
    effective_from DATE NOT NULL,
    effective_to DATE NOT NULL,
    duration_days INT NOT NULL,
    product_snapshot JSON NOT NULL,
    selected_coverages JSON NOT NULL,
    risk_information JSON NOT NULL,
    insured_details JSON NOT NULL,
    insured_items JSON NOT NULL,
    currency CHAR(3) NOT NULL,
    base_premium DECIMAL(19, 2) NOT NULL,
    coverage_premium DECIMAL(19, 2) NOT NULL,
    risk_loading DECIMAL(19, 2) NOT NULL,
    additional_charges DECIMAL(19, 2) NOT NULL,
    discount_amount DECIMAL(19, 2) NOT NULL,
    total_premium DECIMAL(19, 2) NOT NULL,
    created_by VARCHAR(254) NOT NULL,
    decision_reason VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_policy_renewal_number UNIQUE (renewal_number),
    CONSTRAINT uq_policy_renewed_policy UNIQUE (renewed_policy_id),
    CONSTRAINT chk_policy_renewal_source_version CHECK (source_version_number > 0),
    CONSTRAINT chk_policy_renewal_status CHECK (
        status IN ('OFFERED', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'WITHDRAWN')
    ),
    CONSTRAINT chk_policy_renewal_dates CHECK (
        effective_to >= effective_from
        AND expires_on < effective_from
        AND duration_days BETWEEN 1 AND 366
    ),
    CONSTRAINT chk_policy_renewal_amounts CHECK (
        base_premium >= 0
        AND coverage_premium >= 0
        AND risk_loading >= 0
        AND additional_charges >= 0
        AND discount_amount >= 0
        AND total_premium >= 0
    ),
    INDEX idx_policy_renewal_policy_status (policy_id, status),
    INDEX idx_policy_renewal_expiry (status, expires_on),
    CONSTRAINT fk_policy_renewal_policy
        FOREIGN KEY (policy_id) REFERENCES insurance_policy (id),
    CONSTRAINT fk_policy_renewal_new_policy
        FOREIGN KEY (renewed_policy_id) REFERENCES insurance_policy (id)
);

CREATE TABLE policy_cancellation (
    id BIGINT NOT NULL AUTO_INCREMENT,
    cancellation_number VARCHAR(40) NOT NULL,
    policy_id BIGINT NOT NULL,
    effective_date DATE NOT NULL,
    status VARCHAR(16) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    refund_amount DECIMAL(19, 2) NOT NULL,
    requested_by VARCHAR(254) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_policy_cancellation_number UNIQUE (cancellation_number),
    CONSTRAINT uq_policy_cancellation_policy UNIQUE (policy_id),
    CONSTRAINT chk_policy_cancellation_status CHECK (status IN ('SCHEDULED', 'COMPLETED')),
    CONSTRAINT chk_policy_cancellation_refund CHECK (refund_amount >= 0),
    INDEX idx_policy_cancellation_effective (status, effective_date),
    CONSTRAINT fk_policy_cancellation_policy
        FOREIGN KEY (policy_id) REFERENCES insurance_policy (id)
);
