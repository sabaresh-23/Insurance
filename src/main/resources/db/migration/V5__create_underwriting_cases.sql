CREATE TABLE underwriting_case (
    id BIGINT NOT NULL AUTO_INCREMENT,
    quote_id BIGINT NOT NULL,
    status VARCHAR(24) NOT NULL,
    risk_score DECIMAL(10, 2) NOT NULL,
    assessment_result JSON NOT NULL,
    assessed_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_underwriting_case_quote UNIQUE (quote_id),
    CONSTRAINT chk_underwriting_case_status
        CHECK (status IN ('PENDING_REVIEW', 'APPROVED', 'DECLINED')),
    CONSTRAINT chk_underwriting_case_score CHECK (risk_score >= 0),
    INDEX idx_underwriting_case_queue (status, created_at),
    CONSTRAINT fk_underwriting_case_quote
        FOREIGN KEY (quote_id) REFERENCES insurance_quote (id)
);

CREATE TABLE underwriting_decision (
    id BIGINT NOT NULL AUTO_INCREMENT,
    underwriting_case_id BIGINT NOT NULL,
    decision_type VARCHAR(32) NOT NULL,
    reason VARCHAR(2000) NOT NULL,
    decided_by VARCHAR(254) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT chk_underwriting_decision_type
        CHECK (decision_type IN (
            'AUTO_APPROVED',
            'AUTO_DECLINED',
            'REFERRED',
            'MANUAL_APPROVED',
            'MANUAL_DECLINED'
        )),
    INDEX idx_underwriting_decision_case (underwriting_case_id, created_at),
    CONSTRAINT fk_underwriting_decision_case
        FOREIGN KEY (underwriting_case_id) REFERENCES underwriting_case (id)
);
