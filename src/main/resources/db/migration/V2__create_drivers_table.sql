CREATE TABLE drivers (
    id                  BIGSERIAL    PRIMARY KEY,
    name                VARCHAR(100) NOT NULL,
    phone               VARCHAR(20),
    email               VARCHAR(150) UNIQUE,
    license_number      VARCHAR(50)  NOT NULL UNIQUE,
    license_expiry_date DATE,
    address             VARCHAR(255),
    status              VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE',
    created_at          TIMESTAMP,
    updated_at          TIMESTAMP,
    CONSTRAINT chk_drivers_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX idx_drivers_status ON drivers (status);
CREATE INDEX idx_drivers_license_expiry_date ON drivers (license_expiry_date);
CREATE INDEX idx_drivers_phone ON drivers (phone);
