package com.musa.stark_group_vms.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.musa.stark_group_vms.config.CorsConfig;
import com.musa.stark_group_vms.config.SecurityConfig;
import com.musa.stark_group_vms.dto.CreateDriverRequest;
import com.musa.stark_group_vms.dto.DriverResponse;
import com.musa.stark_group_vms.dto.PageResponse;
import com.musa.stark_group_vms.dto.UpdateDriverRequest;
import com.musa.stark_group_vms.enums.DriverStatus;
import com.musa.stark_group_vms.exception.DriverInUseException;
import com.musa.stark_group_vms.exception.DuplicateResourceException;
import com.musa.stark_group_vms.exception.InvalidOperationException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import com.musa.stark_group_vms.security.JwtService;
import com.musa.stark_group_vms.service.DriverService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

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

@WebMvcTest(DriverController.class)
@Import({SecurityConfig.class, CorsConfig.class})
@WithMockUser(roles = "ADMIN")
class DriverControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @MockitoBean
    private DriverService driverService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void createDriver_ValidRequest_Returns201() throws Exception {
        CreateDriverRequest request = new CreateDriverRequest(
                "Karim Uddin",
                "01712345678",
                "karim@example.com",
                "DL-2026-0001",
                LocalDate.of(2028, 12, 31),
                "Dhaka, Bangladesh"
        );

        DriverResponse response = new DriverResponse(
                1L,
                "Karim Uddin",
                "01712345678",
                "karim@example.com",
                "dl-2026-0001",
                LocalDate.of(2028, 12, 31),
                "Dhaka, Bangladesh",
                DriverStatus.ACTIVE,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(driverService.createDriver(any(CreateDriverRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/drivers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.name").value("Karim Uddin"))
                .andExpect(jsonPath("$.licenseNumber").value("dl-2026-0001"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void createDriver_MissingRequiredFields_Returns400() throws Exception {
        String invalidJson = """
                {
                  "email": "karim@example.com"
                }
                """;

        mockMvc.perform(post("/api/drivers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.phone").exists())
                .andExpect(jsonPath("$.fieldErrors.licenseNumber").exists());
    }

    @Test
    void createDriver_InvalidEmailAndPhone_Returns400() throws Exception {
        CreateDriverRequest request = new CreateDriverRequest(
                "Karim Uddin",
                "invalid-phone",
                "not-an-email",
                "DL-2026-0001",
                null,
                null
        );

        mockMvc.perform(post("/api/drivers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.phone").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    void createDriver_DuplicateLicenseNumber_Returns409() throws Exception {
        CreateDriverRequest request = new CreateDriverRequest(
                "Karim Uddin",
                "01712345678",
                "karim@example.com",
                "DL-2026-0001",
                null,
                null
        );

        when(driverService.createDriver(any(CreateDriverRequest.class)))
                .thenThrow(new DuplicateResourceException("A driver with this license number already exists."));

        mockMvc.perform(post("/api/drivers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("A driver with this license number already exists."));
    }

    @Test
    void getDrivers_DefaultParameters_Returns200WithPageResponse() throws Exception {
        DriverResponse driver = new DriverResponse(
                1L,
                "Karim Uddin",
                "01712345678",
                "karim@example.com",
                "dl-2026-0001",
                LocalDate.of(2028, 12, 31),
                "Dhaka",
                DriverStatus.ACTIVE,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        PageResponse<DriverResponse> pageResponse = new PageResponse<>(
                List.of(driver), 0, 10, 1L, 1, true, true, false, false
        );

        when(driverService.getDrivers(null, null, 0, 10, "createdAt", "DESC")).thenReturn(pageResponse);

        mockMvc.perform(get("/api/drivers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Karim Uddin"));
    }

    @Test
    void getDrivers_InvalidPagination_Returns400() throws Exception {
        when(driverService.getDrivers(null, null, -1, 10, "createdAt", "DESC"))
                .thenThrow(new InvalidOperationException("Page number must not be less than zero."));

        mockMvc.perform(get("/api/drivers").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Page number must not be less than zero."));
    }

    @Test
    void getDriverById_ExistingId_Returns200() throws Exception {
        DriverResponse driver = new DriverResponse(
                1L,
                "Karim Uddin",
                "01712345678",
                "karim@example.com",
                "dl-2026-0001",
                LocalDate.of(2028, 12, 31),
                "Dhaka",
                DriverStatus.ACTIVE,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(driverService.getDriverById(1L)).thenReturn(driver);

        mockMvc.perform(get("/api/drivers/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.name").value("Karim Uddin"))
                .andExpect(jsonPath("$.licenseNumber").value("dl-2026-0001"));
    }

    @Test
    void getDriverById_NotFound_Returns404() throws Exception {
        when(driverService.getDriverById(999L))
                .thenThrow(new ResourceNotFoundException("Driver not found with id: 999"));

        mockMvc.perform(get("/api/drivers/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Driver not found with id: 999"));
    }

    @Test
    void updateDriver_ValidRequest_Returns200() throws Exception {
        UpdateDriverRequest request = new UpdateDriverRequest(
                "Karim Updated",
                "01799999999",
                "karim.new@example.com",
                "DL-2026-0001",
                LocalDate.of(2029, 6, 30),
                "Chattogram",
                DriverStatus.INACTIVE
        );

        DriverResponse response = new DriverResponse(
                1L,
                "Karim Updated",
                "01799999999",
                "karim.new@example.com",
                "dl-2026-0001",
                LocalDate.of(2029, 6, 30),
                "Chattogram",
                DriverStatus.INACTIVE,
                LocalDateTime.now().minusDays(1),
                LocalDateTime.now()
        );

        when(driverService.updateDriver(eq(1L), any(UpdateDriverRequest.class))).thenReturn(response);

        mockMvc.perform(put("/api/drivers/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.name").value("Karim Updated"))
                .andExpect(jsonPath("$.status").value("INACTIVE"));
    }

    @Test
    void updateDriver_NotFound_Returns404() throws Exception {
        UpdateDriverRequest request = new UpdateDriverRequest(
                "Karim Updated",
                "01799999999",
                null,
                "DL-2026-0001",
                null,
                null,
                DriverStatus.ACTIVE
        );

        when(driverService.updateDriver(eq(999L), any(UpdateDriverRequest.class)))
                .thenThrow(new ResourceNotFoundException("Driver not found with id: 999"));

        mockMvc.perform(put("/api/drivers/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void updateDriver_DuplicateLicense_Returns409() throws Exception {
        UpdateDriverRequest request = new UpdateDriverRequest(
                "Karim Updated",
                "01799999999",
                null,
                "DL-2026-9999",
                null,
                null,
                DriverStatus.ACTIVE
        );

        when(driverService.updateDriver(eq(1L), any(UpdateDriverRequest.class)))
                .thenThrow(new DuplicateResourceException("A driver with this license number already exists."));

        mockMvc.perform(put("/api/drivers/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void deleteDriver_Unassigned_Returns204() throws Exception {
        doNothing().when(driverService).deleteDriver(1L);

        mockMvc.perform(delete("/api/drivers/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteDriver_AssignedToVehicle_Returns409() throws Exception {
        doThrow(new DriverInUseException("Cannot delete driver because the driver is currently assigned to a vehicle."))
                .when(driverService).deleteDriver(1L);

        mockMvc.perform(delete("/api/drivers/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Cannot delete driver because the driver is currently assigned to a vehicle."));
    }

    @Test
    void deleteDriver_NotFound_Returns404() throws Exception {
        doThrow(new ResourceNotFoundException("Driver not found with id: 999"))
                .when(driverService).deleteDriver(999L);

        mockMvc.perform(delete("/api/drivers/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
