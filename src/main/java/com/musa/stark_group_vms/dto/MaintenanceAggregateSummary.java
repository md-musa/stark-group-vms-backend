package com.musa.stark_group_vms.dto;

import java.math.BigDecimal;

public record MaintenanceAggregateSummary(
        long totalRecords,
        BigDecimal totalCost,
        long currentMonthRecords,
        BigDecimal currentMonthCost
) {
    public MaintenanceAggregateSummary {
        totalCost = totalCost != null ? totalCost : BigDecimal.ZERO;
        currentMonthCost = currentMonthCost != null ? currentMonthCost : BigDecimal.ZERO;
    }
}
