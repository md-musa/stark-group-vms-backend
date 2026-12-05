package com.musa.stark_group_vms.storage;

import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import com.sun.net.httpserver.HttpServer;
import com.musa.stark_group_vms.exception.FileStorageException;
import com.musa.stark_group_vms.exception.InvalidOperationException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CloudinaryDocumentStorageServiceTest {

    @Mock
    private Cloudinary cloudinary;

    @Mock
    private Uploader uploader;

    @Mock
    private HttpClient httpClient;

    @Mock
    private HttpResponse<byte[]> httpResponse;

    private CloudinaryDocumentStorageService storageService;

    @BeforeEach
    void setUp() {
        storageService = new CloudinaryDocumentStorageService(
                cloudinary,
                "test-cloud",
                "test-key",
                "test-secret",
                "fleetora/documents",
                httpClient
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void store_PdfDocument_UploadsPrivateRawAsset() throws Exception {
        byte[] content = "%PDF-1.4 content".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "reg.pdf", "application/pdf", content);

        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(eq(content), anyMap())).thenAnswer(inv -> {
            Map<String, Object> opts = inv.getArgument(1);
            return Map.of(
                    "public_id", opts.get("public_id"),
                    "resource_type", "raw"
            );
        });

        DocumentStorageService.StoredDocument stored = storageService.store(file, 7L, "pdf");

        ArgumentCaptor<Map<String, Object>> optionsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(uploader).upload(eq(content), optionsCaptor.capture());

        Map<String, Object> opts = optionsCaptor.getValue();
        assertThat(opts.get("resource_type")).isEqualTo("raw");
        assertThat(opts.get("type")).isEqualTo("private");
        assertThat(opts.get("public_id").toString()).startsWith("fleetora/documents/vehicle-7/").endsWith(".pdf");

        assertThat(stored.resourceType()).isEqualTo("raw");
        assertThat(stored.publicId()).startsWith("fleetora/documents/vehicle-7/").endsWith(".pdf");
    }

    @Test
    @SuppressWarnings("unchecked")
    void store_ImageDocument_UploadsPrivateImageAsset() throws Exception {
        byte[] content = "png-bytes".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "fitness.png", "image/png", content);

        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(eq(content), anyMap())).thenAnswer(inv -> {
            Map<String, Object> opts = inv.getArgument(1);
            return Map.of(
                    "public_id", opts.get("public_id"),
                    "resource_type", "image"
            );
        });

        DocumentStorageService.StoredDocument stored = storageService.store(file, 3L, "png");

        ArgumentCaptor<Map<String, Object>> optionsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(uploader).upload(eq(content), optionsCaptor.capture());

        Map<String, Object> opts = optionsCaptor.getValue();
        assertThat(opts.get("resource_type")).isEqualTo("image");
        assertThat(opts.get("type")).isEqualTo("private");
        assertThat(opts.get("public_id").toString()).startsWith("fleetora/documents/vehicle-3/");
        assertThat(opts.get("public_id").toString()).doesNotEndWith(".png");
        assertThat(stored.resourceType()).isEqualTo("image");
    }

    @Test
    void store_MissingCredentials_ThrowsFileStorageException() {
        CloudinaryDocumentStorageService unconfigured = new CloudinaryDocumentStorageService(
                cloudinary, "", "", "", "fleetora/documents", httpClient
        );
        MockMultipartFile file = new MockMultipartFile("file", "reg.pdf", "application/pdf", new byte[]{1, 2, 3});

        assertThatThrownBy(() -> unconfigured.store(file, 1L, "pdf"))
                .isInstanceOf(FileStorageException.class)
                .hasMessageContaining("credentials");
    }

    @Test
    void store_InvalidVehicleId_ThrowsInvalidOperationException() {
        MockMultipartFile file = new MockMultipartFile("file", "reg.pdf", "application/pdf", new byte[]{1, 2, 3});

        assertThatThrownBy(() -> storageService.store(file, 0L, "pdf"))
                .isInstanceOf(InvalidOperationException.class);
    }

    @Test
    void store_CloudinaryUploadFails_ThrowsFileStorageException() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "reg.pdf", "application/pdf", new byte[]{1, 2, 3});
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(byte[].class), anyMap())).thenThrow(new IOException("network timeout"));

        assertThatThrownBy(() -> storageService.store(file, 1L, "pdf"))
                .isInstanceOf(FileStorageException.class)
                .hasMessageContaining("upload");
    }

    @Test
    @SuppressWarnings("unchecked")
    void loadAsResource_PrivateRawAndImage_DownloadsViaSignedUrl() throws Exception {
        byte[] pdfBytes = "%PDF-1.4".getBytes(StandardCharsets.UTF_8);
        when(cloudinary.privateDownload(eq("fleetora/documents/vehicle-1/abc.pdf"), eq(""), anyMap()))
                .thenReturn("https://api.cloudinary.com/v1_1/test-cloud/raw/download?signature=abc");
        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn(pdfBytes);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(httpResponse);

        Resource resource = storageService.loadAsResource("fleetora/documents/vehicle-1/abc.pdf", "raw", "reg.pdf");
        assertThat(resource.getContentAsByteArray()).isEqualTo(pdfBytes);

        ArgumentCaptor<Map<String, Object>> optsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(cloudinary).privateDownload(eq("fleetora/documents/vehicle-1/abc.pdf"), eq(""), optsCaptor.capture());
        assertThat(optsCaptor.getValue().get("resource_type")).isEqualTo("raw");
        assertThat(optsCaptor.getValue().get("type")).isEqualTo("private");
        assertThat(optsCaptor.getValue().get("attachment")).isEqualTo(true);

        when(cloudinary.privateDownload(eq("fleetora/documents/vehicle-1/img1"), eq("png"), anyMap()))
                .thenReturn("https://api.cloudinary.com/v1_1/test-cloud/image/download?signature=xyz");
        Resource imgResource = storageService.loadAsResource("fleetora/documents/vehicle-1/img1", "image", "fitness.png");
        assertThat(imgResource.getContentAsByteArray()).isEqualTo(pdfBytes);
    }

    @Test
    @SuppressWarnings("unchecked")
    void loadAsResource_CloudinaryReturns404_ThrowsResourceNotFoundException() throws Exception {
        when(cloudinary.privateDownload(eq("fleetora/documents/vehicle-1/missing.pdf"), eq(""), anyMap()))
                .thenReturn("https://api.cloudinary.com/v1_1/test-cloud/raw/download?signature=abc");
        when(httpResponse.statusCode()).thenReturn(404);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(httpResponse);

        assertThatThrownBy(() -> storageService.loadAsResource(
                "fleetora/documents/vehicle-1/missing.pdf", "raw", "missing.pdf"
        ))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Document file not found");
    }

    @Test
    @SuppressWarnings("unchecked")
    void loadAsResource_HttpFailure_ThrowsFileStorageException() throws Exception {
        when(cloudinary.privateDownload(eq("fleetora/documents/vehicle-1/err.pdf"), eq(""), anyMap()))
                .thenReturn("https://api.cloudinary.com/v1_1/test-cloud/raw/download?signature=abc");
        when(httpResponse.statusCode()).thenReturn(502);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(httpResponse);

        assertThatThrownBy(() -> storageService.loadAsResource(
                "fleetora/documents/vehicle-1/err.pdf", "raw", "err.pdf"
        ))
                .isInstanceOf(FileStorageException.class)
                .hasMessageContaining("HTTP 502");
    }

    @Test
    void deleteIfExists_OkAndNotFound_SucceedsSafely() throws Exception {
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.destroy(eq("fleetora/documents/vehicle-1/a.pdf"), anyMap()))
                .thenReturn(Map.of("result", "ok"));
        when(uploader.destroy(eq("fleetora/documents/vehicle-1/missing.pdf"), anyMap()))
                .thenReturn(Map.of("result", "not found"));

        storageService.deleteIfExists("fleetora/documents/vehicle-1/a.pdf", "raw");
        storageService.deleteIfExists("fleetora/documents/vehicle-1/missing.pdf", "raw");

        verify(uploader).destroy(eq("fleetora/documents/vehicle-1/a.pdf"), eq(Map.of(
                "resource_type", "raw",
                "type", "private",
                "invalidate", true
        )));
    }

    @Test
    void deleteIfExists_Failure_ThrowsFileStorageException() throws Exception {
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.destroy(eq("fleetora/documents/vehicle-1/a.pdf"), anyMap()))
                .thenThrow(new IOException("cloudinary unavailable"));

        assertThatThrownBy(() -> storageService.deleteIfExists("fleetora/documents/vehicle-1/a.pdf", "raw"))
                .isInstanceOf(FileStorageException.class)
                .hasMessageContaining("delete");
    }

    @Test
    void store_WithRealCloudinarySdk_ExecutesMultipartUploadSuccessfully() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1_1/test-cloud/image/upload", exchange -> {
            byte[] reqBytes = exchange.getRequestBody().readAllBytes();
            String body = new String(reqBytes, StandardCharsets.UTF_8);
            String json = "{\"public_id\":\"fleetora/documents/vehicle-1/mock-id\",\"resource_type\":\"image\"}";
            if (!body.contains("name=\"type\"") || !body.contains("private")) {
                exchange.sendResponseHeaders(400, 0);
                exchange.close();
                return;
            }
            byte[] resp = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            exchange.getResponseBody().write(resp);
            exchange.close();
        });
        server.start();

        try {
            int port = server.getAddress().getPort();
            Cloudinary realCloudinary = new Cloudinary(Map.of(
                    "cloud_name", "test-cloud",
                    "api_key", "1234567890",
                    "api_secret", "super-secret",
                    "upload_prefix", "http://127.0.0.1:" + port,
                    "secure", false
            ));
            CloudinaryDocumentStorageService realService = new CloudinaryDocumentStorageService(
                    realCloudinary,
                    "test-cloud",
                    "1234567890",
                    "super-secret",
                    "fleetora/documents",
                    HttpClient.newHttpClient()
            );

            MockMultipartFile png = new MockMultipartFile(
                    "file", "photo.png", "image/png", new byte[]{1, 2, 3, 4}
            );
            DocumentStorageService.StoredDocument stored = realService.store(png, 1L, "png");
            assertThat(stored.resourceType()).isEqualTo("image");
            assertThat(stored.publicId()).isEqualTo("fleetora/documents/vehicle-1/mock-id");
        } finally {
            server.stop(0);
        }
    }
}
