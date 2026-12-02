package com.musa.stark_group_vms.controller;

import com.musa.stark_group_vms.dto.DocumentDownloadResult;
import com.musa.stark_group_vms.dto.VehicleDocumentResponse;
import com.musa.stark_group_vms.enums.DocumentType;
import com.musa.stark_group_vms.service.VehicleDocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class VehicleDocumentController {

    private final VehicleDocumentService vehicleDocumentService;

    @PostMapping(value = "/vehicles/{vehicleId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<VehicleDocumentResponse> uploadDocument(
            @PathVariable Long vehicleId,
            @RequestParam("documentType") DocumentType documentType,
            @RequestParam(value = "issueDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate issueDate,
            @RequestParam(value = "expiryDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expiryDate,
            @RequestParam("file") MultipartFile file
    ) {
        VehicleDocumentResponse response = vehicleDocumentService.uploadDocument(
                vehicleId, documentType, issueDate, expiryDate, file
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/vehicles/{vehicleId}/documents")
    public ResponseEntity<List<VehicleDocumentResponse>> getVehicleDocuments(@PathVariable Long vehicleId) {
        return ResponseEntity.ok(vehicleDocumentService.getVehicleDocuments(vehicleId));
    }

    @GetMapping("/documents/{documentId}")
    public ResponseEntity<VehicleDocumentResponse> getDocumentById(@PathVariable Long documentId) {
        return ResponseEntity.ok(vehicleDocumentService.getDocumentById(documentId));
    }

    @GetMapping("/documents/{documentId}/download")
    public ResponseEntity<Resource> downloadDocument(@PathVariable Long documentId) {
        DocumentDownloadResult download = vehicleDocumentService.downloadDocument(documentId);
        ContentDisposition contentDisposition = ContentDisposition.attachment()
                .filename(download.fileName(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(download.mediaType())
                .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition.toString())
                .body(download.resource());
    }

    @DeleteMapping("/documents/{documentId}")
    public ResponseEntity<Void> deleteDocument(@PathVariable Long documentId) {
        vehicleDocumentService.deleteDocument(documentId);
        return ResponseEntity.noContent().build();
    }
}
