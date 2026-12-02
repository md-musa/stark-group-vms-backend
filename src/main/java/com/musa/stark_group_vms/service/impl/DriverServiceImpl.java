package com.musa.stark_group_vms.service.impl;

import com.musa.stark_group_vms.dto.CreateDriverRequest;
import com.musa.stark_group_vms.dto.DriverResponse;
import com.musa.stark_group_vms.dto.PageResponse;
import com.musa.stark_group_vms.dto.UpdateDriverRequest;
import com.musa.stark_group_vms.entity.Driver;
import com.musa.stark_group_vms.enums.DriverStatus;
import com.musa.stark_group_vms.exception.DriverInUseException;
import com.musa.stark_group_vms.exception.DuplicateResourceException;
import com.musa.stark_group_vms.exception.InvalidOperationException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import com.musa.stark_group_vms.mapper.DriverMapper;
import com.musa.stark_group_vms.repository.DriverRepository;
import com.musa.stark_group_vms.repository.VehicleRepository;
import com.musa.stark_group_vms.service.DriverService;
import com.musa.stark_group_vms.specification.DriverSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class DriverServiceImpl implements DriverService {

    private static final Map<String, String> ALLOWED_SORT_FIELDS = Map.ofEntries(
            Map.entry("id", "id"),
            Map.entry("name", "name"),
            Map.entry("phone", "phone"),
            Map.entry("email", "email"),
            Map.entry("licensenumber", "licenseNumber"),
            Map.entry("license_number", "licenseNumber"),
            Map.entry("licenseexpirydate", "licenseExpiryDate"),
            Map.entry("license_expiry_date", "licenseExpiryDate"),
            Map.entry("address", "address"),
            Map.entry("status", "status"),
            Map.entry("createdat", "createdAt"),
            Map.entry("created_at", "createdAt"),
            Map.entry("updatedat", "updatedAt"),
            Map.entry("updated_at", "updatedAt")
    );

    private final DriverRepository driverRepository;
    private final VehicleRepository vehicleRepository;
    private final DriverMapper driverMapper;

    @Override
    @Transactional
    public DriverResponse createDriver(CreateDriverRequest request) {
        String normalizedLicenseNumber = normalizeLicenseNumber(request.licenseNumber());
        String normalizedEmail = normalizeEmail(request.email());

        if (driverRepository.existsByLicenseNumber(normalizedLicenseNumber)) {
            throw new DuplicateResourceException("A driver with this license number already exists.");
        }
        if (normalizedEmail != null && driverRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateResourceException("A driver with this email already exists.");
        }

        Driver driver = driverMapper.toEntity(request, normalizedLicenseNumber, normalizedEmail);
        return driverMapper.toResponse(driverRepository.save(driver));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<DriverResponse> getDrivers(
            String search,
            DriverStatus status,
            int page,
            int size,
            String sortBy,
            String direction
    ) {
        validatePagination(page, size);
        String resolvedSortBy = resolveSortField(sortBy);
        Sort.Direction sortDirection = resolveSortDirection(direction);

        Pageable pageable = PageRequest.of(page, size, Sort.by(sortDirection, resolvedSortBy));
        Specification<Driver> spec = DriverSpecification.withFilters(search, status);

        Page<Driver> driverPage = driverRepository.findAll(spec, pageable);
        Page<DriverResponse> responsePage = driverPage.map(driverMapper::toResponse);

        return PageResponse.from(responsePage);
    }

    @Override
    @Transactional(readOnly = true)
    public DriverResponse getDriverById(Long id) {
        Driver driver = driverRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found with id: " + id));
        return driverMapper.toResponse(driver);
    }

    @Override
    @Transactional
    public DriverResponse updateDriver(Long id, UpdateDriverRequest request) {
        Driver driver = driverRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found with id: " + id));

        String normalizedLicenseNumber = normalizeLicenseNumber(request.licenseNumber());
        String normalizedEmail = normalizeEmail(request.email());

        if (driverRepository.existsByLicenseNumberAndIdNot(normalizedLicenseNumber, id)) {
            throw new DuplicateResourceException("A driver with this license number already exists.");
        }
        if (normalizedEmail != null && driverRepository.existsByEmailAndIdNot(normalizedEmail, id)) {
            throw new DuplicateResourceException("A driver with this email already exists.");
        }

        driverMapper.updateEntity(driver, request, normalizedLicenseNumber, normalizedEmail);
        return driverMapper.toResponse(driverRepository.save(driver));
    }

    @Override
    @Transactional
    public void deleteDriver(Long id) {
        Driver driver = driverRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found with id: " + id));

        if (vehicleRepository.existsByDriverId(id)) {
            throw new DriverInUseException("Cannot delete driver because the driver is currently assigned to a vehicle.");
        }

        driverRepository.delete(driver);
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
            return "createdAt";
        }
        String normalized = sortBy.trim().toLowerCase();
        String resolved = ALLOWED_SORT_FIELDS.get(normalized);
        if (resolved == null) {
            throw new InvalidOperationException("Invalid sortBy field: '" + sortBy + "'. Allowed fields are: "
                    + "id, name, phone, email, licenseNumber, licenseExpiryDate, address, status, createdAt, updatedAt.");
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

    private String normalizeLicenseNumber(String licenseNumber) {
        return licenseNumber.trim().toLowerCase();
    }

    private String normalizeEmail(String email) {
        if (email == null) {
            return null;
        }
        String trimmed = email.trim().toLowerCase();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
