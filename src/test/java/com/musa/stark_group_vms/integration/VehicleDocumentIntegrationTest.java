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
import com.musa.stark_group_vms.exception.InvalidOperationException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import com.musa.stark_group_vms.repository.VehicleDocumentRepository;
import com.musa.stark_group_vms.repository.VehicleRepository;
import com.musa.stark_group_vms.service.VehicleDocumentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class VehicleDocumentIntegrationTest {

    @TempDir
    static Path tempDocumentsDir;

    @DynamicPropertySource
    static void registerStorageProperties(DynamicPropertyRegistry registry) {
        registry.add("app.storage.documents-dir", () -> tempDocumentsDir.toAbsolutePath().toString());
        registry.add("app.storage.max-file-size", () -> "1MB");
    }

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
                .status(VehicleStatus.AVAILABLE)
                .build());
    }

    @Test
    void uploadListRetrieveDownloadAndDeleteDocument_EndToEndSuccess() throws IOException {
        byte[] content = "%PDF-1.4 test document bytes".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file", "bluebook.pdf", "application/pdf", content
        );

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
        Path storedFilePath = tempDocumentsDir.resolve(persisted.getFilePath()).normalize();
        assertThat(Files.exists(storedFilePath)).isTrue();
        assertThat(Files.readAllBytes(storedFilePath)).isEqualTo(content);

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
        assertThat(Files.exists(storedFilePath)).isFalse();
    }

    @Test
    void uploadDocument_NonExistentVehicle_Throws404() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "policy.pdf", "application/pdf", "pdf".getBytes(StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> vehicleDocumentService.uploadDocument(
                999999L, DocumentType.INSURANCE, null, null, file
        )).isInstanceOf(ResourceNotFoundException.class);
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
    void missingDocumentAndMissingStoredFile_HandledSafely() throws IOException {
        assertThatThrownBy(() -> vehicleDocumentService.getDocumentById(999999L))
                .isInstanceOf(ResourceNotFoundException.class);

        MockMultipartFile file = new MockMultipartFile(
                "file", "fitness.png", "image/png", "png-data".getBytes(StandardCharsets.UTF_8)
        );
        VehicleDocumentResponse uploaded = vehicleDocumentService.uploadDocument(
                vehicle.getId(), DocumentType.FITNESS_CERTIFICATE, null, null, file
        );
        VehicleDocument persisted = vehicleDocumentRepository.findById(uploaded.id()).orElseThrow();
        Path storedFilePath = tempDocumentsDir.resolve(persisted.getFilePath()).normalize();
        Files.deleteIfExists(storedFilePath);

        assertThatThrownBy(() -> vehicleDocumentService.downloadDocument(uploaded.id()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Document file not found");

        vehicleDocumentService.deleteDocument(uploaded.id());
        assertThat(vehicleDocumentRepository.existsById(uploaded.id())).isFalse();
    }
}
