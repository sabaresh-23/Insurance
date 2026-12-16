CREATE TABLE insurance_policy (
    id BIGINT NOT NULL AUTO_INCREMENT,
    policy_number VARCHAR(40) NOT NULL,
    source_quote_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    status VARCHAR(24) NOT NULL,
    effective_from DATE NOT NULL,
    effective_to DATE NOT NULL,
    duration_days INT NOT NULL,
    currency CHAR(3) NOT NULL,
    base_premium DECIMAL(19, 2) NOT NULL,
    coverage_premium DECIMAL(19, 2) NOT NULL,
    risk_loading DECIMAL(19, 2) NOT NULL,
    additional_charges DECIMAL(19, 2) NOT NULL,
    discount_amount DECIMAL(19, 2) NOT NULL,
    total_premium DECIMAL(19, 2) NOT NULL,
    product_snapshot JSON NOT NULL,
    selected_coverages JSON NOT NULL,
    issued_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_insurance_policy_number UNIQUE (policy_number),
    CONSTRAINT uq_insurance_policy_quote UNIQUE (source_quote_id),
    CONSTRAINT chk_insurance_policy_status
        CHECK (status IN (
            'DRAFT',
            'QUOTED',
            'PENDING_APPROVAL',
            'BOUND',
            'ACTIVE',
            'EXPIRED',
            'CANCELLED',
            'RENEWED'
        )),
    CONSTRAINT chk_insurance_policy_effective_dates CHECK (effective_to >= effective_from),
    CONSTRAINT chk_insurance_policy_duration CHECK (duration_days BETWEEN 1 AND 366),
    CONSTRAINT chk_insurance_policy_amounts CHECK (
        base_premium >= 0
        AND coverage_premium >= 0
        AND risk_loading >= 0
        AND additional_charges >= 0
        AND discount_amount >= 0
        AND total_premium >= 0
    ),
    INDEX idx_policy_customer_created (customer_id, created_at),
    INDEX idx_policy_status_dates (status, effective_from, effective_to),
    CONSTRAINT fk_insurance_policy_quote
        FOREIGN KEY (source_quote_id) REFERENCES insurance_quote (id),
    CONSTRAINT fk_insurance_policy_customer
        FOREIGN KEY (customer_id) REFERENCES customer (id),
    CONSTRAINT fk_insurance_policy_product
        FOREIGN KEY (product_id) REFERENCES insurance_product (id)
);

CREATE TABLE policy_transaction (
    id BIGINT NOT NULL AUTO_INCREMENT,
    policy_id BIGINT NOT NULL,
    transaction_type VARCHAR(24) NOT NULL,
    effective_on DATE NOT NULL,
    description VARCHAR(500) NOT NULL,
    performed_by VARCHAR(254) NOT NULL,
    recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT chk_policy_transaction_type
        CHECK (transaction_type IN ('ISSUED', 'ACTIVATED', 'EXPIRED')),
    INDEX idx_policy_transaction_history (policy_id, recorded_at, id),
    CONSTRAINT fk_policy_transaction_policy
        FOREIGN KEY (policy_id) REFERENCES insurance_policy (id)
);
