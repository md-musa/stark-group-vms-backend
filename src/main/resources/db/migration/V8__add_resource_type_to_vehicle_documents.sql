ALTER TABLE vehicle_documents
    ADD COLUMN resource_type VARCHAR(20) NOT NULL DEFAULT 'raw';
