package com.musa.stark_group_vms.mapper;

import com.musa.stark_group_vms.dto.CreateMaintenanceRecordRequest;
import com.musa.stark_group_vms.dto.MaintenanceRecordResponse;
import com.musa.stark_group_vms.dto.UpdateMaintenanceRecordRequest;
import com.musa.stark_group_vms.entity.MaintenanceRecord;
import com.musa.stark_group_vms.entity.Vehicle;
import org.springframework.stereotype.Component;

@Component
public class MaintenanceRecordMapper {

    public MaintenanceRecord toEntity(CreateMaintenanceRecordRequest request, Vehicle vehicle) {
        return MaintenanceRecord.builder()
                .vehicle(vehicle)
                .maintenanceType(request.maintenanceType().trim())
                .maintenanceDate(request.maintenanceDate())
                .cost(request.cost())
                .workshop(normalizeOptionalText(request.workshop()))
                .vendor(normalizeOptionalText(request.vendor()))
                .notes(normalizeOptionalText(request.notes()))
                .build();
    }

    public void updateEntity(MaintenanceRecord record, UpdateMaintenanceRecordRequest request) {
        record.setMaintenanceType(request.maintenanceType().trim());
        record.setMaintenanceDate(request.maintenanceDate());
        record.setCost(request.cost());
        record.setWorkshop(normalizeOptionalText(request.workshop()));
        record.setVendor(normalizeOptionalText(request.vendor()));
        record.setNotes(normalizeOptionalText(request.notes()));
    }

    public MaintenanceRecordResponse toResponse(MaintenanceRecord record) {
        return new MaintenanceRecordResponse(
                record.getId(),
                record.getVehicle().getId(),
                record.getVehicle().getVehicleNumber(),
                record.getMaintenanceType(),
                record.getMaintenanceDate(),
                record.getCost(),
                record.getWorkshop(),
                record.getVendor(),
                record.getNotes(),
                record.getCreatedAt()
        );
    }

    private String normalizeOptionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
