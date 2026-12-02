package com.musa.stark_group_vms.integration;

import com.musa.stark_group_vms.dto.CreateMaintenanceRecordRequest;
import com.musa.stark_group_vms.dto.MaintenanceRecordResponse;
import com.musa.stark_group_vms.dto.PageResponse;
import com.musa.stark_group_vms.dto.UpdateMaintenanceRecordRequest;
import com.musa.stark_group_vms.entity.Vehicle;
import com.musa.stark_group_vms.enums.FuelType;
import com.musa.stark_group_vms.enums.VehicleStatus;
import com.musa.stark_group_vms.enums.VehicleType;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import com.musa.stark_group_vms.repository.MaintenanceRecordRepository;
import com.musa.stark_group_vms.repository.VehicleRepository;
import com.musa.stark_group_vms.service.MaintenanceRecordService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class MaintenanceRecordIntegrationTest {

    @Autowired
    private MaintenanceRecordService maintenanceRecordService;

    @Autowired
    private MaintenanceRecordRepository maintenanceRecordRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        maintenanceRecordRepository.deleteAll();
        vehicleRepository.deleteAll();

        vehicle = vehicleRepository.save(Vehicle.builder()
                .vehicleNumber("dhaka-metro-ga-44-5566")
                .vehicleType(VehicleType.MICROBUS)
                .brand("Toyota")
                .model("Hiace")
                .manufacturingYear(2021)
                .fuelType(FuelType.OCTANE)
                .status(VehicleStatus.AVAILABLE)
                .build());
    }

    @Test
    void createRetrieveSortUpdateAndDeleteMaintenanceRecord_Success() {
        MaintenanceRecordResponse older = maintenanceRecordService.createMaintenanceRecord(
                vehicle.getId(),
                new CreateMaintenanceRecordRequest(
                        "Oil Change",
                        LocalDate.of(2026, 1, 10),
                        new BigDecimal("3500.00"),
                        "Stark Workshop",
                        "Mobil BD",
                        "First service"
                )
        );

        MaintenanceRecordResponse newer = maintenanceRecordService.createMaintenanceRecord(
                vehicle.getId(),
                new CreateMaintenanceRecordRequest(
                        "Brake Replacement",
                        LocalDate.of(2026, 3, 20),
                        new BigDecimal("9250.75"),
                        "City Auto",
                        "Bosch BD",
                        "Front brake pads"
                )
        );

        Vehicle afterCreate = vehicleRepository.findById(vehicle.getId()).orElseThrow();
        assertThat(afterCreate.getStatus()).isEqualTo(VehicleStatus.AVAILABLE);

        PageResponse<MaintenanceRecordResponse> descHistory = maintenanceRecordService.getVehicleMaintenanceHistory(
                vehicle.getId(), 0, 10, "maintenanceDate", "DESC"
        );
        assertThat(descHistory.totalElements()).isEqualTo(2);
        assertThat(descHistory.content().get(0).id()).isEqualTo(newer.id());
        assertThat(descHistory.content().get(1).id()).isEqualTo(older.id());

        PageResponse<MaintenanceRecordResponse> ascHistory = maintenanceRecordService.getVehicleMaintenanceHistory(
                vehicle.getId(), 0, 1, "maintenanceDate", "ASC"
        );
        assertThat(ascHistory.totalPages()).isEqualTo(2);
        assertThat(ascHistory.content().getFirst().id()).isEqualTo(older.id());

        MaintenanceRecordResponse fetched = maintenanceRecordService.getMaintenanceRecordById(newer.id());
        assertThat(fetched.vehicleId()).isEqualTo(vehicle.getId());
        assertThat(fetched.vehicleNumber()).isEqualTo("dhaka-metro-ga-44-5566");
        assertThat(fetched.cost()).isEqualByComparingTo("9250.75");

        MaintenanceRecordResponse updated = maintenanceRecordService.updateMaintenanceRecord(
                newer.id(),
                new UpdateMaintenanceRecordRequest(
                        "Brake & Rotor Replacement",
                        LocalDate.of(2026, 3, 21),
                        new BigDecimal("11000.00"),
                        "City Auto",
                        "Bosch BD",
                        "Updated scope"
                )
        );
        assertThat(updated.vehicleId()).isEqualTo(vehicle.getId());
        assertThat(updated.maintenanceType()).isEqualTo("Brake & Rotor Replacement");
        assertThat(updated.cost()).isEqualByComparingTo("11000.00");

        maintenanceRecordService.deleteMaintenanceRecord(older.id());
        assertThat(maintenanceRecordRepository.existsById(older.id())).isFalse();
        assertThat(maintenanceRecordRepository.existsById(newer.id())).isTrue();

        Vehicle afterDelete = vehicleRepository.findById(vehicle.getId()).orElseThrow();
        assertThat(afterDelete.getStatus()).isEqualTo(VehicleStatus.AVAILABLE);
    }

    @Test
    void vehicleWithoutMaintenanceHistory_ReturnsEmptyPage() {
        PageResponse<MaintenanceRecordResponse> history = maintenanceRecordService.getVehicleMaintenanceHistory(
                vehicle.getId(), 0, 10, "maintenanceDate", "DESC"
        );

        assertThat(history.content()).isEmpty();
        assertThat(history.totalElements()).isZero();
    }

    @Test
    void nonexistentVehicleAndMaintenanceRecord_Throw404() {
        assertThatThrownBy(() -> maintenanceRecordService.createMaintenanceRecord(
                999999L,
                new CreateMaintenanceRecordRequest(
                        "Inspection", LocalDate.now(), BigDecimal.ZERO, null, null, null
                )
        )).isInstanceOf(ResourceNotFoundException.class);

        assertThatThrownBy(() -> maintenanceRecordService.getVehicleMaintenanceHistory(
                999999L, 0, 10, "maintenanceDate", "DESC"
        )).isInstanceOf(ResourceNotFoundException.class);

        assertThatThrownBy(() -> maintenanceRecordService.getMaintenanceRecordById(999999L))
                .isInstanceOf(ResourceNotFoundException.class);

        assertThatThrownBy(() -> maintenanceRecordService.deleteMaintenanceRecord(999999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
