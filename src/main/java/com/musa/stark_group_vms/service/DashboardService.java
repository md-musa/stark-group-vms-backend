package com.musa.stark_group_vms.service;

import com.musa.stark_group_vms.dto.DashboardSummaryResponse;
import com.musa.stark_group_vms.dto.DocumentExpirySummaryResponse;
import com.musa.stark_group_vms.dto.MaintenanceSummaryResponse;

public interface DashboardService {

    DashboardSummaryResponse getSummary();

    DocumentExpirySummaryResponse getDocumentExpirySummary();

    MaintenanceSummaryResponse getMaintenanceSummary();
}
