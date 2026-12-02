package com.musa.stark_group_vms.dto;

import com.musa.stark_group_vms.enums.DriverStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdateDriverRequest(

        @NotBlank(message = "Driver name must not be blank")
        @Size(max = 100, message = "Driver name must not exceed 100 characters")
        String name,

        @NotBlank(message = "Phone must not be blank")
        @Size(max = 20, message = "Phone must not exceed 20 characters")
        @Pattern(regexp = "^\\s*$|^(?=.*\\d)[0-9+\\-() ]+$", message = "Phone must contain only valid phone number characters")
        String phone,

        @Email(message = "Email must be a valid email address")
        @Size(max = 150, message = "Email must not exceed 150 characters")
        String email,

        @NotBlank(message = "License number must not be blank")
        @Size(max = 50, message = "License number must not exceed 50 characters")
        String licenseNumber,

        LocalDate licenseExpiryDate,

        @Size(max = 255, message = "Address must not exceed 255 characters")
        String address,

        DriverStatus status
) {
}
