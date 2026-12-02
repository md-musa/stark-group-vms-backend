package com.musa.stark_group_vms.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record MaintenanceRecordResponse(
        Long id,
        Long vehicleId,
        String vehicleNumber,
        String maintenanceType,
        LocalDate maintenanceDate,
        BigDecimal cost,
        String workshop,
        String vendor,
        String notes,
        LocalDateTime createdAt
) {
}
