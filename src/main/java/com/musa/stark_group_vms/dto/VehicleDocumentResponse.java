package com.musa.stark_group_vms.dto;

import com.musa.stark_group_vms.enums.DocumentType;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record VehicleDocumentResponse(
        Long id,
        Long vehicleId,
        DocumentType documentType,
        String fileName,
        LocalDate issueDate,
        LocalDate expiryDate,
        LocalDateTime uploadedAt
) {
}
