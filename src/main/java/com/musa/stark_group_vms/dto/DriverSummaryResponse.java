package com.musa.stark_group_vms.dto;

import com.musa.stark_group_vms.enums.DriverStatus;

public record DriverSummaryResponse(
        Long id,
        String name,
        String phone,
        String email,
        String licenseNumber,
        DriverStatus status
) {
}
