package com.musa.stark_group_vms.integration;

import com.musa.stark_group_vms.dto.DashboardSummaryResponse;
import com.musa.stark_group_vms.dto.DocumentExpirySummaryResponse;
import com.musa.stark_group_vms.dto.MaintenanceSummaryResponse;
import com.musa.stark_group_vms.entity.Driver;
import com.musa.stark_group_vms.entity.MaintenanceRecord;
import com.musa.stark_group_vms.entity.Vehicle;
import com.musa.stark_group_vms.entity.VehicleDocument;
import com.musa.stark_group_vms.enums.DocumentType;
import com.musa.stark_group_vms.enums.DriverStatus;
import com.musa.stark_group_vms.enums.FuelType;
import com.musa.stark_group_vms.enums.VehicleStatus;
import com.musa.stark_group_vms.enums.VehicleType;
import com.musa.stark_group_vms.repository.DriverRepository;
import com.musa.stark_group_vms.repository.MaintenanceRecordRepository;
import com.musa.stark_group_vms.repository.VehicleDocumentRepository;
import com.musa.stark_group_vms.repository.VehicleRepository;
import com.musa.stark_group_vms.service.DashboardService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class DashboardIntegrationTest {

    @Autowired
    private DashboardService dashboardService;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private DriverRepository driverRepository;

    @Autowired
    private VehicleDocumentRepository vehicleDocumentRepository;

    @Autowired
    private MaintenanceRecordRepository maintenanceRecordRepository;

    @BeforeEach
    void setUp() {
        maintenanceRecordRepository.deleteAll();
        vehicleDocumentRepository.deleteAll();
        vehicleRepository.deleteAll();
        driverRepository.deleteAll();
    }

    @Test
    void emptyDatabase_ReturnsZerosInsteadOfNullsOrErrors() {
        DashboardSummaryResponse summary = dashboardService.getSummary();
        assertThat(summary.totalVehicles()).isZero();
        assertThat(summary.activeVehicles()).isZero();
        assertThat(summary.inactiveVehicles()).isZero();
        assertThat(summary.maintenanceVehicles()).isZero();
        assertThat(summary.totalDrivers()).isZero();
        assertThat(summary.expiredDocuments()).isZero();
        assertThat(summary.expiringSoonDocuments()).isZero();
        assertThat(summary.totalMaintenanceRecords()).isZero();
        assertThat(summary.totalMaintenanceCost()).isEqualByComparingTo(BigDecimal.ZERO);

        DocumentExpirySummaryResponse expiry = dashboardService.getDocumentExpirySummary();
        assertThat(expiry.expiredDocuments()).isZero();
        assertThat(expiry.expiringSoonDocuments()).isZero();
        assertThat(expiry.validDocuments()).isZero();
        assertThat(expiry.totalDocumentsWithExpiry()).isZero();

        MaintenanceSummaryResponse maintenance = dashboardService.getMaintenanceSummary();
        assertThat(maintenance.totalRecords()).isZero();
        assertThat(maintenance.totalCost()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(maintenance.currentMonthRecords()).isZero();
        assertThat(maintenance.currentMonthCost()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(maintenance.recentRecords()).isEmpty();
    }

    @Test
    void summaryCountsDocumentExpiryBoundariesAndMaintenanceTotals_Accurate() {
        Vehicle activeVehicle = vehicleRepository.save(Vehicle.builder()
                .vehicleNumber("dhaka-metro-ga-11-1111")
                .vehicleType(VehicleType.CAR)
                .brand("Toyota")
                .model("Corolla")
                .fuelType(FuelType.OCTANE)
                .status(VehicleStatus.ACTIVE)
                .build());

        vehicleRepository.save(Vehicle.builder()
                .vehicleNumber("dhaka-metro-ga-22-2222")
                .vehicleType(VehicleType.SUV)
                .brand("Mitsubishi")
                .model("Pajero")
                .fuelType(FuelType.DIESEL)
                .status(VehicleStatus.INACTIVE)
                .build());

        vehicleRepository.save(Vehicle.builder()
                .vehicleNumber("dhaka-metro-ga-33-3333")
                .vehicleType(VehicleType.VAN)
                .brand("Nissan")
                .model("Urvan")
                .fuelType(FuelType.DIESEL)
                .status(VehicleStatus.MAINTENANCE)
                .build());

        driverRepository.save(Driver.builder()
                .name("Active Driver")
                .phone("01711111111")
                .licenseNumber("dl-dash-1")
                .status(DriverStatus.ACTIVE)
                .build());

        driverRepository.save(Driver.builder()
                .name("Inactive Driver")
                .phone("01822222222")
                .licenseNumber("dl-dash-2")
                .status(DriverStatus.INACTIVE)
                .build());

        LocalDate today = LocalDate.now();
        // Expired: yesterday
        saveDoc(activeVehicle, "expired.pdf", today.minusDays(1));
        // Expiring soon boundaries: today (inclusive) and today + 30 (inclusive)
        saveDoc(activeVehicle, "expiring-today.pdf", today);
        saveDoc(activeVehicle, "expiring-day30.pdf", today.plusDays(30));
        // Valid: today + 31
        saveDoc(activeVehicle, "valid-day31.pdf", today.plusDays(31));
        // No expiry date: excluded from all expiry buckets
        saveDoc(activeVehicle, "no-expiry.pdf", null);

        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate monthEnd = today.withDayOfMonth(today.lengthOfMonth());
        LocalDate previousMonthDate = monthStart.minusDays(1);

        // 2 records in current month (including month start & month end boundaries) + 1 in previous month + 4 more recent
        saveMaintenance(activeVehicle, "Previous Month", previousMonthDate, new BigDecimal("5000.25"));
        saveMaintenance(activeVehicle, "Month Start Service", monthStart, new BigDecimal("1200.50"));
        saveMaintenance(activeVehicle, "Month End Service", monthEnd, new BigDecimal("2800.25"));

        DashboardSummaryResponse summary = dashboardService.getSummary();
        assertThat(summary.totalVehicles()).isEqualTo(3);
        assertThat(summary.activeVehicles()).isEqualTo(1);
        assertThat(summary.inactiveVehicles()).isEqualTo(1);
        assertThat(summary.maintenanceVehicles()).isEqualTo(1);
        assertThat(summary.totalDrivers()).isEqualTo(2);
        assertThat(summary.activeDrivers()).isEqualTo(1);
        assertThat(summary.inactiveDrivers()).isEqualTo(1);
        assertThat(summary.expiredDocuments()).isEqualTo(1);
        assertThat(summary.expiringSoonDocuments()).isEqualTo(2);
        assertThat(summary.totalMaintenanceRecords()).isEqualTo(3);
        assertThat(summary.totalMaintenanceCost()).isEqualByComparingTo("9001.00");

        DocumentExpirySummaryResponse expiry = dashboardService.getDocumentExpirySummary();
        assertThat(expiry.expiredDocuments()).isEqualTo(1);
        assertThat(expiry.expiringSoonDocuments()).isEqualTo(2);
        assertThat(expiry.validDocuments()).isEqualTo(1);
        assertThat(expiry.totalDocumentsWithExpiry()).isEqualTo(4);
        assertThat(expiry.expiringWindowDays()).isEqualTo(30);

        MaintenanceSummaryResponse maintenance = dashboardService.getMaintenanceSummary();
        assertThat(maintenance.totalRecords()).isEqualTo(3);
        assertThat(maintenance.totalCost()).isEqualByComparingTo("9001.00");
        assertThat(maintenance.currentMonthRecords()).isEqualTo(2);
        assertThat(maintenance.currentMonthCost()).isEqualByComparingTo("4000.75");
        assertThat(maintenance.currentMonthStart()).isEqualTo(monthStart);
        assertThat(maintenance.currentMonthEnd()).isEqualTo(monthEnd);
        assertThat(maintenance.recentRecords()).hasSize(3);
        assertThat(maintenance.recentRecords().getFirst().maintenanceType()).isEqualTo("Month End Service");

        for (int i = 1; i <= 4; i++) {
            saveMaintenance(activeVehicle, "Extra Service " + i, monthStart.plusDays(i), new BigDecimal("100.00"));
        }
        MaintenanceSummaryResponse cappedMaintenance = dashboardService.getMaintenanceSummary();
        assertThat(cappedMaintenance.totalRecords()).isEqualTo(7);
        assertThat(cappedMaintenance.recentRecords()).hasSize(5);
    }

    private void saveDoc(Vehicle vehicle, String fileName, LocalDate expiryDate) {
        vehicleDocumentRepository.save(VehicleDocument.builder()
                .vehicle(vehicle)
                .documentType(DocumentType.INSURANCE)
                .fileName(fileName)
                .filePath("vehicle-" + vehicle.getId() + "/" + fileName)
                .expiryDate(expiryDate)
                .build());
    }

    private void saveMaintenance(Vehicle vehicle, String type, LocalDate date, BigDecimal cost) {
        maintenanceRecordRepository.save(MaintenanceRecord.builder()
                .vehicle(vehicle)
                .maintenanceType(type)
                .maintenanceDate(date)
                .cost(cost)
                .build());
    }
}
