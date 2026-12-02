package com.musa.stark_group_vms.dto;

import java.math.BigDecimal;

public record DashboardSummaryResponse(
        long totalVehicles,
        long activeVehicles,
        long inactiveVehicles,
        long maintenanceVehicles,
        long totalDrivers,
        long activeDrivers,
        long inactiveDrivers,
        long expiredDocuments,
        long expiringSoonDocuments,
        long totalMaintenanceRecords,
        BigDecimal totalMaintenanceCost
) {
}
