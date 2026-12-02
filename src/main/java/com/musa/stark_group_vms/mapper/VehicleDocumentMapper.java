package com.musa.stark_group_vms.mapper;

import com.musa.stark_group_vms.dto.VehicleDocumentResponse;
import com.musa.stark_group_vms.entity.VehicleDocument;
import org.springframework.stereotype.Component;

@Component
public class VehicleDocumentMapper {

    public VehicleDocumentResponse toResponse(VehicleDocument document) {
        return new VehicleDocumentResponse(
                document.getId(),
                document.getVehicle().getId(),
                document.getDocumentType(),
                document.getFileName(),
                document.getIssueDate(),
                document.getExpiryDate(),
                document.getUploadedAt()
        );
    }
}
