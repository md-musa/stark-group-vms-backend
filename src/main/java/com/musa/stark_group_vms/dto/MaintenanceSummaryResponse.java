package com.musa.stark_group_vms.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record MaintenanceSummaryResponse(
        long totalRecords,
        BigDecimal totalCost,
        long currentMonthRecords,
        BigDecimal currentMonthCost,
        LocalDate currentMonthStart,
        LocalDate currentMonthEnd,
        List<MaintenanceRecordResponse> recentRecords
) {
}
