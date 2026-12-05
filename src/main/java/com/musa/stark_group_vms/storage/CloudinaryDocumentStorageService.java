package com.musa.stark_group_vms.storage;

import com.cloudinary.Cloudinary;
import com.musa.stark_group_vms.exception.FileStorageException;
import com.musa.stark_group_vms.exception.InvalidOperationException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
public class CloudinaryDocumentStorageService implements DocumentStorageService {

    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final long SIGNED_URL_TTL_SECONDS = 60L;

    private final Cloudinary cloudinary;
    private final String cloudName;
    private final String apiKey;
    private final String apiSecret;
    private final String baseFolder;
    private final HttpClient httpClient;

    @Autowired
    public CloudinaryDocumentStorageService(
            Cloudinary cloudinary,
            @Value("${cloudinary.cloud-name:}") String cloudName,
            @Value("${cloudinary.api-key:}") String apiKey,
            @Value("${cloudinary.api-secret:}") String apiSecret,
            @Value("${cloudinary.folder:fleetora/documents}") String baseFolder
    ) {
        this(
                cloudinary,
                cloudName,
                apiKey,
                apiSecret,
                baseFolder,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build()
        );
    }

    CloudinaryDocumentStorageService(
            Cloudinary cloudinary,
            String cloudName,
            String apiKey,
            String apiSecret,
            String baseFolder,
            HttpClient httpClient
    ) {
        this.cloudinary = cloudinary;
        this.cloudName = cloudName;
        this.apiKey = apiKey;
        this.apiSecret = apiSecret;
        this.baseFolder = normalizeFolder(baseFolder);
        this.httpClient = httpClient;
    }

    @Override
    public StoredDocument store(MultipartFile file, Long vehicleId, String extension) {
        if (vehicleId == null || vehicleId <= 0) {
            throw new InvalidOperationException("Invalid vehicle ID for document storage.");
        }
        ensureConfigured();

        String normalizedExt = extension == null ? "" : extension.trim().toLowerCase(Locale.ROOT);
        String resourceType = resolveResourceType(normalizedExt);
        String publicId = buildPublicId(vehicleId, normalizedExt, resourceType);

        try {
            Map<String, Object> options = Map.of(
                    "public_id", publicId,
                    "resource_type", resourceType,
                    "type", "private"
            );

            Map<?, ?> result = cloudinary.uploader().upload(file.getBytes(), options);
            String storedPublicId = extractString(result, "public_id", publicId);
            String storedResourceType = extractString(result, "resource_type", resourceType);

            return new StoredDocument(storedPublicId, storedResourceType);
        } catch (IOException ex) {
            log.error("Cloudinary upload IO error (vehicleId={}, publicId={}, resourceType={}): {}",
                    vehicleId, publicId, resourceType, ex.getMessage(), ex);
            throw new FileStorageException("Failed to upload document file to Cloudinary.", ex);
        } catch (RuntimeException ex) {
            log.error("Cloudinary upload failed (vehicleId={}, publicId={}, resourceType={}): {}",
                    vehicleId, publicId, resourceType, ex.getMessage(), ex);
            throw new FileStorageException("Failed to upload document file to Cloudinary.", ex);
        }
    }

    @Override
    public Resource loadAsResource(String publicId, String resourceType, String fileName) {
        if (publicId == null || publicId.isBlank()) {
            throw new InvalidOperationException("Invalid document public ID.");
        }
        ensureConfigured();

        String resolvedResourceType = normalizeResourceType(resourceType);
        String format = resolveDownloadFormat(publicId, resolvedResourceType, fileName);

        String downloadUrl;
        try {
            Map<String, Object> options = Map.of(
                    "resource_type", resolvedResourceType,
                    "type", "private",
                    "attachment", true,
                    "expires_at", Instant.now().getEpochSecond() + SIGNED_URL_TTL_SECONDS
            );
            downloadUrl = cloudinary.privateDownload(publicId, format, options);
        } catch (Exception ex) {
            log.error("Failed to generate Cloudinary private download URL (publicId={}, resourceType={}): {}",
                    publicId, resolvedResourceType, ex.getMessage(), ex);
            throw new FileStorageException("Failed to generate secure Cloudinary download URL.", ex);
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(downloadUrl))
                    .timeout(Duration.ofSeconds(30))
                    .GET()
                    .build();

            HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            int statusCode = response.statusCode();
            if (statusCode == 404) {
                throw new ResourceNotFoundException("Document file not found.");
            }
            if (statusCode < 200 || statusCode >= 300) {
                throw new FileStorageException("Failed to download document file from Cloudinary (HTTP " + statusCode + ").");
            }
            return new ByteArrayResource(response.body());
        } catch (ResourceNotFoundException | FileStorageException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new FileStorageException("Interrupted while downloading document file from Cloudinary.", ex);
        } catch (IOException ex) {
            log.error("Cloudinary download IO error (publicId={}, resourceType={}): {}",
                    publicId, resolvedResourceType, ex.getMessage(), ex);
            throw new FileStorageException("Failed to download document file from Cloudinary.", ex);
        }
    }

    @Override
    public void deleteIfExists(String publicId, String resourceType) {
        if (publicId == null || publicId.isBlank()) {
            return;
        }
        ensureConfigured();

        String resolvedResourceType = normalizeResourceType(resourceType);
        try {
            Map<?, ?> result = cloudinary.uploader().destroy(
                    publicId,
                    Map.of(
                            "resource_type", resolvedResourceType,
                            "type", "private",
                            "invalidate", true
                    )
            );
            Object outcome = result != null ? result.get("result") : null;
            if ("not found".equals(outcome)) {
                log.warn("Cloudinary asset not found during deletion (publicId={}, resourceType={})", publicId, resolvedResourceType);
                return;
            }
            if (outcome != null && !"ok".equals(outcome)) {
                throw new FileStorageException("Unexpected Cloudinary deletion result: " + outcome);
            }
        } catch (FileStorageException ex) {
            throw ex;
        } catch (IOException ex) {
            log.error("Cloudinary delete IO error (publicId={}, resourceType={}): {}",
                    publicId, resolvedResourceType, ex.getMessage(), ex);
            throw new FileStorageException("Failed to delete document file from Cloudinary.", ex);
        } catch (RuntimeException ex) {
            log.error("Cloudinary delete failed (publicId={}, resourceType={}): {}",
                    publicId, resolvedResourceType, ex.getMessage(), ex);
            throw new FileStorageException("Failed to delete document file from Cloudinary.", ex);
        }
    }

    private void ensureConfigured() {
        if (isBlank(cloudName) || isBlank(apiKey) || isBlank(apiSecret)) {
            throw new FileStorageException("Cloudinary storage credentials are not configured.");
        }
    }

    private String resolveResourceType(String extension) {
        return IMAGE_EXTENSIONS.contains(extension) ? "image" : "raw";
    }

    private String normalizeResourceType(String resourceType) {
        if (resourceType == null || resourceType.isBlank()) {
            return "raw";
        }
        return resourceType.trim().toLowerCase(Locale.ROOT);
    }

    private String buildPublicId(Long vehicleId, String extension, String resourceType) {
        String prefix = baseFolder.isEmpty() ? "vehicle-" + vehicleId : baseFolder + "/vehicle-" + vehicleId;
        String uniqueId = UUID.randomUUID().toString();
        if ("raw".equals(resourceType) && !extension.isEmpty()) {
            return prefix + "/" + uniqueId + "." + extension;
        }
        return prefix + "/" + uniqueId;
    }

    private String resolveDownloadFormat(String publicId, String resourceType, String fileName) {
        if ("raw".equals(resourceType)) {
            return hasFileExtension(publicId) ? "" : extractExtension(fileName);
        }
        return extractExtension(fileName);
    }

    private boolean hasFileExtension(String value) {
        int lastSlash = value.lastIndexOf('/');
        int lastDot = value.lastIndexOf('.');
        return lastDot > lastSlash && lastDot < value.length() - 1;
    }

    private String extractExtension(String fileName) {
        if (fileName == null) {
            return "";
        }
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot <= 0 || lastDot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(lastDot + 1).toLowerCase(Locale.ROOT);
    }

    private String extractString(Map<?, ?> map, String key, String fallback) {
        if (map == null) {
            return fallback;
        }
        Object value = map.get(key);
        if (value instanceof String str && !str.isBlank()) {
            return str;
        }
        return fallback;
    }

    private String normalizeFolder(String folder) {
        if (folder == null || folder.isBlank()) {
            return "";
        }
        return folder.trim().replaceAll("^/+|/+$", "");
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
