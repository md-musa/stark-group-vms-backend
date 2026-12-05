package com.musa.stark_group_vms.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.musa.stark_group_vms.config.CorsConfig;
import com.musa.stark_group_vms.config.SecurityConfig;
import com.musa.stark_group_vms.dto.CreateMaintenanceRecordRequest;
import com.musa.stark_group_vms.dto.MaintenanceRecordResponse;
import com.musa.stark_group_vms.dto.PageResponse;
import com.musa.stark_group_vms.dto.UpdateMaintenanceRecordRequest;
import com.musa.stark_group_vms.exception.InvalidOperationException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import com.musa.stark_group_vms.security.JwtService;
import com.musa.stark_group_vms.service.MaintenanceRecordService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MaintenanceRecordController.class)
@Import({SecurityConfig.class, CorsConfig.class})
@WithMockUser(roles = "ADMIN")
class MaintenanceRecordControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @MockitoBean
    private MaintenanceRecordService maintenanceRecordService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void createMaintenanceRecord_ValidRequest_Returns201() throws Exception {
        CreateMaintenanceRecordRequest request = new CreateMaintenanceRecordRequest(
                "Oil Change",
                LocalDate.of(2026, 3, 15),
                new BigDecimal("4500.50"),
                "Stark Auto Workshop",
                "Navana Parts",
                "Changed engine oil and filter"
        );

        MaintenanceRecordResponse response = new MaintenanceRecordResponse(
                10L,
                1L,
                "dhaka-metro-ga-11-2345",
                "Oil Change",
                LocalDate.of(2026, 3, 15),
                new BigDecimal("4500.50"),
                "Stark Auto Workshop",
                "Navana Parts",
                "Changed engine oil and filter",
                LocalDateTime.now()
        );

        when(maintenanceRecordService.createMaintenanceRecord(eq(1L), any(CreateMaintenanceRecordRequest.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/vehicles/1/maintenance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10L))
                .andExpect(jsonPath("$.vehicleId").value(1L))
                .andExpect(jsonPath("$.maintenanceType").value("Oil Change"))
                .andExpect(jsonPath("$.cost").value(4500.50));
    }

    @Test
    void createMaintenanceRecord_MissingRequiredFields_Returns400() throws Exception {
        String invalidJson = """
                {
                  "workshop": "Stark Auto Workshop"
                }
                """;

        mockMvc.perform(post("/api/vehicles/1/maintenance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.maintenanceType").exists())
                .andExpect(jsonPath("$.fieldErrors.maintenanceDate").exists())
                .andExpect(jsonPath("$.fieldErrors.cost").exists());
    }

    @Test
    void createMaintenanceRecord_NegativeCost_Returns400() throws Exception {
        CreateMaintenanceRecordRequest request = new CreateMaintenanceRecordRequest(
                "Brake Service",
                LocalDate.of(2026, 3, 15),
                new BigDecimal("-100.00"),
                "Stark Auto Workshop",
                null,
                null
        );

        mockMvc.perform(post("/api/vehicles/1/maintenance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.cost").exists());
    }

    @Test
    void createMaintenanceRecord_VehicleNotFound_Returns404() throws Exception {
        CreateMaintenanceRecordRequest request = new CreateMaintenanceRecordRequest(
                "Oil Change",
                LocalDate.of(2026, 3, 15),
                new BigDecimal("1500.00"),
                null,
                null,
                null
        );

        when(maintenanceRecordService.createMaintenanceRecord(eq(999L), any(CreateMaintenanceRecordRequest.class)))
                .thenThrow(new ResourceNotFoundException("Vehicle not found with id: 999"));

        mockMvc.perform(post("/api/vehicles/999/maintenance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getVehicleMaintenanceHistory_DefaultParameters_Returns200() throws Exception {
        MaintenanceRecordResponse record = new MaintenanceRecordResponse(
                10L,
                1L,
                "dhaka-metro-ga-11-2345",
                "Tire Replacement",
                LocalDate.of(2026, 4, 1),
                new BigDecimal("12000.00"),
                "City Tires",
                "Bridgestone BD",
                "Replaced front tires",
                LocalDateTime.now()
        );

        PageResponse<MaintenanceRecordResponse> pageResponse = new PageResponse<>(
                List.of(record), 0, 10, 1L, 1, true, true, false, false
        );

        when(maintenanceRecordService.getVehicleMaintenanceHistory(1L, 0, 10, "maintenanceDate", "DESC"))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/vehicles/1/maintenance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(10L))
                .andExpect(jsonPath("$.content[0].maintenanceType").value("Tire Replacement"));
    }

    @Test
    void getVehicleMaintenanceHistory_InvalidSortField_Returns400() throws Exception {
        when(maintenanceRecordService.getVehicleMaintenanceHistory(1L, 0, 10, "invalid", "DESC"))
                .thenThrow(new InvalidOperationException("Invalid sortBy field: 'invalid'."));

        mockMvc.perform(get("/api/vehicles/1/maintenance").param("sortBy", "invalid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void getMaintenanceRecordById_Existing_Returns200() throws Exception {
        MaintenanceRecordResponse record = new MaintenanceRecordResponse(
                10L,
                1L,
                "dhaka-metro-ga-11-2345",
                "Oil Change",
                LocalDate.of(2026, 3, 15),
                new BigDecimal("4500.50"),
                "Stark Auto Workshop",
                "Navana Parts",
                "Notes",
                LocalDateTime.now()
        );

        when(maintenanceRecordService.getMaintenanceRecordById(10L)).thenReturn(record);

        mockMvc.perform(get("/api/maintenance/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10L))
                .andExpect(jsonPath("$.vehicleId").value(1L))
                .andExpect(jsonPath("$.maintenanceType").value("Oil Change"));
    }

    @Test
    void getMaintenanceRecordById_NotFound_Returns404() throws Exception {
        when(maintenanceRecordService.getMaintenanceRecordById(999L))
                .thenThrow(new ResourceNotFoundException("Maintenance record not found with id: 999"));

        mockMvc.perform(get("/api/maintenance/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void updateMaintenanceRecord_ValidRequest_Returns200() throws Exception {
        UpdateMaintenanceRecordRequest request = new UpdateMaintenanceRecordRequest(
                "Engine Tune-up",
                LocalDate.of(2026, 3, 20),
                new BigDecimal("6200.00"),
                "Stark Auto Workshop",
                "Toyota Genuine",
                "Updated notes"
        );

        MaintenanceRecordResponse response = new MaintenanceRecordResponse(
                10L,
                1L,
                "dhaka-metro-ga-11-2345",
                "Engine Tune-up",
                LocalDate.of(2026, 3, 20),
                new BigDecimal("6200.00"),
                "Stark Auto Workshop",
                "Toyota Genuine",
                "Updated notes",
                LocalDateTime.now()
        );

        when(maintenanceRecordService.updateMaintenanceRecord(eq(10L), any(UpdateMaintenanceRecordRequest.class)))
                .thenReturn(response);

        mockMvc.perform(put("/api/maintenance/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10L))
                .andExpect(jsonPath("$.maintenanceType").value("Engine Tune-up"))
                .andExpect(jsonPath("$.cost").value(6200.00));
    }

    @Test
    void deleteMaintenanceRecord_Existing_Returns204() throws Exception {
        doNothing().when(maintenanceRecordService).deleteMaintenanceRecord(10L);

        mockMvc.perform(delete("/api/maintenance/10"))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteMaintenanceRecord_NotFound_Returns404() throws Exception {
        doThrow(new ResourceNotFoundException("Maintenance record not found with id: 999"))
                .when(maintenanceRecordService).deleteMaintenanceRecord(999L);

        mockMvc.perform(delete("/api/maintenance/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
