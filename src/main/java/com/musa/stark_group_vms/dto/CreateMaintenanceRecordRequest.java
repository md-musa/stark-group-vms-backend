package com.musa.stark_group_vms.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateMaintenanceRecordRequest(

        @NotBlank(message = "Maintenance type must not be blank")
        @Size(max = 100, message = "Maintenance type must not exceed 100 characters")
        String maintenanceType,

        @NotNull(message = "Maintenance date must not be null")
        LocalDate maintenanceDate,

        @NotNull(message = "Cost must not be null")
        @DecimalMin(value = "0.00", message = "Cost must not be negative")
        @Digits(integer = 10, fraction = 2, message = "Cost must have at most 10 integer digits and 2 decimal places")
        BigDecimal cost,

        @Size(max = 150, message = "Workshop must not exceed 150 characters")
        String workshop,

        @Size(max = 150, message = "Vendor must not exceed 150 characters")
        String vendor,

        String notes
) {
}
