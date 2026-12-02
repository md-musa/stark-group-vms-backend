package com.musa.stark_group_vms.service;

import com.musa.stark_group_vms.dto.CreateMaintenanceRecordRequest;
import com.musa.stark_group_vms.dto.MaintenanceRecordResponse;
import com.musa.stark_group_vms.dto.PageResponse;
import com.musa.stark_group_vms.dto.UpdateMaintenanceRecordRequest;

public interface MaintenanceRecordService {

    MaintenanceRecordResponse createMaintenanceRecord(Long vehicleId, CreateMaintenanceRecordRequest request);

    PageResponse<MaintenanceRecordResponse> getVehicleMaintenanceHistory(
            Long vehicleId,
            int page,
            int size,
            String sortBy,
            String direction
    );

    MaintenanceRecordResponse getMaintenanceRecordById(Long recordId);

    MaintenanceRecordResponse updateMaintenanceRecord(Long recordId, UpdateMaintenanceRecordRequest request);

    void deleteMaintenanceRecord(Long recordId);
}
