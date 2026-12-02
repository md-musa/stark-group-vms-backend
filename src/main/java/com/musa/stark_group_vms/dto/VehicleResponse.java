package com.musa.stark_group_vms.dto;

import com.musa.stark_group_vms.enums.FuelType;
import com.musa.stark_group_vms.enums.VehicleStatus;
import com.musa.stark_group_vms.enums.VehicleType;

import java.time.LocalDateTime;

public record VehicleResponse(
        Long id,
        String vehicleNumber,
        VehicleType vehicleType,
        String brand,
        String model,
        Integer manufacturingYear,
        String color,
        FuelType fuelType,
        Integer seatingCapacity,
        String driverName,
        String driverPhone,
        DriverSummaryResponse driver,
        VehicleStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public VehicleResponse(
            Long id,
            String vehicleNumber,
            VehicleType vehicleType,
            String brand,
            String model,
            Integer manufacturingYear,
            String color,
            FuelType fuelType,
            Integer seatingCapacity,
            String driverName,
            String driverPhone,
            VehicleStatus status,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        this(
                id,
                vehicleNumber,
                vehicleType,
                brand,
                model,
                manufacturingYear,
                color,
                fuelType,
                seatingCapacity,
                driverName,
                driverPhone,
                null,
                status,
                createdAt,
                updatedAt
        );
    }
}
