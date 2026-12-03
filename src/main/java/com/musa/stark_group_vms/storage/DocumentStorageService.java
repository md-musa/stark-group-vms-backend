package com.musa.stark_group_vms.storage;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface DocumentStorageService {

    StoredDocument store(MultipartFile file, Long vehicleId, String extension);

    Resource loadAsResource(String publicId, String resourceType, String fileName);

    void deleteIfExists(String publicId, String resourceType);

    record StoredDocument(String publicId, String resourceType) {
    }
}
