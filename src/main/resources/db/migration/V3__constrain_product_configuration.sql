ALTER TABLE insurance_product
    ADD CONSTRAINT chk_product_effective_dates
        CHECK (effective_to IS NULL OR effective_to >= effective_from),
    ADD CONSTRAINT chk_product_type
        CHECK (product_type IN ('AUTO', 'HOME', 'PERSONAL')),
    ADD CONSTRAINT chk_product_status
        CHECK (status IN ('DRAFT', 'ACTIVE', 'INACTIVE'));
