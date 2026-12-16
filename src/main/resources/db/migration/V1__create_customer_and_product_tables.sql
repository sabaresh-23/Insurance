CREATE TABLE customer (
    id BIGINT NOT NULL AUTO_INCREMENT,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    email VARCHAR(254) NOT NULL,
    phone_number VARCHAR(32),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_customer_name (last_name, first_name),
    INDEX idx_customer_email (email)
);

CREATE TABLE customer_address (
    id BIGINT NOT NULL AUTO_INCREMENT,
    customer_id BIGINT NOT NULL,
    address_line_1 VARCHAR(200) NOT NULL,
    address_line_2 VARCHAR(200),
    city VARCHAR(100) NOT NULL,
    region VARCHAR(100),
    postal_code VARCHAR(24) NOT NULL,
    country_code CHAR(2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_customer_address_customer (customer_id),
    CONSTRAINT fk_customer_address_customer
        FOREIGN KEY (customer_id) REFERENCES customer (id)
);

CREATE TABLE insurance_product (
    id BIGINT NOT NULL AUTO_INCREMENT,
    product_code VARCHAR(40) NOT NULL,
    product_name VARCHAR(160) NOT NULL,
    product_type VARCHAR(40) NOT NULL,
    coverage_details JSON NOT NULL,
    eligibility_rules JSON NOT NULL,
    premium_configuration JSON NOT NULL,
    effective_from DATE NOT NULL,
    effective_to DATE,
    status VARCHAR(24) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_insurance_product_code UNIQUE (product_code),
    INDEX idx_product_status_dates (status, effective_from, effective_to)
);

CREATE TABLE coverage (
    id BIGINT NOT NULL AUTO_INCREMENT,
    coverage_code VARCHAR(40) NOT NULL,
    coverage_name VARCHAR(160) NOT NULL,
    description VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_coverage_code UNIQUE (coverage_code)
);

CREATE TABLE product_coverage (
    product_id BIGINT NOT NULL,
    coverage_id BIGINT NOT NULL,
    is_required BOOLEAN NOT NULL DEFAULT FALSE,
    base_rate DECIMAL(12, 6) NOT NULL,
    PRIMARY KEY (product_id, coverage_id),
    CONSTRAINT chk_product_coverage_base_rate CHECK (base_rate >= 0),
    CONSTRAINT fk_product_coverage_product
        FOREIGN KEY (product_id) REFERENCES insurance_product (id),
    CONSTRAINT fk_product_coverage_coverage
        FOREIGN KEY (coverage_id) REFERENCES coverage (id)
);
