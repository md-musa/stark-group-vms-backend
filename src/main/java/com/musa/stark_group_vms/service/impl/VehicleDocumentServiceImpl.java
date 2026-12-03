package com.musa.stark_group_vms.service.impl;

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
import com.musa.stark_group_vms.service.VehicleDocumentService;
import com.musa.stark_group_vms.storage.DocumentStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
public class VehicleDocumentServiceImpl implements VehicleDocumentService {

    private static final Map<String, Set<String>> ALLOWED_FILE_TYPES = Map.of(
            "pdf", Set.of("application/pdf"),
            "jpg", Set.of("image/jpeg", "image/jpg"),
            "jpeg", Set.of("image/jpeg", "image/jpg"),
            "png", Set.of("image/png"),
            "webp", Set.of("image/webp")
    );

    private static final Map<String, MediaType> EXTENSION_MEDIA_TYPES = Map.of(
            "pdf", MediaType.APPLICATION_PDF,
            "jpg", MediaType.IMAGE_JPEG,
            "jpeg", MediaType.IMAGE_JPEG,
            "png", MediaType.IMAGE_PNG,
            "webp", MediaType.valueOf("image/webp")
    );

    private final VehicleRepository vehicleRepository;
    private final VehicleDocumentRepository vehicleDocumentRepository;
    private final VehicleDocumentMapper vehicleDocumentMapper;
    private final DocumentStorageService documentStorageService;
    private final DataSize maxFileSize;

    public VehicleDocumentServiceImpl(
            VehicleRepository vehicleRepository,
            VehicleDocumentRepository vehicleDocumentRepository,
            VehicleDocumentMapper vehicleDocumentMapper,
            DocumentStorageService documentStorageService,
            @Value("${app.storage.max-file-size:10MB}") DataSize maxFileSize
    ) {
        this.vehicleRepository = vehicleRepository;
        this.vehicleDocumentRepository = vehicleDocumentRepository;
        this.vehicleDocumentMapper = vehicleDocumentMapper;
        this.documentStorageService = documentStorageService;
        this.maxFileSize = maxFileSize;
    }

    @Override
    @Transactional
    public VehicleDocumentResponse uploadDocument(
            Long vehicleId,
            DocumentType documentType,
            LocalDate issueDate,
            LocalDate expiryDate,
            MultipartFile file
    ) {
        if (documentType == null) {
            throw new InvalidOperationException("Document type must not be null.");
        }
        if (issueDate != null && expiryDate != null && expiryDate.isBefore(issueDate)) {
            throw new InvalidOperationException("Expiry date must not be before issue date.");
        }

        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + vehicleId));

        ValidatedFile validatedFile = validateUploadFile(file);
        DocumentStorageService.StoredDocument stored =
                documentStorageService.store(file, vehicleId, validatedFile.extension());

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) {
                        safeDeleteRemoteAsset(stored.publicId(), stored.resourceType());
                    }
                }
            });
        }

        try {
            VehicleDocument document = VehicleDocument.builder()
                    .vehicle(vehicle)
                    .documentType(documentType)
                    .fileName(validatedFile.originalFileName())
                    .filePath(stored.publicId())
                    .resourceType(stored.resourceType())
                    .issueDate(issueDate)
                    .expiryDate(expiryDate)
                    .build();

            return vehicleDocumentMapper.toResponse(vehicleDocumentRepository.save(document));
        } catch (RuntimeException ex) {
            safeDeleteRemoteAsset(stored.publicId(), stored.resourceType());
            throw ex;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleDocumentResponse> getVehicleDocuments(Long vehicleId) {
        if (!vehicleRepository.existsById(vehicleId)) {
            throw new ResourceNotFoundException("Vehicle not found with id: " + vehicleId);
        }

        return vehicleDocumentRepository.findByVehicleIdOrderByUploadedAtDesc(vehicleId)
                .stream()
                .map(vehicleDocumentMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleDocumentResponse getDocumentById(Long documentId) {
        VehicleDocument document = findDocumentOrThrow(documentId);
        return vehicleDocumentMapper.toResponse(document);
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentDownloadResult downloadDocument(Long documentId) {
        VehicleDocument document = findDocumentOrThrow(documentId);
        Resource resource = documentStorageService.loadAsResource(
                document.getFilePath(),
                document.getResourceType(),
                document.getFileName()
        );
        MediaType mediaType = resolveMediaType(document.getFileName());
        return new DocumentDownloadResult(resource, document.getFileName(), mediaType);
    }

    @Override
    @Transactional
    public void deleteDocument(Long documentId) {
        VehicleDocument document = findDocumentOrThrow(documentId);
        String storedPath = document.getFilePath();
        String resourceType = document.getResourceType();

        vehicleDocumentRepository.delete(document);
        vehicleDocumentRepository.flush();
        documentStorageService.deleteIfExists(storedPath, resourceType);
    }

    private void safeDeleteRemoteAsset(String publicId, String resourceType) {
        try {
            documentStorageService.deleteIfExists(publicId, resourceType);
        } catch (RuntimeException ex) {
            log.warn("Failed to clean up uploaded Cloudinary asset (publicId={}, resourceType={})", publicId, resourceType, ex);
        }
    }

    private VehicleDocument findDocumentOrThrow(Long documentId) {
        return vehicleDocumentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found with id: " + documentId));
    }

    private ValidatedFile validateUploadFile(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() <= 0) {
            throw new InvalidOperationException("Uploaded file must not be empty.");
        }
        if (file.getSize() > maxFileSize.toBytes()) {
            throw new FileSizeExceededException(
                    "Uploaded file exceeds the maximum allowed size of " + maxFileSize.toMegabytes() + " MB."
            );
        }

        String sanitizedName = sanitizeOriginalFileName(file.getOriginalFilename());
        String extension = extractExtension(sanitizedName);

        Set<String> allowedContentTypes = ALLOWED_FILE_TYPES.get(extension);
        if (allowedContentTypes == null) {
            throw new InvalidOperationException(
                    "Unsupported file type '" + extension + "'. Allowed types are: pdf, jpg, jpeg, png, webp."
            );
        }

        String normalizedContentType = normalizeContentType(file.getContentType());
        if (normalizedContentType == null || !allowedContentTypes.contains(normalizedContentType)) {
            throw new InvalidOperationException(
                    "Invalid or mismatched content type '" + file.getContentType() + "' for ." + extension + " file."
            );
        }

        return new ValidatedFile(sanitizedName, extension);
    }

    private String sanitizeOriginalFileName(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new InvalidOperationException("File name must not be blank.");
        }
        if (originalFilename.contains("\0") || originalFilename.contains("..")) {
            throw new InvalidOperationException("File name contains unsafe path characters.");
        }

        int lastSeparator = Math.max(originalFilename.lastIndexOf('/'), originalFilename.lastIndexOf('\\'));
        String baseName = lastSeparator >= 0 ? originalFilename.substring(lastSeparator + 1) : originalFilename;
        String cleaned = baseName.replaceAll("[\\p{Cntrl}]", "").trim();

        if (cleaned.isEmpty() || cleaned.equals(".") || cleaned.equals("..")) {
            throw new InvalidOperationException("File name is invalid.");
        }
        if (cleaned.length() > 255) {
            throw new InvalidOperationException("File name must not exceed 255 characters.");
        }
        return cleaned;
    }

    private String extractExtension(String fileName) {
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot <= 0 || lastDot == fileName.length() - 1) {
            throw new InvalidOperationException("Uploaded file must have a valid file extension.");
        }
        return fileName.substring(lastDot + 1).toLowerCase(Locale.ROOT);
    }

    private String normalizeContentType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return null;
        }
        int semicolonIndex = contentType.indexOf(';');
        String baseType = semicolonIndex >= 0 ? contentType.substring(0, semicolonIndex) : contentType;
        return baseType.trim().toLowerCase(Locale.ROOT);
    }

    private MediaType resolveMediaType(String fileName) {
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot > 0 && lastDot < fileName.length() - 1) {
            String ext = fileName.substring(lastDot + 1).toLowerCase(Locale.ROOT);
            MediaType resolved = EXTENSION_MEDIA_TYPES.get(ext);
            if (resolved != null) {
                return resolved;
            }
        }
        return MediaType.APPLICATION_OCTET_STREAM;
    }

    private record ValidatedFile(String originalFileName, String extension) {
    }
}
