CREATE TABLE insurance_quote (
    id BIGINT NOT NULL AUTO_INCREMENT,
    quote_number VARCHAR(40) NOT NULL,
    customer_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL,
    effective_from DATE NOT NULL,
    effective_to DATE NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    duration_days INT NOT NULL,
    currency CHAR(3) NOT NULL,
    base_premium DECIMAL(19, 2) NOT NULL,
    coverage_premium DECIMAL(19, 2) NOT NULL,
    risk_loading DECIMAL(19, 2) NOT NULL,
    additional_charges DECIMAL(19, 2) NOT NULL,
    discount_amount DECIMAL(19, 2) NOT NULL,
    total_premium DECIMAL(19, 2) NOT NULL,
    risk_information JSON NOT NULL,
    product_snapshot JSON NOT NULL,
    selected_coverages JSON NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_insurance_quote_number UNIQUE (quote_number),
    CONSTRAINT chk_quote_status
        CHECK (status IN ('PENDING_UNDERWRITING', 'APPROVED', 'MANUAL_REVIEW', 'DECLINED', 'EXPIRED', 'CONVERTED')),
    CONSTRAINT chk_quote_effective_dates CHECK (effective_to >= effective_from),
    CONSTRAINT chk_quote_duration CHECK (duration_days BETWEEN 1 AND 366),
    CONSTRAINT chk_quote_amounts CHECK (
        base_premium >= 0
        AND coverage_premium >= 0
        AND risk_loading >= 0
        AND additional_charges >= 0
        AND discount_amount >= 0
        AND total_premium >= 0
    ),
    INDEX idx_quote_customer_created (customer_id, created_at),
    INDEX idx_quote_status_expiry (status, expires_at),
    CONSTRAINT fk_quote_customer
        FOREIGN KEY (customer_id) REFERENCES customer (id),
    CONSTRAINT fk_quote_product
        FOREIGN KEY (product_id) REFERENCES insurance_product (id)
);
