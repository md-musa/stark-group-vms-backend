package com.musa.stark_group_vms.controller;

import com.musa.stark_group_vms.config.CorsConfig;
import com.musa.stark_group_vms.config.SecurityConfig;
import com.musa.stark_group_vms.dto.DashboardSummaryResponse;
import com.musa.stark_group_vms.dto.DocumentExpirySummaryResponse;
import com.musa.stark_group_vms.dto.MaintenanceRecordResponse;
import com.musa.stark_group_vms.dto.MaintenanceSummaryResponse;
import com.musa.stark_group_vms.security.JwtService;
import com.musa.stark_group_vms.service.DashboardService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DashboardController.class)
@Import({SecurityConfig.class, CorsConfig.class})
@WithMockUser(roles = "ADMIN")
class DashboardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DashboardService dashboardService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void getSummary_Returns200() throws Exception {
        DashboardSummaryResponse response = new DashboardSummaryResponse(
                10L, 6L, 2L, 2L,
                5L, 4L, 1L,
                1L, 3L,
                8L, new BigDecimal("25000.50")
        );

        when(dashboardService.getSummary()).thenReturn(response);

        mockMvc.perform(get("/api/dashboard/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalVehicles").value(10))
                .andExpect(jsonPath("$.activeVehicles").value(6))
                .andExpect(jsonPath("$.inactiveVehicles").value(2))
                .andExpect(jsonPath("$.maintenanceVehicles").value(2))
                .andExpect(jsonPath("$.totalDrivers").value(5))
                .andExpect(jsonPath("$.expiredDocuments").value(1))
                .andExpect(jsonPath("$.expiringSoonDocuments").value(3))
                .andExpect(jsonPath("$.totalMaintenanceRecords").value(8))
                .andExpect(jsonPath("$.totalMaintenanceCost").value(25000.50));
    }

    @Test
    void getDocumentExpirySummary_Returns200() throws Exception {
        DocumentExpirySummaryResponse response = new DocumentExpirySummaryResponse(
                2L, 4L, 6L, 12L, 30,
                LocalDate.of(2026, 12, 3),
                LocalDate.of(2027, 1, 2)
        );

        when(dashboardService.getDocumentExpirySummary()).thenReturn(response);

        mockMvc.perform(get("/api/dashboard/documents/expiry"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiredDocuments").value(2))
                .andExpect(jsonPath("$.expiringSoonDocuments").value(4))
                .andExpect(jsonPath("$.validDocuments").value(6))
                .andExpect(jsonPath("$.totalDocumentsWithExpiry").value(12))
                .andExpect(jsonPath("$.expiringWindowDays").value(30));
    }

    @Test
    void getMaintenanceSummary_Returns200() throws Exception {
        MaintenanceRecordResponse recent = new MaintenanceRecordResponse(
                1L, 2L, "dhaka-metro-ga-11-2345", "Oil Change",
                LocalDate.of(2026, 12, 2), new BigDecimal("3500.00"),
                "Stark Workshop", "Mobil", "Changed oil", LocalDateTime.now()
        );
        MaintenanceSummaryResponse response = new MaintenanceSummaryResponse(
                5L,
                new BigDecimal("15500.00"),
                2L,
                new BigDecimal("7000.00"),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31),
                List.of(recent)
        );

        when(dashboardService.getMaintenanceSummary()).thenReturn(response);

        mockMvc.perform(get("/api/dashboard/maintenance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRecords").value(5))
                .andExpect(jsonPath("$.totalCost").value(15500.00))
                .andExpect(jsonPath("$.currentMonthRecords").value(2))
                .andExpect(jsonPath("$.currentMonthCost").value(7000.00))
                .andExpect(jsonPath("$.currentMonthStart").value("2026-12-01"))
                .andExpect(jsonPath("$.currentMonthEnd").value("2026-12-31"))
                .andExpect(jsonPath("$.recentRecords[0].id").value(1));
    }
}
