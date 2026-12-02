UPDATE vehicles
SET status = 'ACTIVE'
WHERE status IN ('AVAILABLE', 'IN_USE');

ALTER TABLE vehicles
    ADD CONSTRAINT chk_vehicles_status
        CHECK (status IN ('ACTIVE', 'INACTIVE', 'MAINTENANCE'));

CREATE INDEX IF NOT EXISTS idx_vehicles_status ON vehicles (status);
