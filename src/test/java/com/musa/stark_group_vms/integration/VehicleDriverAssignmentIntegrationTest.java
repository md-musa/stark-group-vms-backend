package com.musa.stark_group_vms.integration;

import com.musa.stark_group_vms.dto.AssignDriverRequest;
import com.musa.stark_group_vms.dto.VehicleResponse;
import com.musa.stark_group_vms.entity.Driver;
import com.musa.stark_group_vms.entity.Vehicle;
import com.musa.stark_group_vms.enums.DriverStatus;
import com.musa.stark_group_vms.enums.FuelType;
import com.musa.stark_group_vms.enums.VehicleStatus;
import com.musa.stark_group_vms.enums.VehicleType;
import com.musa.stark_group_vms.exception.DriverInUseException;
import com.musa.stark_group_vms.exception.InvalidOperationException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import com.musa.stark_group_vms.repository.DriverRepository;
import com.musa.stark_group_vms.repository.VehicleRepository;
import com.musa.stark_group_vms.service.DriverService;
import com.musa.stark_group_vms.service.VehicleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class VehicleDriverAssignmentIntegrationTest {

    @Autowired
    private VehicleService vehicleService;

    @Autowired
    private DriverService driverService;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private DriverRepository driverRepository;

    private Vehicle vehicle;
    private Driver activeDriver1;
    private Driver activeDriver2;
    private Driver inactiveDriver;

    @BeforeEach
    void setUp() {
        vehicleRepository.deleteAll();
        driverRepository.deleteAll();

        vehicle = vehicleRepository.save(Vehicle.builder()
                .vehicleNumber("dhaka-metro-ga-55-1234")
                .vehicleType(VehicleType.MICROBUS)
                .brand("Toyota")
                .model("Hiace")
                .manufacturingYear(2021)
                .color("White")
                .fuelType(FuelType.OCTANE)
                .seatingCapacity(12)
                .status(VehicleStatus.AVAILABLE)
                .build());

        activeDriver1 = driverRepository.save(Driver.builder()
                .name("Abdul Karim")
                .phone("01711111111")
                .email("abdul@example.com")
                .licenseNumber("dl-assign-1")
                .licenseExpiryDate(LocalDate.of(2028, 12, 31))
                .status(DriverStatus.ACTIVE)
                .build());

        activeDriver2 = driverRepository.save(Driver.builder()
                .name("Jamal Uddin")
                .phone("01822222222")
                .email("jamal@example.com")
                .licenseNumber("dl-assign-2")
                .licenseExpiryDate(LocalDate.of(2029, 6, 30))
                .status(DriverStatus.ACTIVE)
                .build());

        inactiveDriver = driverRepository.save(Driver.builder()
                .name("Inactive Driver")
                .phone("01933333333")
                .licenseNumber("dl-assign-3")
                .status(DriverStatus.INACTIVE)
                .build());
    }

    @Test
    void assignDriver_ValidActiveDriver_AssignsAndAppearsInVehicleDetails() {
        VehicleResponse assigned = vehicleService.assignDriver(
                vehicle.getId(), new AssignDriverRequest(activeDriver1.getId())
        );

        assertThat(assigned.driver()).isNotNull();
        assertThat(assigned.driver().id()).isEqualTo(activeDriver1.getId());
        assertThat(assigned.driver().name()).isEqualTo("Abdul Karim");
        assertThat(assigned.driverName()).isEqualTo("Abdul Karim");
        assertThat(assigned.driverPhone()).isEqualTo("01711111111");

        VehicleResponse details = vehicleService.getVehicleById(vehicle.getId());
        assertThat(details.driver()).isNotNull();
        assertThat(details.driver().id()).isEqualTo(activeDriver1.getId());
        assertThat(details.driver().licenseNumber()).isEqualTo("dl-assign-1");

        Vehicle persisted = vehicleRepository.findById(vehicle.getId()).orElseThrow();
        assertThat(persisted.getDriver()).isNotNull();
        assertThat(persisted.getDriver().getId()).isEqualTo(activeDriver1.getId());
    }

    @Test
    void assignDriver_NonExistentDriver_Throws404() {
        assertThatThrownBy(() -> vehicleService.assignDriver(vehicle.getId(), new AssignDriverRequest(999999L)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Driver not found with id: 999999");
    }

    @Test
    void assignDriver_NonExistentVehicle_Throws404() {
        assertThatThrownBy(() -> vehicleService.assignDriver(999999L, new AssignDriverRequest(activeDriver1.getId())))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Vehicle not found with id: 999999");
    }

    @Test
    void assignDriver_InactiveDriver_Throws400AndDoesNotAssign() {
        assertThatThrownBy(() -> vehicleService.assignDriver(vehicle.getId(), new AssignDriverRequest(inactiveDriver.getId())))
                .isInstanceOf(InvalidOperationException.class)
                .hasMessageContaining("inactive driver");

        Vehicle persisted = vehicleRepository.findById(vehicle.getId()).orElseThrow();
        assertThat(persisted.getDriver()).isNull();
    }

    @Test
    void assignDriver_ChangeAssignedDriver_ReplacesDriverAndAllowsDeletingPreviousDriver() {
        vehicleService.assignDriver(vehicle.getId(), new AssignDriverRequest(activeDriver1.getId()));

        assertThatThrownBy(() -> driverService.deleteDriver(activeDriver1.getId()))
                .isInstanceOf(DriverInUseException.class);

        VehicleResponse changed = vehicleService.assignDriver(
                vehicle.getId(), new AssignDriverRequest(activeDriver2.getId())
        );

        assertThat(changed.driver()).isNotNull();
        assertThat(changed.driver().id()).isEqualTo(activeDriver2.getId());
        assertThat(changed.driver().name()).isEqualTo("Jamal Uddin");
        assertThat(changed.driverName()).isEqualTo("Jamal Uddin");

        driverService.deleteDriver(activeDriver1.getId());
        assertThat(driverRepository.existsById(activeDriver1.getId())).isFalse();
    }

    @Test
    void unassignDriver_ClearsDriverAndAllowsDriverDeletion() {
        vehicleService.assignDriver(vehicle.getId(), new AssignDriverRequest(activeDriver1.getId()));

        VehicleResponse unassigned = vehicleService.unassignDriver(vehicle.getId());

        assertThat(unassigned.driver()).isNull();
        assertThat(unassigned.driverName()).isNull();
        assertThat(unassigned.driverPhone()).isNull();

        Vehicle persisted = vehicleRepository.findById(vehicle.getId()).orElseThrow();
        assertThat(persisted.getDriver()).isNull();

        driverService.deleteDriver(activeDriver1.getId());
        assertThat(driverRepository.existsById(activeDriver1.getId())).isFalse();
    }
}
