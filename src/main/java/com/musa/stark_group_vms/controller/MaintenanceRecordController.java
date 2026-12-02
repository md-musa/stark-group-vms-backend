package com.musa.stark_group_vms.controller;

import com.musa.stark_group_vms.dto.CreateMaintenanceRecordRequest;
import com.musa.stark_group_vms.dto.MaintenanceRecordResponse;
import com.musa.stark_group_vms.dto.PageResponse;
import com.musa.stark_group_vms.dto.UpdateMaintenanceRecordRequest;
import com.musa.stark_group_vms.service.MaintenanceRecordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MaintenanceRecordController {

    private final MaintenanceRecordService maintenanceRecordService;

    @PostMapping("/vehicles/{vehicleId}/maintenance")
    public ResponseEntity<MaintenanceRecordResponse> createMaintenanceRecord(
            @PathVariable Long vehicleId,
            @Valid @RequestBody CreateMaintenanceRecordRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(maintenanceRecordService.createMaintenanceRecord(vehicleId, request));
    }

    @GetMapping("/vehicles/{vehicleId}/maintenance")
    public ResponseEntity<PageResponse<MaintenanceRecordResponse>> getVehicleMaintenanceHistory(
            @PathVariable Long vehicleId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "maintenanceDate") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction
    ) {
        return ResponseEntity.ok(
                maintenanceRecordService.getVehicleMaintenanceHistory(vehicleId, page, size, sortBy, direction)
        );
    }

    @GetMapping("/maintenance/{recordId}")
    public ResponseEntity<MaintenanceRecordResponse> getMaintenanceRecordById(@PathVariable Long recordId) {
        return ResponseEntity.ok(maintenanceRecordService.getMaintenanceRecordById(recordId));
    }

    @PutMapping("/maintenance/{recordId}")
    public ResponseEntity<MaintenanceRecordResponse> updateMaintenanceRecord(
            @PathVariable Long recordId,
            @Valid @RequestBody UpdateMaintenanceRecordRequest request
    ) {
        return ResponseEntity.ok(maintenanceRecordService.updateMaintenanceRecord(recordId, request));
    }

    @DeleteMapping("/maintenance/{recordId}")
    public ResponseEntity<Void> deleteMaintenanceRecord(@PathVariable Long recordId) {
        maintenanceRecordService.deleteMaintenanceRecord(recordId);
        return ResponseEntity.noContent().build();
    }
}
