package com.musa.stark_group_vms.service;

import com.musa.stark_group_vms.dto.DocumentDownloadResult;
import com.musa.stark_group_vms.dto.VehicleDocumentResponse;
import com.musa.stark_group_vms.entity.Vehicle;
import com.musa.stark_group_vms.entity.VehicleDocument;
import com.musa.stark_group_vms.enums.DocumentType;
import com.musa.stark_group_vms.exception.FileSizeExceededException;
import com.musa.stark_group_vms.exception.InvalidOperationException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import com.musa.stark_group_vms.mapper.VehicleDocumentMapper;
import com.musa.stark_group_vms.repository.VehicleDocumentRepository;
import com.musa.stark_group_vms.repository.VehicleRepository;
import com.musa.stark_group_vms.service.impl.VehicleDocumentServiceImpl;
import com.musa.stark_group_vms.storage.DocumentStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehicleDocumentServiceImplTest {

    @Mock
    private VehicleRepository vehicleRepository;

    @Mock
    private VehicleDocumentRepository vehicleDocumentRepository;

    @Mock
    private DocumentStorageService documentStorageService;

    private VehicleDocumentMapper vehicleDocumentMapper;
    private VehicleDocumentServiceImpl vehicleDocumentService;

    private Vehicle sampleVehicle;

    @BeforeEach
    void setUp() {
        vehicleDocumentMapper = new VehicleDocumentMapper();
        vehicleDocumentService = new VehicleDocumentServiceImpl(
                vehicleRepository,
                vehicleDocumentRepository,
                vehicleDocumentMapper,
                documentStorageService,
                DataSize.ofMegabytes(1)
        );

        sampleVehicle = Vehicle.builder()
                .id(1L)
                .vehicleNumber("dhaka-metro-ga-11-2345")
                .build();
    }

    @Test
    void uploadDocument_ValidPdf_SavesMetadataAndReturnsResponse() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "C:\\fakepath\\registration.pdf", "application/pdf",
                "sample-pdf".getBytes(StandardCharsets.UTF_8)
        );
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(sampleVehicle));
        when(documentStorageService.store(file, 1L, "pdf"))
                .thenReturn(new DocumentStorageService.StoredDocument("fleetora/documents/vehicle-1/uuid.pdf", "raw"));
        when(vehicleDocumentRepository.save(any(VehicleDocument.class))).thenAnswer(inv -> {
            VehicleDocument doc = inv.getArgument(0);
            doc.setId(10L);
            doc.setUploadedAt(LocalDateTime.now());
            return doc;
        });

        VehicleDocumentResponse response = vehicleDocumentService.uploadDocument(
                1L, DocumentType.REGISTRATION, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1), file
        );

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.vehicleId()).isEqualTo(1L);
        assertThat(response.fileName()).isEqualTo("registration.pdf");
        assertThat(response.documentType()).isEqualTo(DocumentType.REGISTRATION);
    }

    @Test
    void uploadDocument_NonExistentVehicle_Throws404AndDoesNotStoreFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "doc.pdf", "application/pdf", "data".getBytes(StandardCharsets.UTF_8)
        );
        when(vehicleRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> vehicleDocumentService.uploadDocument(
                999L, DocumentType.INSURANCE, null, null, file
        )).isInstanceOf(ResourceNotFoundException.class);

        verify(documentStorageService, never()).store(any(), any(), any());
    }

    @Test
    void uploadDocument_UnsupportedExtension_ThrowsInvalidOperationException() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "malware.exe", "application/octet-stream", "data".getBytes(StandardCharsets.UTF_8)
        );
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(sampleVehicle));

        assertThatThrownBy(() -> vehicleDocumentService.uploadDocument(
                1L, DocumentType.OTHER, null, null, file
        )).isInstanceOf(InvalidOperationException.class)
                .hasMessageContaining("Unsupported file type");
    }

    @Test
    void uploadDocument_MismatchedMimeType_ThrowsInvalidOperationException() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "fake.pdf", "text/plain", "not-a-pdf".getBytes(StandardCharsets.UTF_8)
        );
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(sampleVehicle));

        assertThatThrownBy(() -> vehicleDocumentService.uploadDocument(
                1L, DocumentType.REGISTRATION, null, null, file
        )).isInstanceOf(InvalidOperationException.class)
                .hasMessageContaining("content type");
    }

    @Test
    void uploadDocument_PathTraversalInFilename_ThrowsInvalidOperationException() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "../../evil.pdf", "application/pdf", "data".getBytes(StandardCharsets.UTF_8)
        );
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(sampleVehicle));

        assertThatThrownBy(() -> vehicleDocumentService.uploadDocument(
                1L, DocumentType.REGISTRATION, null, null, file
        )).isInstanceOf(InvalidOperationException.class)
                .hasMessageContaining("unsafe path characters");
    }

    @Test
    void uploadDocument_ExceedsMaxSize_ThrowsFileSizeExceededException() {
        byte[] oversized = new byte[1024 * 1024 + 1];
        MockMultipartFile file = new MockMultipartFile(
                "file", "large.pdf", "application/pdf", oversized
        );
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(sampleVehicle));

        assertThatThrownBy(() -> vehicleDocumentService.uploadDocument(
                1L, DocumentType.INSURANCE, null, null, file
        )).isInstanceOf(FileSizeExceededException.class)
                .hasMessageContaining("maximum allowed size");
    }

    @Test
    void uploadDocument_DbSaveFails_DeletesStoredFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "insurance.png", "image/png", "png-bytes".getBytes(StandardCharsets.UTF_8)
        );
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(sampleVehicle));
        when(documentStorageService.store(file, 1L, "png"))
                .thenReturn(new DocumentStorageService.StoredDocument("fleetora/documents/vehicle-1/uuid", "image"));
        when(vehicleDocumentRepository.save(any(VehicleDocument.class)))
                .thenThrow(new DataIntegrityViolationException("db error"));

        assertThatThrownBy(() -> vehicleDocumentService.uploadDocument(
                1L, DocumentType.INSURANCE, null, null, file
        )).isInstanceOf(DataIntegrityViolationException.class);

        verify(documentStorageService).deleteIfExists("fleetora/documents/vehicle-1/uuid", "image");
    }

    @Test
    void getVehicleDocuments_ExistingVehicle_ReturnsList() {
        VehicleDocument doc = VehicleDocument.builder()
                .id(5L)
                .vehicle(sampleVehicle)
                .documentType(DocumentType.TAX_TOKEN)
                .fileName("tax.pdf")
                .filePath("vehicle-1/tax.pdf")
                .uploadedAt(LocalDateTime.now())
                .build();

        when(vehicleRepository.existsById(1L)).thenReturn(true);
        when(vehicleDocumentRepository.findByVehicleIdOrderByUploadedAtDesc(1L)).thenReturn(List.of(doc));

        List<VehicleDocumentResponse> results = vehicleDocumentService.getVehicleDocuments(1L);

        assertThat(results).hasSize(1);
        assertThat(results.getFirst().fileName()).isEqualTo("tax.pdf");
    }

    @Test
    void downloadDocument_Existing_ReturnsResourceAndMediaType() {
        VehicleDocument doc = VehicleDocument.builder()
                .id(5L)
                .vehicle(sampleVehicle)
                .documentType(DocumentType.INSURANCE)
                .fileName("policy.jpg")
                .filePath("fleetora/documents/vehicle-1/uuid")
                .resourceType("image")
                .uploadedAt(LocalDateTime.now())
                .build();

        when(vehicleDocumentRepository.findById(5L)).thenReturn(Optional.of(doc));
        when(documentStorageService.loadAsResource("fleetora/documents/vehicle-1/uuid", "image", "policy.jpg"))
                .thenReturn(new ByteArrayResource("img".getBytes(StandardCharsets.UTF_8)));

        DocumentDownloadResult download = vehicleDocumentService.downloadDocument(5L);

        assertThat(download.fileName()).isEqualTo("policy.jpg");
        assertThat(download.mediaType()).isEqualTo(MediaType.IMAGE_JPEG);
    }

    @Test
    void deleteDocument_Existing_DeletesMetadataAndFile() {
        VehicleDocument doc = VehicleDocument.builder()
                .id(5L)
                .vehicle(sampleVehicle)
                .documentType(DocumentType.OTHER)
                .fileName("note.pdf")
                .filePath("fleetora/documents/vehicle-1/note.pdf")
                .resourceType("raw")
                .uploadedAt(LocalDateTime.now())
                .build();

        when(vehicleDocumentRepository.findById(5L)).thenReturn(Optional.of(doc));

        vehicleDocumentService.deleteDocument(5L);

        verify(vehicleDocumentRepository).delete(eq(doc));
        verify(vehicleDocumentRepository).flush();
        verify(documentStorageService).deleteIfExists("fleetora/documents/vehicle-1/note.pdf", "raw");
    }
}
