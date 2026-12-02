package com.musa.stark_group_vms.service;

import com.musa.stark_group_vms.dto.CreateDriverRequest;
import com.musa.stark_group_vms.dto.DriverResponse;
import com.musa.stark_group_vms.dto.PageResponse;
import com.musa.stark_group_vms.dto.UpdateDriverRequest;
import com.musa.stark_group_vms.entity.Driver;
import com.musa.stark_group_vms.enums.DriverStatus;
import com.musa.stark_group_vms.exception.DriverInUseException;
import com.musa.stark_group_vms.exception.DuplicateResourceException;
import com.musa.stark_group_vms.exception.InvalidOperationException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import com.musa.stark_group_vms.mapper.DriverMapper;
import com.musa.stark_group_vms.repository.DriverRepository;
import com.musa.stark_group_vms.repository.VehicleRepository;
import com.musa.stark_group_vms.service.impl.DriverServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DriverServiceImplTest {

    @Mock
    private DriverRepository driverRepository;

    @Mock
    private VehicleRepository vehicleRepository;

    @Mock
    private DriverMapper driverMapper;

    @InjectMocks
    private DriverServiceImpl driverService;

    private CreateDriverRequest createRequest;
    private Driver sampleDriver;
    private DriverResponse sampleResponse;

    @BeforeEach
    void setUp() {
        createRequest = new CreateDriverRequest(
                "Karim Uddin",
                "01712345678",
                "KARIM@Example.com",
                "DL-2026-0001",
                LocalDate.of(2028, 12, 31),
                "Dhaka"
        );

        sampleDriver = Driver.builder()
                .id(1L)
                .name("Karim Uddin")
                .phone("01712345678")
                .email("karim@example.com")
                .licenseNumber("dl-2026-0001")
                .licenseExpiryDate(LocalDate.of(2028, 12, 31))
                .address("Dhaka")
                .status(DriverStatus.ACTIVE)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        sampleResponse = new DriverResponse(
                1L,
                "Karim Uddin",
                "01712345678",
                "karim@example.com",
                "dl-2026-0001",
                LocalDate.of(2028, 12, 31),
                "Dhaka",
                DriverStatus.ACTIVE,
                sampleDriver.getCreatedAt(),
                sampleDriver.getUpdatedAt()
        );
    }

    @Test
    void createDriver_Success() {
        when(driverRepository.existsByLicenseNumber("dl-2026-0001")).thenReturn(false);
        when(driverRepository.existsByEmail("karim@example.com")).thenReturn(false);
        when(driverMapper.toEntity(createRequest, "dl-2026-0001", "karim@example.com")).thenReturn(sampleDriver);
        when(driverRepository.save(sampleDriver)).thenReturn(sampleDriver);
        when(driverMapper.toResponse(sampleDriver)).thenReturn(sampleResponse);

        DriverResponse result = driverService.createDriver(createRequest);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.licenseNumber()).isEqualTo("dl-2026-0001");
        assertThat(result.email()).isEqualTo("karim@example.com");
    }

    @Test
    void createDriver_DuplicateLicenseNumber_ThrowsDuplicateResourceException() {
        when(driverRepository.existsByLicenseNumber("dl-2026-0001")).thenReturn(true);

        assertThatThrownBy(() -> driverService.createDriver(createRequest))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("A driver with this license number already exists.");
    }

    @Test
    void createDriver_DuplicateEmail_ThrowsDuplicateResourceException() {
        when(driverRepository.existsByLicenseNumber("dl-2026-0001")).thenReturn(false);
        when(driverRepository.existsByEmail("karim@example.com")).thenReturn(true);

        assertThatThrownBy(() -> driverService.createDriver(createRequest))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("A driver with this email already exists.");
    }

    @Test
    @SuppressWarnings("unchecked")
    void getDrivers_ResolvesSnakeCaseSortField() {
        Page<Driver> page = new PageImpl<>(List.of(sampleDriver), PageRequest.of(0, 10), 1L);
        when(driverRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);
        when(driverMapper.toResponse(sampleDriver)).thenReturn(sampleResponse);

        PageResponse<DriverResponse> result = driverService.getDrivers(
                null, null, 0, 10, "license_number", "ASC"
        );

        assertThat(result.content()).hasSize(1);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(driverRepository).findAll(any(Specification.class), pageableCaptor.capture());
        Pageable captured = pageableCaptor.getValue();
        assertThat(captured.getSort().getOrderFor("licenseNumber")).isNotNull();
        assertThat(captured.getSort().getOrderFor("licenseNumber").getDirection()).isEqualTo(Sort.Direction.ASC);
    }

    @Test
    void getDrivers_InvalidSortField_ThrowsInvalidOperationException() {
        assertThatThrownBy(() -> driverService.getDrivers(null, null, 0, 10, "unknown", "DESC"))
                .isInstanceOf(InvalidOperationException.class)
                .hasMessageContaining("Invalid sortBy field");
    }

    @Test
    void getDriverById_Found_ReturnsResponse() {
        when(driverRepository.findById(1L)).thenReturn(Optional.of(sampleDriver));
        when(driverMapper.toResponse(sampleDriver)).thenReturn(sampleResponse);

        DriverResponse result = driverService.getDriverById(1L);

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.name()).isEqualTo("Karim Uddin");
    }

    @Test
    void getDriverById_NotFound_ThrowsResourceNotFoundException() {
        when(driverRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> driverService.getDriverById(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Driver not found with id: 999");
    }

    @Test
    void updateDriver_Success() {
        UpdateDriverRequest updateRequest = new UpdateDriverRequest(
                "Karim Updated",
                "01799999999",
                "  ",
                "DL-2026-0002",
                LocalDate.of(2029, 1, 1),
                "Sylhet",
                DriverStatus.INACTIVE
        );

        when(driverRepository.findById(1L)).thenReturn(Optional.of(sampleDriver));
        when(driverRepository.existsByLicenseNumberAndIdNot("dl-2026-0002", 1L)).thenReturn(false);
        when(driverRepository.save(sampleDriver)).thenReturn(sampleDriver);
        when(driverMapper.toResponse(sampleDriver)).thenReturn(sampleResponse);

        DriverResponse result = driverService.updateDriver(1L, updateRequest);

        assertThat(result).isNotNull();
        verify(driverMapper).updateEntity(eq(sampleDriver), eq(updateRequest), eq("dl-2026-0002"), eq(null));
        verify(driverRepository).save(sampleDriver);
    }

    @Test
    void updateDriver_DuplicateLicense_ThrowsDuplicateResourceException() {
        UpdateDriverRequest updateRequest = new UpdateDriverRequest(
                "Karim Updated",
                "01799999999",
                null,
                "DL-2026-0099",
                null,
                null,
                DriverStatus.ACTIVE
        );

        when(driverRepository.findById(1L)).thenReturn(Optional.of(sampleDriver));
        when(driverRepository.existsByLicenseNumberAndIdNot("dl-2026-0099", 1L)).thenReturn(true);

        assertThatThrownBy(() -> driverService.updateDriver(1L, updateRequest))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("A driver with this license number already exists.");
    }

    @Test
    void deleteDriver_Unassigned_Success() {
        when(driverRepository.findById(1L)).thenReturn(Optional.of(sampleDriver));
        when(vehicleRepository.existsByDriverId(1L)).thenReturn(false);

        driverService.deleteDriver(1L);

        verify(driverRepository).delete(sampleDriver);
    }

    @Test
    void deleteDriver_AssignedToVehicle_ThrowsDriverInUseException() {
        when(driverRepository.findById(1L)).thenReturn(Optional.of(sampleDriver));
        when(vehicleRepository.existsByDriverId(1L)).thenReturn(true);

        assertThatThrownBy(() -> driverService.deleteDriver(1L))
                .isInstanceOf(DriverInUseException.class)
                .hasMessageContaining("currently assigned to a vehicle");

        verify(driverRepository, never()).delete(any(Driver.class));
    }
}
