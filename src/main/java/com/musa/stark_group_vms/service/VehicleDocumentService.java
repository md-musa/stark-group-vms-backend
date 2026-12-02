package com.musa.stark_group_vms.service;

import com.musa.stark_group_vms.dto.DocumentDownloadResult;
import com.musa.stark_group_vms.dto.VehicleDocumentResponse;
import com.musa.stark_group_vms.enums.DocumentType;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

public interface VehicleDocumentService {

    VehicleDocumentResponse uploadDocument(
            Long vehicleId,
            DocumentType documentType,
            LocalDate issueDate,
            LocalDate expiryDate,
            MultipartFile file
    );

    List<VehicleDocumentResponse> getVehicleDocuments(Long vehicleId);

    VehicleDocumentResponse getDocumentById(Long documentId);

    DocumentDownloadResult downloadDocument(Long documentId);

    void deleteDocument(Long documentId);
}
