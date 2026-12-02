package com.musa.stark_group_vms.storage;

import com.musa.stark_group_vms.exception.FileStorageException;
import com.musa.stark_group_vms.exception.InvalidOperationException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Service
public class LocalDocumentStorageService implements DocumentStorageService {

    private final Path rootLocation;

    public LocalDocumentStorageService(
            @Value("${app.storage.documents-dir:uploads/documents}") String documentsDir
    ) {
        this.rootLocation = Paths.get(documentsDir).toAbsolutePath().normalize();
    }

    @Override
    public String store(MultipartFile file, Long vehicleId, String extension) {
        if (vehicleId == null || vehicleId <= 0) {
            throw new InvalidOperationException("Invalid vehicle ID for document storage.");
        }

        String folderName = "vehicle-" + vehicleId;
        String storedFileName = UUID.randomUUID() + "." + extension;
        String relativePath = folderName + "/" + storedFileName;

        Path targetFile = resolveSafePath(relativePath);
        try {
            Files.createDirectories(targetFile.getParent());
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, targetFile, StandardCopyOption.REPLACE_EXISTING);
            }
            return relativePath;
        } catch (IOException ex) {
            throw new FileStorageException("Failed to store document file.", ex);
        }
    }

    @Override
    public Resource loadAsResource(String storedPath) {
        Path filePath = resolveSafePath(storedPath);
        if (!Files.exists(filePath) || !Files.isRegularFile(filePath) || !Files.isReadable(filePath)) {
            throw new ResourceNotFoundException("Document file not found.");
        }
        try {
            Resource resource = new UrlResource(filePath.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ResourceNotFoundException("Document file not found.");
            }
            return resource;
        } catch (MalformedURLException ex) {
            throw new FileStorageException("Failed to load document file.", ex);
        }
    }

    @Override
    public void deleteIfExists(String storedPath) {
        if (storedPath == null || storedPath.isBlank()) {
            return;
        }
        Path filePath = resolveSafePath(storedPath);
        try {
            Files.deleteIfExists(filePath);
        } catch (IOException ex) {
            throw new FileStorageException("Failed to delete document file.", ex);
        }
    }

    private Path resolveSafePath(String storedPath) {
        if (storedPath == null || storedPath.isBlank() || storedPath.contains("\0")) {
            throw new InvalidOperationException("Invalid document file path.");
        }
        Path resolved = rootLocation.resolve(storedPath).normalize();
        if (!resolved.startsWith(rootLocation) || resolved.equals(rootLocation)) {
            throw new InvalidOperationException("Invalid document file path.");
        }
        return resolved;
    }
}
