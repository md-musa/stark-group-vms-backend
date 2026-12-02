CREATE TABLE maintenance_records (
    id               BIGSERIAL      PRIMARY KEY,
    vehicle_id       BIGINT         NOT NULL,
    maintenance_type VARCHAR(100)   NOT NULL,
    maintenance_date DATE           NOT NULL,
    cost             NUMERIC(12, 2) NOT NULL,
    workshop         VARCHAR(150),
    vendor           VARCHAR(150),
    notes            TEXT,
    created_at       TIMESTAMP,
    CONSTRAINT fk_maintenance_records_vehicle
        FOREIGN KEY (vehicle_id) REFERENCES vehicles (id) ON DELETE CASCADE,
    CONSTRAINT chk_maintenance_records_cost_non_negative
        CHECK (cost >= 0)
);

CREATE INDEX idx_maintenance_records_vehicle_id ON maintenance_records (vehicle_id);
CREATE INDEX idx_maintenance_records_maintenance_date ON maintenance_records (maintenance_date);
