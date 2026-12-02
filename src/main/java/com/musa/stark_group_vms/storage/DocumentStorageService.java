package com.musa.stark_group_vms.storage;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface DocumentStorageService {

    String store(MultipartFile file, Long vehicleId, String extension);

    Resource loadAsResource(String storedPath);

    void deleteIfExists(String storedPath);
}
