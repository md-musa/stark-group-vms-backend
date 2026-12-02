package com.musa.stark_group_vms.mapper;

import com.musa.stark_group_vms.dto.CreateDriverRequest;
import com.musa.stark_group_vms.dto.DriverResponse;
import com.musa.stark_group_vms.dto.UpdateDriverRequest;
import com.musa.stark_group_vms.entity.Driver;
import com.musa.stark_group_vms.enums.DriverStatus;
import org.springframework.stereotype.Component;

@Component
public class DriverMapper {

    public Driver toEntity(CreateDriverRequest request, String licenseNumber, String email) {
        return Driver.builder()
                .name(request.name().trim())
                .phone(request.phone().trim())
                .email(email)
                .licenseNumber(licenseNumber)
                .licenseExpiryDate(request.licenseExpiryDate())
                .address(normalizeOptionalText(request.address()))
                .status(DriverStatus.ACTIVE)
                .build();
    }

    public void updateEntity(Driver driver, UpdateDriverRequest request, String licenseNumber, String email) {
        driver.setName(request.name().trim());
        driver.setPhone(request.phone().trim());
        driver.setEmail(email);
        driver.setLicenseNumber(licenseNumber);
        driver.setLicenseExpiryDate(request.licenseExpiryDate());
        driver.setAddress(normalizeOptionalText(request.address()));
        if (request.status() != null) {
            driver.setStatus(request.status());
        }
    }

    public DriverResponse toResponse(Driver driver) {
        return new DriverResponse(
                driver.getId(),
                driver.getName(),
                driver.getPhone(),
                driver.getEmail(),
                driver.getLicenseNumber(),
                driver.getLicenseExpiryDate(),
                driver.getAddress(),
                driver.getStatus(),
                driver.getCreatedAt(),
                driver.getUpdatedAt()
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
