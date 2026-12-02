package com.musa.stark_group_vms.integration;

import com.musa.stark_group_vms.dto.CreateDriverRequest;
import com.musa.stark_group_vms.dto.DriverResponse;
import com.musa.stark_group_vms.dto.PageResponse;
import com.musa.stark_group_vms.dto.UpdateDriverRequest;
import com.musa.stark_group_vms.entity.Driver;
import com.musa.stark_group_vms.entity.Vehicle;
import com.musa.stark_group_vms.enums.DriverStatus;
import com.musa.stark_group_vms.enums.FuelType;
import com.musa.stark_group_vms.enums.VehicleStatus;
import com.musa.stark_group_vms.enums.VehicleType;
import com.musa.stark_group_vms.exception.DriverInUseException;
import com.musa.stark_group_vms.exception.DuplicateResourceException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import com.musa.stark_group_vms.repository.DriverRepository;
import com.musa.stark_group_vms.repository.VehicleRepository;
import com.musa.stark_group_vms.service.DriverService;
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
class DriverIntegrationTest {

    @Autowired
    private DriverService driverService;

    @Autowired
    private DriverRepository driverRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    private Driver driver1;
    private Driver driver2;

    @BeforeEach
    void setUp() {
        vehicleRepository.deleteAll();
        driverRepository.deleteAll();

        driver1 = driverRepository.save(Driver.builder()
                .name("Abdul Karim")
                .phone("01711111111")
                .email("abdul@example.com")
                .licenseNumber("dl-1001")
                .licenseExpiryDate(LocalDate.of(2028, 5, 1))
                .address("Dhaka")
                .status(DriverStatus.ACTIVE)
                .build());

        driver2 = driverRepository.save(Driver.builder()
                .name("Rahim Mia")
                .phone("01822222222")
                .email("rahim@example.com")
                .licenseNumber("dl-2002")
                .licenseExpiryDate(LocalDate.of(2027, 8, 15))
                .address("Chattogram")
                .status(DriverStatus.INACTIVE)
                .build());
    }

    @Test
    void createAndRetrieveDriver_Success() {
        CreateDriverRequest request = new CreateDriverRequest(
                "Jamal Uddin",
                "01933333333",
                "Jamal@Example.com",
                "DL-3003",
                LocalDate.of(2029, 1, 10),
                "Sylhet"
        );

        DriverResponse created = driverService.createDriver(request);

        assertThat(created.id()).isNotNull();
        assertThat(created.licenseNumber()).isEqualTo("dl-3003");
        assertThat(created.email()).isEqualTo("jamal@example.com");
        assertThat(created.status()).isEqualTo(DriverStatus.ACTIVE);

        DriverResponse fetched = driverService.getDriverById(created.id());
        assertThat(fetched.name()).isEqualTo("Jamal Uddin");
        assertThat(fetched.phone()).isEqualTo("01933333333");
    }

    @Test
    void createDriver_DuplicateLicenseCaseInsensitive_Throws409() {
        CreateDriverRequest request = new CreateDriverRequest(
                "Duplicate License Driver",
                "01944444444",
                null,
                "DL-1001",
                null,
                null
        );

        assertThatThrownBy(() -> driverService.createDriver(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("license number already exists");
    }

    @Test
    void getDrivers_PaginationSearchAndStatusFilter_Success() {
        PageResponse<DriverResponse> page0 = driverService.getDrivers(
                null, null, 0, 1, "name", "ASC"
        );
        assertThat(page0.content()).hasSize(1);
        assertThat(page0.totalElements()).isEqualTo(2);
        assertThat(page0.totalPages()).isEqualTo(2);
        assertThat(page0.content().getFirst().name()).isEqualTo("Abdul Karim");

        PageResponse<DriverResponse> searchResult = driverService.getDrivers(
                "rahim", DriverStatus.INACTIVE, 0, 10, "createdAt", "DESC"
        );
        assertThat(searchResult.content()).hasSize(1);
        assertThat(searchResult.content().getFirst().id()).isEqualTo(driver2.getId());
    }

    @Test
    void getDriverById_NonExistent_Throws404() {
        assertThatThrownBy(() -> driverService.getDriverById(999999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Driver not found with id: 999999");
    }

    @Test
    void updateDriver_SuccessAndPreservesStatusWhenNull() {
        UpdateDriverRequest request = new UpdateDriverRequest(
                "Abdul Karim Updated",
                "01755555555",
                "abdul.updated@example.com",
                "DL-1001",
                LocalDate.of(2030, 12, 31),
                "Banani, Dhaka",
                null
        );

        DriverResponse updated = driverService.updateDriver(driver1.getId(), request);

        assertThat(updated.name()).isEqualTo("Abdul Karim Updated");
        assertThat(updated.phone()).isEqualTo("01755555555");
        assertThat(updated.email()).isEqualTo("abdul.updated@example.com");
        assertThat(updated.status()).isEqualTo(DriverStatus.ACTIVE);
    }

    @Test
    void deleteDriver_Unassigned_Success() {
        driverService.deleteDriver(driver2.getId());

        assertThat(driverRepository.existsById(driver2.getId())).isFalse();
    }

    @Test
    void deleteDriver_AssignedToVehicle_ThrowsDriverInUseAndKeepsDriver() {
        vehicleRepository.save(Vehicle.builder()
                .vehicleNumber("dhaka-metro-ga-99-0001")
                .vehicleType(VehicleType.CAR)
                .brand("Toyota")
                .model("Corolla")
                .fuelType(FuelType.OCTANE)
                .status(VehicleStatus.AVAILABLE)
                .driver(driver1)
                .build());

        assertThatThrownBy(() -> driverService.deleteDriver(driver1.getId()))
                .isInstanceOf(DriverInUseException.class)
                .hasMessageContaining("currently assigned to a vehicle");

        assertThat(driverRepository.existsById(driver1.getId())).isTrue();
    }
}
