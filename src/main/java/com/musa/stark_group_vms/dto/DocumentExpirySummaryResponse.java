package com.musa.stark_group_vms.dto;

import java.time.LocalDate;

public record DocumentExpirySummaryResponse(
        long expiredDocuments,
        long expiringSoonDocuments,
        long validDocuments,
        long totalDocumentsWithExpiry,
        int expiringWindowDays,
        LocalDate windowStartDate,
        LocalDate windowEndDate
) {
}
