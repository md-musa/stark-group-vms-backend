package com.musa.stark_group_vms.dto;

import com.musa.stark_group_vms.enums.DriverStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record DriverResponse(
        Long id,
        String name,
        String phone,
        String email,
        String licenseNumber,
        LocalDate licenseExpiryDate,
        String address,
        DriverStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
