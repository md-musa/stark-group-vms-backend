package com.musa.stark_group_vms.service.impl;

import com.musa.stark_group_vms.dto.CreateMaintenanceRecordRequest;
import com.musa.stark_group_vms.dto.MaintenanceRecordResponse;
import com.musa.stark_group_vms.dto.PageResponse;
import com.musa.stark_group_vms.dto.UpdateMaintenanceRecordRequest;
import com.musa.stark_group_vms.entity.MaintenanceRecord;
import com.musa.stark_group_vms.entity.Vehicle;
import com.musa.stark_group_vms.exception.InvalidOperationException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import com.musa.stark_group_vms.mapper.MaintenanceRecordMapper;
import com.musa.stark_group_vms.repository.MaintenanceRecordRepository;
import com.musa.stark_group_vms.repository.VehicleRepository;
import com.musa.stark_group_vms.service.MaintenanceRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class MaintenanceRecordServiceImpl implements MaintenanceRecordService {

    private static final Map<String, String> ALLOWED_SORT_FIELDS = Map.ofEntries(
            Map.entry("id", "id"),
            Map.entry("maintenancetype", "maintenanceType"),
            Map.entry("maintenance_type", "maintenanceType"),
            Map.entry("maintenancedate", "maintenanceDate"),
            Map.entry("maintenance_date", "maintenanceDate"),
            Map.entry("cost", "cost"),
            Map.entry("workshop", "workshop"),
            Map.entry("vendor", "vendor"),
            Map.entry("createdat", "createdAt"),
            Map.entry("created_at", "createdAt")
    );

    private final MaintenanceRecordRepository maintenanceRecordRepository;
    private final VehicleRepository vehicleRepository;
    private final MaintenanceRecordMapper maintenanceRecordMapper;

    @Override
    @Transactional
    public MaintenanceRecordResponse createMaintenanceRecord(Long vehicleId, CreateMaintenanceRecordRequest request) {
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + vehicleId));

        MaintenanceRecord record = maintenanceRecordMapper.toEntity(request, vehicle);
        return maintenanceRecordMapper.toResponse(maintenanceRecordRepository.save(record));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MaintenanceRecordResponse> getVehicleMaintenanceHistory(
            Long vehicleId,
            int page,
            int size,
            String sortBy,
            String direction
    ) {
        if (!vehicleRepository.existsById(vehicleId)) {
            throw new ResourceNotFoundException("Vehicle not found with id: " + vehicleId);
        }

        validatePagination(page, size);
        String resolvedSortBy = resolveSortField(sortBy);
        Sort.Direction sortDirection = resolveSortDirection(direction);

        Sort sort = resolvedSortBy.equals("id")
                ? Sort.by(sortDirection, "id")
                : Sort.by(sortDirection, resolvedSortBy).and(Sort.by(sortDirection, "id"));

        Pageable pageable = PageRequest.of(page, size, sort);
        Page<MaintenanceRecord> recordPage = maintenanceRecordRepository.findByVehicleId(vehicleId, pageable);

        return PageResponse.from(recordPage.map(maintenanceRecordMapper::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public MaintenanceRecordResponse getMaintenanceRecordById(Long recordId) {
        MaintenanceRecord record = maintenanceRecordRepository.findWithVehicleById(recordId)
                .orElseThrow(() -> new ResourceNotFoundException("Maintenance record not found with id: " + recordId));
        return maintenanceRecordMapper.toResponse(record);
    }

    @Override
    @Transactional
    public MaintenanceRecordResponse updateMaintenanceRecord(Long recordId, UpdateMaintenanceRecordRequest request) {
        MaintenanceRecord record = maintenanceRecordRepository.findWithVehicleById(recordId)
                .orElseThrow(() -> new ResourceNotFoundException("Maintenance record not found with id: " + recordId));

        maintenanceRecordMapper.updateEntity(record, request);
        return maintenanceRecordMapper.toResponse(maintenanceRecordRepository.save(record));
    }

    @Override
    @Transactional
    public void deleteMaintenanceRecord(Long recordId) {
        MaintenanceRecord record = maintenanceRecordRepository.findById(recordId)
                .orElseThrow(() -> new ResourceNotFoundException("Maintenance record not found with id: " + recordId));
        maintenanceRecordRepository.delete(record);
    }

    private void validatePagination(int page, int size) {
        if (page < 0) {
            throw new InvalidOperationException("Page number must not be less than zero.");
        }
        if (size < 1) {
            throw new InvalidOperationException("Page size must be at least 1.");
        }
        if (size > 100) {
            throw new InvalidOperationException("Page size must not exceed 100.");
        }
    }

    private String resolveSortField(String sortBy) {
        if (sortBy == null || sortBy.trim().isEmpty()) {
            return "maintenanceDate";
        }
        String normalized = sortBy.trim().toLowerCase();
        String resolved = ALLOWED_SORT_FIELDS.get(normalized);
        if (resolved == null) {
            throw new InvalidOperationException("Invalid sortBy field: '" + sortBy + "'. Allowed fields are: "
                    + "id, maintenanceType, maintenanceDate, cost, workshop, vendor, createdAt.");
        }
        return resolved;
    }

    private Sort.Direction resolveSortDirection(String direction) {
        if (direction == null || direction.trim().isEmpty()) {
            return Sort.Direction.DESC;
        }
        String trimmed = direction.trim();
        if (trimmed.equalsIgnoreCase("ASC")) {
            return Sort.Direction.ASC;
        } else if (trimmed.equalsIgnoreCase("DESC")) {
            return Sort.Direction.DESC;
        } else {
            throw new InvalidOperationException("Invalid sort direction: '" + direction + "'. Allowed values are: ASC, DESC.");
        }
    }
}
