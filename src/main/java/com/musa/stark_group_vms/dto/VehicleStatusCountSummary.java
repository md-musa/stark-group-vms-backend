package com.musa.stark_group_vms.dto;

public record VehicleStatusCountSummary(
        long totalVehicles,
        long activeVehicles,
        long inactiveVehicles,
        long maintenanceVehicles
) {
}
