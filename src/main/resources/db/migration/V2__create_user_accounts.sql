ALTER TABLE customer
    DROP INDEX idx_customer_email,
    ADD CONSTRAINT uq_customer_email UNIQUE (email);

CREATE TABLE user_account (
    id BIGINT NOT NULL AUTO_INCREMENT,
    customer_id BIGINT,
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(32) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_user_account_email UNIQUE (email),
    CONSTRAINT uq_user_account_customer UNIQUE (customer_id),
    CONSTRAINT chk_user_account_role
        CHECK (role IN ('ADMIN', 'CUSTOMER', 'UNDERWRITER', 'POLICY_AGENT', 'CLAIMS_ADJUSTER')),
    CONSTRAINT fk_user_account_customer
        FOREIGN KEY (customer_id) REFERENCES customer (id)
);
