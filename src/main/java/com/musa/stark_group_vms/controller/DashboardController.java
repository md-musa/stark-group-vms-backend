package com.musa.stark_group_vms.controller;

import com.musa.stark_group_vms.dto.DashboardSummaryResponse;
import com.musa.stark_group_vms.dto.DocumentExpirySummaryResponse;
import com.musa.stark_group_vms.dto.MaintenanceSummaryResponse;
import com.musa.stark_group_vms.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/summary")
    public ResponseEntity<DashboardSummaryResponse> getSummary() {
        return ResponseEntity.ok(dashboardService.getSummary());
    }

    @GetMapping("/documents/expiry")
    public ResponseEntity<DocumentExpirySummaryResponse> getDocumentExpirySummary() {
        return ResponseEntity.ok(dashboardService.getDocumentExpirySummary());
    }

    @GetMapping("/maintenance")
    public ResponseEntity<MaintenanceSummaryResponse> getMaintenanceSummary() {
        return ResponseEntity.ok(dashboardService.getMaintenanceSummary());
    }
}
