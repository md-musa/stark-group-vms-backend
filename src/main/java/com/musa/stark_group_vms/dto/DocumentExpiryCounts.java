package com.musa.stark_group_vms.dto;

public record DocumentExpiryCounts(
        long expiredDocuments,
        long expiringSoonDocuments,
        long validDocuments
) {
}
