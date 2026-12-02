ALTER TABLE vehicles
    ADD COLUMN driver_id BIGINT;

ALTER TABLE vehicles
    ADD CONSTRAINT fk_vehicles_driver
        FOREIGN KEY (driver_id) REFERENCES drivers (id) ON DELETE SET NULL;

CREATE INDEX idx_vehicles_driver_id ON vehicles (driver_id);

DO $$
DECLARE
    v_rec         RECORD;
    v_clean_name  VARCHAR(100);
    v_clean_phone VARCHAR(20);
    v_driver_id   BIGINT;
BEGIN
    FOR v_rec IN
        SELECT id, driver_name, driver_phone, created_at, updated_at
        FROM vehicles
        WHERE driver_id IS NULL
          AND (NULLIF(TRIM(driver_name), '') IS NOT NULL
               OR NULLIF(TRIM(driver_phone), '') IS NOT NULL)
        ORDER BY id
    LOOP
        v_clean_name := COALESCE(NULLIF(TRIM(v_rec.driver_name), ''), 'Unknown Driver');
        v_clean_phone := NULLIF(TRIM(v_rec.driver_phone), '');
        v_driver_id := NULL;

        IF v_clean_phone IS NOT NULL THEN
            SELECT d.id INTO v_driver_id
            FROM drivers d
            WHERE d.phone = v_clean_phone
              AND LOWER(d.name) = LOWER(v_clean_name)
            ORDER BY d.id
            LIMIT 1;
        END IF;

        IF v_driver_id IS NULL THEN
            INSERT INTO drivers (
                name,
                phone,
                email,
                license_number,
                license_expiry_date,
                address,
                status,
                created_at,
                updated_at
            )
            VALUES (
                v_clean_name,
                v_clean_phone,
                NULL,
                'LEGACY-PENDING-' || v_rec.id,
                NULL,
                NULL,
                'ACTIVE',
                COALESCE(v_rec.created_at, CURRENT_TIMESTAMP),
                COALESCE(v_rec.updated_at, CURRENT_TIMESTAMP)
            )
            RETURNING id INTO v_driver_id;
        END IF;

        UPDATE vehicles
        SET driver_id = v_driver_id
        WHERE id = v_rec.id;
    END LOOP;
END $$;
