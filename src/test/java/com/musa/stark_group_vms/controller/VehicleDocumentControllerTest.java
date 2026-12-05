package com.musa.stark_group_vms.controller;

import com.musa.stark_group_vms.config.CorsConfig;
import com.musa.stark_group_vms.config.SecurityConfig;
import com.musa.stark_group_vms.dto.DocumentDownloadResult;
import com.musa.stark_group_vms.dto.VehicleDocumentResponse;
import com.musa.stark_group_vms.enums.DocumentType;
import com.musa.stark_group_vms.exception.FileSizeExceededException;
import com.musa.stark_group_vms.exception.InvalidOperationException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import com.musa.stark_group_vms.security.JwtService;
import com.musa.stark_group_vms.service.VehicleDocumentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(VehicleDocumentController.class)
@Import({SecurityConfig.class, CorsConfig.class})
@WithMockUser(roles = "ADMIN")
class VehicleDocumentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private VehicleDocumentService vehicleDocumentService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void uploadDocument_ValidRequest_Returns201() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "registration.pdf", "application/pdf", "pdf-bytes".getBytes(StandardCharsets.UTF_8)
        );
        VehicleDocumentResponse response = new VehicleDocumentResponse(
                10L,
                1L,
                DocumentType.REGISTRATION,
                "registration.pdf",
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2027, 1, 1),
                LocalDateTime.now()
        );

        when(vehicleDocumentService.uploadDocument(
                eq(1L),
                eq(DocumentType.REGISTRATION),
                eq(LocalDate.of(2026, 1, 1)),
                eq(LocalDate.of(2027, 1, 1)),
                any()
        )).thenReturn(response);

        mockMvc.perform(multipart("/api/vehicles/1/documents")
                        .file(file)
                        .param("documentType", "REGISTRATION")
                        .param("issueDate", "2026-01-01")
                        .param("expiryDate", "2027-01-01"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10L))
                .andExpect(jsonPath("$.vehicleId").value(1L))
                .andExpect(jsonPath("$.documentType").value("REGISTRATION"))
                .andExpect(jsonPath("$.fileName").value("registration.pdf"));
    }

    @Test
    void uploadDocument_NonExistentVehicle_Returns404() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "insurance.pdf", "application/pdf", "pdf-bytes".getBytes(StandardCharsets.UTF_8)
        );

        when(vehicleDocumentService.uploadDocument(
                eq(999L), eq(DocumentType.INSURANCE), isNull(), isNull(), any()
        )).thenThrow(new ResourceNotFoundException("Vehicle not found with id: 999"));

        mockMvc.perform(multipart("/api/vehicles/999/documents")
                        .file(file)
                        .param("documentType", "INSURANCE"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Vehicle not found with id: 999"));
    }

    @Test
    void uploadDocument_MissingFilePart_Returns400() throws Exception {
        mockMvc.perform(multipart("/api/vehicles/1/documents")
                        .param("documentType", "INSURANCE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void uploadDocument_UnsupportedFileType_Returns400() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "script.exe", "application/octet-stream", "bad".getBytes(StandardCharsets.UTF_8)
        );

        when(vehicleDocumentService.uploadDocument(
                eq(1L), eq(DocumentType.OTHER), isNull(), isNull(), any()
        )).thenThrow(new InvalidOperationException("Unsupported file type 'exe'."));

        mockMvc.perform(multipart("/api/vehicles/1/documents")
                        .file(file)
                        .param("documentType", "OTHER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Unsupported file type 'exe'."));
    }

    @Test
    void uploadDocument_FileExceedsSizeLimit_Returns413() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "huge.pdf", "application/pdf", "big".getBytes(StandardCharsets.UTF_8)
        );

        when(vehicleDocumentService.uploadDocument(
                eq(1L), eq(DocumentType.TAX_TOKEN), isNull(), isNull(), any()
        )).thenThrow(new FileSizeExceededException("Uploaded file exceeds the maximum allowed size of 10 MB."));

        mockMvc.perform(multipart("/api/vehicles/1/documents")
                        .file(file)
                        .param("documentType", "TAX_TOKEN"))
                .andExpect(status().is(413))
                .andExpect(jsonPath("$.status").value(413));
    }

    @Test
    void getVehicleDocuments_Returns200List() throws Exception {
        VehicleDocumentResponse doc = new VehicleDocumentResponse(
                10L, 1L, DocumentType.FITNESS_CERTIFICATE, "fitness.png",
                LocalDate.of(2026, 2, 1), LocalDate.of(2027, 2, 1), LocalDateTime.now()
        );

        when(vehicleDocumentService.getVehicleDocuments(1L)).thenReturn(List.of(doc));

        mockMvc.perform(get("/api/vehicles/1/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10L))
                .andExpect(jsonPath("$[0].documentType").value("FITNESS_CERTIFICATE"))
                .andExpect(jsonPath("$[0].fileName").value("fitness.png"));
    }

    @Test
    void getDocumentById_Existing_Returns200() throws Exception {
        VehicleDocumentResponse doc = new VehicleDocumentResponse(
                10L, 1L, DocumentType.INSURANCE, "policy.pdf",
                null, LocalDate.of(2027, 5, 1), LocalDateTime.now()
        );

        when(vehicleDocumentService.getDocumentById(10L)).thenReturn(doc);

        mockMvc.perform(get("/api/documents/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10L))
                .andExpect(jsonPath("$.documentType").value("INSURANCE"))
                .andExpect(jsonPath("$.fileName").value("policy.pdf"));
    }

    @Test
    void getDocumentById_Missing_Returns404() throws Exception {
        when(vehicleDocumentService.getDocumentById(999L))
                .thenThrow(new ResourceNotFoundException("Document not found with id: 999"));

        mockMvc.perform(get("/api/documents/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void downloadDocument_Existing_Returns200WithHeadersAndBytes() throws Exception {
        byte[] bytes = "pdf-content".getBytes(StandardCharsets.UTF_8);
        DocumentDownloadResult result = new DocumentDownloadResult(
                new ByteArrayResource(bytes), "registration.pdf", MediaType.APPLICATION_PDF
        );

        when(vehicleDocumentService.downloadDocument(10L)).thenReturn(result);

        mockMvc.perform(get("/api/documents/10/download"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("registration.pdf")))
                .andExpect(content().bytes(bytes));
    }

    @Test
    void deleteDocument_Existing_Returns204() throws Exception {
        doNothing().when(vehicleDocumentService).deleteDocument(10L);

        mockMvc.perform(delete("/api/documents/10"))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteDocument_Missing_Returns404() throws Exception {
        doThrow(new ResourceNotFoundException("Document not found with id: 999"))
                .when(vehicleDocumentService).deleteDocument(999L);

        mockMvc.perform(delete("/api/documents/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
