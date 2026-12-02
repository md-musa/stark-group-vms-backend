package com.musa.stark_group_vms.mapper;

import com.musa.stark_group_vms.dto.CreateVehicleRequest;
import com.musa.stark_group_vms.dto.DriverSummaryResponse;
import com.musa.stark_group_vms.dto.UpdateVehicleRequest;
import com.musa.stark_group_vms.dto.VehicleResponse;
import com.musa.stark_group_vms.entity.Driver;
import com.musa.stark_group_vms.entity.Vehicle;
import com.musa.stark_group_vms.enums.VehicleStatus;
import org.springframework.stereotype.Component;

@Component
public class VehicleMapper {

    public Vehicle toEntity(CreateVehicleRequest request, String vehicleNumber) {
        return Vehicle.builder()
                .vehicleNumber(vehicleNumber)
                .vehicleType(request.vehicleType())
                .brand(request.brand())
                .model(request.model())
                .manufacturingYear(request.manufacturingYear())
                .color(request.color())
                .fuelType(request.fuelType())
                .seatingCapacity(request.seatingCapacity())
                .driverName(request.driverName())
                .driverPhone(request.driverPhone())
                .status(request.status() != null ? request.status() : VehicleStatus.ACTIVE)
                .build();
    }

    public void updateEntity(Vehicle vehicle, UpdateVehicleRequest request, String vehicleNumber) {
        vehicle.setVehicleNumber(vehicleNumber);
        vehicle.setVehicleType(request.vehicleType());
        vehicle.setBrand(request.brand());
        vehicle.setModel(request.model());
        vehicle.setManufacturingYear(request.manufacturingYear());
        vehicle.setColor(request.color());
        vehicle.setFuelType(request.fuelType());
        vehicle.setSeatingCapacity(request.seatingCapacity());
        vehicle.setDriverName(request.driverName());
        vehicle.setDriverPhone(request.driverPhone());
        if (request.status() != null) {
            vehicle.setStatus(request.status());
        }
    }

    public VehicleResponse toResponse(Vehicle vehicle) {
        Driver assignedDriver = vehicle.getDriver();
        DriverSummaryResponse driverSummary = assignedDriver == null
                ? null
                : new DriverSummaryResponse(
                        assignedDriver.getId(),
                        assignedDriver.getName(),
                        assignedDriver.getPhone(),
                        assignedDriver.getEmail(),
                        assignedDriver.getLicenseNumber(),
                        assignedDriver.getStatus()
                );

        String driverName = assignedDriver != null ? assignedDriver.getName() : vehicle.getDriverName();
        String driverPhone = assignedDriver != null ? assignedDriver.getPhone() : vehicle.getDriverPhone();

        return new VehicleResponse(
                vehicle.getId(),
                vehicle.getVehicleNumber(),
                vehicle.getVehicleType(),
                vehicle.getBrand(),
                vehicle.getModel(),
                vehicle.getManufacturingYear(),
                vehicle.getColor(),
                vehicle.getFuelType(),
                vehicle.getSeatingCapacity(),
                driverName,
                driverPhone,
                driverSummary,
                vehicle.getStatus(),
                vehicle.getCreatedAt(),
                vehicle.getUpdatedAt()
        );
    }
}
