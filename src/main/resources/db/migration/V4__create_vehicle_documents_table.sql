CREATE TABLE vehicle_documents (
    id            BIGSERIAL    PRIMARY KEY,
    vehicle_id    BIGINT       NOT NULL,
    document_type VARCHAR(50)  NOT NULL,
    file_name     VARCHAR(255) NOT NULL,
    file_path     VARCHAR(500) NOT NULL UNIQUE,
    issue_date    DATE,
    expiry_date   DATE,
    uploaded_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_vehicle_documents_vehicle
        FOREIGN KEY (vehicle_id) REFERENCES vehicles (id) ON DELETE CASCADE,
    CONSTRAINT chk_vehicle_documents_type
        CHECK (document_type IN ('REGISTRATION', 'TAX_TOKEN', 'INSURANCE', 'FITNESS_CERTIFICATE', 'OTHER'))
);

CREATE INDEX idx_vehicle_documents_vehicle_id ON vehicle_documents (vehicle_id);
CREATE INDEX idx_vehicle_documents_expiry_date ON vehicle_documents (expiry_date);
