CREATE INDEX IF NOT EXISTS idx_vehicles_vehicle_type ON vehicles (vehicle_type);
CREATE INDEX IF NOT EXISTS idx_vehicles_fuel_type ON vehicles (fuel_type);
CREATE INDEX IF NOT EXISTS idx_vehicles_created_at ON vehicles (created_at DESC);
