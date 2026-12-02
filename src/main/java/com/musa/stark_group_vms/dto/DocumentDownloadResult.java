package com.musa.stark_group_vms.dto;

import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;

public record DocumentDownloadResult(
        Resource resource,
        String fileName,
        MediaType mediaType
) {
}
