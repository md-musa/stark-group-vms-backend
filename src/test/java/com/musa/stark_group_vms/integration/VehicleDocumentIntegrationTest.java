package com.musa.stark_group_vms.integration;

import com.musa.stark_group_vms.dto.DocumentDownloadResult;
import com.musa.stark_group_vms.dto.VehicleDocumentResponse;
import com.musa.stark_group_vms.entity.Vehicle;
import com.musa.stark_group_vms.entity.VehicleDocument;
import com.musa.stark_group_vms.enums.DocumentType;
import com.musa.stark_group_vms.enums.FuelType;
import com.musa.stark_group_vms.enums.VehicleStatus;
import com.musa.stark_group_vms.enums.VehicleType;
import com.musa.stark_group_vms.exception.FileSizeExceededException;
import com.musa.stark_group_vms.exception.FileStorageException;
import com.musa.stark_group_vms.exception.InvalidOperationException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import com.musa.stark_group_vms.repository.VehicleDocumentRepository;
import com.musa.stark_group_vms.repository.VehicleRepository;
import com.musa.stark_group_vms.service.VehicleDocumentService;
import com.musa.stark_group_vms.storage.DocumentStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
class VehicleDocumentIntegrationTest {

    @DynamicPropertySource
    static void registerStorageProperties(DynamicPropertyRegistry registry) {
        registry.add("app.storage.max-file-size", () -> "1MB");
    }

    @MockitoBean
    private DocumentStorageService documentStorageService;

    @Autowired
    private VehicleDocumentService vehicleDocumentService;

    @Autowired
    private VehicleDocumentRepository vehicleDocumentRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        vehicleDocumentRepository.deleteAll();
        vehicleRepository.deleteAll();

        vehicle = vehicleRepository.save(Vehicle.builder()
                .vehicleNumber("dhaka-metro-ga-77-8899")
                .vehicleType(VehicleType.SUV)
                .brand("Toyota")
                .model("Prado")
                .manufacturingYear(2022)
                .fuelType(FuelType.DIESEL)
                .status(VehicleStatus.ACTIVE)
                .build());
    }

    @Test
    void uploadListRetrieveDownloadAndDeleteDocument_EndToEndSuccess() throws IOException {
        byte[] content = "%PDF-1.4 test document bytes".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file", "bluebook.pdf", "application/pdf", content
        );
        String publicId = "fleetora/documents/vehicle-" + vehicle.getId() + "/bluebook-uuid.pdf";

        when(documentStorageService.store(any(), eq(vehicle.getId()), eq("pdf")))
                .thenReturn(new DocumentStorageService.StoredDocument(publicId, "raw"));
        when(documentStorageService.loadAsResource(publicId, "raw", "bluebook.pdf"))
                .thenReturn(new ByteArrayResource(content));
        doNothing().when(documentStorageService).deleteIfExists(publicId, "raw");

        VehicleDocumentResponse uploaded = vehicleDocumentService.uploadDocument(
                vehicle.getId(),
                DocumentType.REGISTRATION,
                LocalDate.of(2026, 1, 15),
                LocalDate.of(2028, 1, 15),
                file
        );

        assertThat(uploaded.id()).isNotNull();
        assertThat(uploaded.vehicleId()).isEqualTo(vehicle.getId());
        assertThat(uploaded.documentType()).isEqualTo(DocumentType.REGISTRATION);
        assertThat(uploaded.fileName()).isEqualTo("bluebook.pdf");

        VehicleDocument persisted = vehicleDocumentRepository.findById(uploaded.id()).orElseThrow();
        assertThat(persisted.getFilePath()).isEqualTo(publicId);
        assertThat(persisted.getResourceType()).isEqualTo("raw");

        List<VehicleDocumentResponse> list = vehicleDocumentService.getVehicleDocuments(vehicle.getId());
        assertThat(list).hasSize(1);
        assertThat(list.getFirst().id()).isEqualTo(uploaded.id());

        VehicleDocumentResponse metadata = vehicleDocumentService.getDocumentById(uploaded.id());
        assertThat(metadata.fileName()).isEqualTo("bluebook.pdf");
        assertThat(metadata.expiryDate()).isEqualTo(LocalDate.of(2028, 1, 15));

        DocumentDownloadResult download = vehicleDocumentService.downloadDocument(uploaded.id());
        assertThat(download.mediaType()).isEqualTo(MediaType.APPLICATION_PDF);
        assertThat(download.fileName()).isEqualTo("bluebook.pdf");
        assertThat(download.resource().getContentAsByteArray()).isEqualTo(content);

        vehicleDocumentService.deleteDocument(uploaded.id());

        assertThat(vehicleDocumentRepository.existsById(uploaded.id())).isFalse();
        verify(documentStorageService).deleteIfExists(publicId, "raw");
    }

    @Test
    void uploadDocument_NonExistentVehicle_Throws404() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "policy.pdf", "application/pdf", "pdf".getBytes(StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> vehicleDocumentService.uploadDocument(
                999999L, DocumentType.INSURANCE, null, null, file
        )).isInstanceOf(ResourceNotFoundException.class);

        verify(documentStorageService, never()).store(any(), any(), any());
    }

    @Test
    void uploadDocument_StorageFailure_LeavesNoDatabaseRecord() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "policy.pdf", "application/pdf", "pdf".getBytes(StandardCharsets.UTF_8)
        );
        when(documentStorageService.store(any(), eq(vehicle.getId()), eq("pdf")))
                .thenThrow(new FileStorageException("Cloudinary upload failed."));

        assertThatThrownBy(() -> vehicleDocumentService.uploadDocument(
                vehicle.getId(), DocumentType.INSURANCE, null, null, file
        )).isInstanceOf(FileStorageException.class);

        assertThat(vehicleDocumentRepository.findByVehicleId(vehicle.getId())).isEmpty();
    }

    @Test
    void uploadDocument_UnsupportedTypeAndOversized_ThrowsValidationExceptions() {
        MockMultipartFile exeFile = new MockMultipartFile(
                "file", "run.exe", "application/octet-stream", "bin".getBytes(StandardCharsets.UTF_8)
        );
        assertThatThrownBy(() -> vehicleDocumentService.uploadDocument(
                vehicle.getId(), DocumentType.OTHER, null, null, exeFile
        )).isInstanceOf(InvalidOperationException.class);

        MockMultipartFile largePdf = new MockMultipartFile(
                "file", "huge.pdf", "application/pdf", new byte[1024 * 1024 + 10]
        );
        assertThatThrownBy(() -> vehicleDocumentService.uploadDocument(
                vehicle.getId(), DocumentType.INSURANCE, null, null, largePdf
        )).isInstanceOf(FileSizeExceededException.class);
    }

    @Test
    void missingDocumentAndMissingStoredFile_HandledSafely() {
        assertThatThrownBy(() -> vehicleDocumentService.getDocumentById(999999L))
                .isInstanceOf(ResourceNotFoundException.class);

        MockMultipartFile file = new MockMultipartFile(
                "file", "fitness.png", "image/png", "png-data".getBytes(StandardCharsets.UTF_8)
        );
        String publicId = "fleetora/documents/vehicle-" + vehicle.getId() + "/fitness-uuid";
        when(documentStorageService.store(any(), eq(vehicle.getId()), eq("png")))
                .thenReturn(new DocumentStorageService.StoredDocument(publicId, "image"));
        when(documentStorageService.loadAsResource(publicId, "image", "fitness.png"))
                .thenThrow(new ResourceNotFoundException("Document file not found."));

        VehicleDocumentResponse uploaded = vehicleDocumentService.uploadDocument(
                vehicle.getId(), DocumentType.FITNESS_CERTIFICATE, null, null, file
        );

        assertThatThrownBy(() -> vehicleDocumentService.downloadDocument(uploaded.id()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Document file not found");

        doThrow(new FileStorageException("Cloudinary delete failed."))
                .when(documentStorageService).deleteIfExists(publicId, "image");
        assertThatThrownBy(() -> vehicleDocumentService.deleteDocument(uploaded.id()))
                .isInstanceOf(FileStorageException.class);
        assertThat(vehicleDocumentRepository.existsById(uploaded.id())).isTrue();

        doNothing().when(documentStorageService).deleteIfExists(publicId, "image");
        vehicleDocumentService.deleteDocument(uploaded.id());
        assertThat(vehicleDocumentRepository.existsById(uploaded.id())).isFalse();
    }
}
