package com.musa.stark_group_vms.service;

import com.musa.stark_group_vms.dto.CreateMaintenanceRecordRequest;
import com.musa.stark_group_vms.dto.MaintenanceRecordResponse;
import com.musa.stark_group_vms.dto.PageResponse;
import com.musa.stark_group_vms.dto.UpdateMaintenanceRecordRequest;
import com.musa.stark_group_vms.entity.MaintenanceRecord;
import com.musa.stark_group_vms.entity.Vehicle;
import com.musa.stark_group_vms.enums.VehicleStatus;
import com.musa.stark_group_vms.exception.InvalidOperationException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import com.musa.stark_group_vms.mapper.MaintenanceRecordMapper;
import com.musa.stark_group_vms.repository.MaintenanceRecordRepository;
import com.musa.stark_group_vms.repository.VehicleRepository;
import com.musa.stark_group_vms.service.impl.MaintenanceRecordServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MaintenanceRecordServiceImplTest {

    @Mock
    private MaintenanceRecordRepository maintenanceRecordRepository;

    @Mock
    private VehicleRepository vehicleRepository;

    private MaintenanceRecordMapper maintenanceRecordMapper;
    private MaintenanceRecordServiceImpl maintenanceRecordService;

    private Vehicle sampleVehicle;
    private MaintenanceRecord sampleRecord;

    @BeforeEach
    void setUp() {
        maintenanceRecordMapper = new MaintenanceRecordMapper();
        maintenanceRecordService = new MaintenanceRecordServiceImpl(
                maintenanceRecordRepository,
                vehicleRepository,
                maintenanceRecordMapper
        );

        sampleVehicle = Vehicle.builder()
                .id(1L)
                .vehicleNumber("dhaka-metro-ga-11-2345")
                .status(VehicleStatus.AVAILABLE)
                .build();

        sampleRecord = MaintenanceRecord.builder()
                .id(10L)
                .vehicle(sampleVehicle)
                .maintenanceType("Oil Change")
                .maintenanceDate(LocalDate.of(2026, 3, 15))
                .cost(new BigDecimal("4500.50"))
                .workshop("Stark Auto")
                .vendor("Navana Parts")
                .notes("Routine oil change")
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    void createMaintenanceRecord_Success_DoesNotChangeVehicleStatus() {
        CreateMaintenanceRecordRequest request = new CreateMaintenanceRecordRequest(
                "  Oil Change  ",
                LocalDate.of(2026, 3, 15),
                new BigDecimal("4500.50"),
                "  Stark Auto  ",
                "  ",
                "Routine oil change"
        );

        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(sampleVehicle));
        when(maintenanceRecordRepository.save(any(MaintenanceRecord.class))).thenAnswer(inv -> {
            MaintenanceRecord saved = inv.getArgument(0);
            saved.setId(10L);
            saved.setCreatedAt(LocalDateTime.now());
            return saved;
        });

        MaintenanceRecordResponse result = maintenanceRecordService.createMaintenanceRecord(1L, request);

        assertThat(result.id()).isEqualTo(10L);
        assertThat(result.vehicleId()).isEqualTo(1L);
        assertThat(result.maintenanceType()).isEqualTo("Oil Change");
        assertThat(result.workshop()).isEqualTo("Stark Auto");
        assertThat(result.vendor()).isNull();
        assertThat(result.cost()).isEqualByComparingTo("4500.50");
        assertThat(sampleVehicle.getStatus()).isEqualTo(VehicleStatus.AVAILABLE);
    }

    @Test
    void createMaintenanceRecord_VehicleNotFound_Throws404() {
        CreateMaintenanceRecordRequest request = new CreateMaintenanceRecordRequest(
                "Oil Change", LocalDate.now(), new BigDecimal("100.00"), null, null, null
        );
        when(vehicleRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> maintenanceRecordService.createMaintenanceRecord(999L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Vehicle not found with id: 999");
    }

    @Test
    void getVehicleMaintenanceHistory_DefaultsToMaintenanceDateDesc() {
        Page<MaintenanceRecord> page = new PageImpl<>(
                List.of(sampleRecord), PageRequest.of(0, 10), 1L
        );
        when(vehicleRepository.existsById(1L)).thenReturn(true);
        when(maintenanceRecordRepository.findByVehicleId(eq(1L), any(Pageable.class))).thenReturn(page);

        PageResponse<MaintenanceRecordResponse> result = maintenanceRecordService.getVehicleMaintenanceHistory(
                1L, 0, 10, "maintenanceDate", "DESC"
        );

        assertThat(result.content()).hasSize(1);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(maintenanceRecordRepository).findByVehicleId(eq(1L), pageableCaptor.capture());
        Pageable captured = pageableCaptor.getValue();
        assertThat(captured.getSort().getOrderFor("maintenanceDate")).isNotNull();
        assertThat(captured.getSort().getOrderFor("maintenanceDate").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void getVehicleMaintenanceHistory_InvalidSortDirection_ThrowsInvalidOperationException() {
        when(vehicleRepository.existsById(1L)).thenReturn(true);

        assertThatThrownBy(() -> maintenanceRecordService.getVehicleMaintenanceHistory(
                1L, 0, 10, "maintenanceDate", "SIDEWAYS"
        )).isInstanceOf(InvalidOperationException.class);
    }

    @Test
    void getMaintenanceRecordById_Found_ReturnsResponse() {
        when(maintenanceRecordRepository.findWithVehicleById(10L)).thenReturn(Optional.of(sampleRecord));

        MaintenanceRecordResponse result = maintenanceRecordService.getMaintenanceRecordById(10L);

        assertThat(result.id()).isEqualTo(10L);
        assertThat(result.vehicleNumber()).isEqualTo("dhaka-metro-ga-11-2345");
    }

    @Test
    void updateMaintenanceRecord_PreservesVehicleAssociation() {
        UpdateMaintenanceRecordRequest request = new UpdateMaintenanceRecordRequest(
                "Brake Repair",
                LocalDate.of(2026, 3, 22),
                new BigDecimal("8000.00"),
                "New Workshop",
                "Bosch",
                "Replaced pads"
        );

        when(maintenanceRecordRepository.findWithVehicleById(10L)).thenReturn(Optional.of(sampleRecord));
        when(maintenanceRecordRepository.save(sampleRecord)).thenReturn(sampleRecord);

        MaintenanceRecordResponse result = maintenanceRecordService.updateMaintenanceRecord(10L, request);

        assertThat(result.vehicleId()).isEqualTo(1L);
        assertThat(result.maintenanceType()).isEqualTo("Brake Repair");
        assertThat(result.cost()).isEqualByComparingTo("8000.00");
        assertThat(sampleRecord.getVehicle()).isSameAs(sampleVehicle);
    }

    @Test
    void deleteMaintenanceRecord_Existing_Success() {
        when(maintenanceRecordRepository.findById(10L)).thenReturn(Optional.of(sampleRecord));

        maintenanceRecordService.deleteMaintenanceRecord(10L);

        verify(maintenanceRecordRepository).delete(sampleRecord);
        assertThat(sampleVehicle.getStatus()).isEqualTo(VehicleStatus.AVAILABLE);
    }

    @Test
    void deleteMaintenanceRecord_NotFound_Throws404() {
        when(maintenanceRecordRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> maintenanceRecordService.deleteMaintenanceRecord(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
