package com.musa.stark_group_vms.dto;

public record DriverStatusCountSummary(
        long totalDrivers,
        long activeDrivers,
        long inactiveDrivers
) {
}
