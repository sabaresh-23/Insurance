ALTER TABLE insurance_policy
    ADD COLUMN risk_information JSON NULL AFTER selected_coverages,
    ADD COLUMN insured_details JSON NULL AFTER risk_information,
    ADD COLUMN insured_items JSON NULL AFTER insured_details;

UPDATE insurance_policy p
JOIN insurance_quote q ON q.id = p.source_quote_id
JOIN customer c ON c.id = p.customer_id
SET p.risk_information = q.risk_information,
    p.insured_details = JSON_OBJECT(
        'firstName', c.first_name,
        'lastName', c.last_name,
        'email', c.email,
        'phoneNumber', c.phone_number
    ),
    p.insured_items = CASE
        WHEN JSON_TYPE(JSON_EXTRACT(q.risk_information, '$.insuredItems')) = 'ARRAY'
            THEN JSON_EXTRACT(q.risk_information, '$.insuredItems')
        ELSE JSON_ARRAY()
    END;

ALTER TABLE insurance_policy
    MODIFY COLUMN risk_information JSON NOT NULL,
    MODIFY COLUMN insured_details JSON NOT NULL,
    MODIFY COLUMN insured_items JSON NOT NULL;

CREATE TABLE policy_version (
    id BIGINT NOT NULL AUTO_INCREMENT,
    policy_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    effective_from DATE NOT NULL,
    insured_details JSON NOT NULL,
    selected_coverages JSON NOT NULL,
    insured_items JSON NOT NULL,
    risk_information JSON NOT NULL,
    currency CHAR(3) NOT NULL,
    base_premium DECIMAL(19, 2) NOT NULL,
    coverage_premium DECIMAL(19, 2) NOT NULL,
    risk_loading DECIMAL(19, 2) NOT NULL,
    additional_charges DECIMAL(19, 2) NOT NULL,
    discount_amount DECIMAL(19, 2) NOT NULL,
    total_premium DECIMAL(19, 2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_policy_version_number UNIQUE (policy_id, version_number),
    CONSTRAINT chk_policy_version_number CHECK (version_number > 0),
    CONSTRAINT chk_policy_version_amounts CHECK (
        base_premium >= 0
        AND coverage_premium >= 0
        AND risk_loading >= 0
        AND additional_charges >= 0
        AND discount_amount >= 0
        AND total_premium >= 0
    ),
    INDEX idx_policy_version_effective (policy_id, effective_from, version_number),
    CONSTRAINT fk_policy_version_policy
        FOREIGN KEY (policy_id) REFERENCES insurance_policy (id)
);

INSERT INTO policy_version (
    policy_id,
    version_number,
    effective_from,
    insured_details,
    selected_coverages,
    insured_items,
    risk_information,
    currency,
    base_premium,
    coverage_premium,
    risk_loading,
    additional_charges,
    discount_amount,
    total_premium
)
SELECT
    id,
    1,
    effective_from,
    insured_details,
    selected_coverages,
    insured_items,
    risk_information,
    currency,
    base_premium,
    coverage_premium,
    risk_loading,
    additional_charges,
    discount_amount,
    total_premium
FROM insurance_policy;

CREATE TABLE policy_endorsement (
    id BIGINT NOT NULL AUTO_INCREMENT,
    endorsement_number VARCHAR(40) NOT NULL,
    policy_id BIGINT NOT NULL,
    policy_version_id BIGINT NOT NULL,
    effective_date DATE NOT NULL,
    status VARCHAR(16) NOT NULL,
    changes JSON NOT NULL,
    created_by VARCHAR(254) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_policy_endorsement_number UNIQUE (endorsement_number),
    CONSTRAINT uq_policy_endorsement_effective UNIQUE (policy_id, effective_date),
    CONSTRAINT uq_policy_endorsement_version UNIQUE (policy_version_id),
    CONSTRAINT chk_policy_endorsement_status CHECK (status IN ('SCHEDULED', 'APPLIED')),
    INDEX idx_endorsement_effective (status, effective_date),
    CONSTRAINT fk_policy_endorsement_policy
        FOREIGN KEY (policy_id) REFERENCES insurance_policy (id),
    CONSTRAINT fk_policy_endorsement_version
        FOREIGN KEY (policy_version_id) REFERENCES policy_version (id)
);

ALTER TABLE policy_transaction
    DROP CHECK chk_policy_transaction_type;

ALTER TABLE policy_transaction
    ADD CONSTRAINT chk_policy_transaction_type
        CHECK (transaction_type IN (
            'ISSUED',
            'ACTIVATED',
            'EXPIRED',
            'ENDORSEMENT_SCHEDULED',
            'ENDORSEMENT_APPLIED'
        ));
