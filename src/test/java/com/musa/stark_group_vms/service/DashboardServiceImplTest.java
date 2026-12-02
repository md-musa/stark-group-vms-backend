package com.musa.stark_group_vms.service;

import com.musa.stark_group_vms.dto.DashboardSummaryResponse;
import com.musa.stark_group_vms.dto.DocumentExpiryCounts;
import com.musa.stark_group_vms.dto.DocumentExpirySummaryResponse;
import com.musa.stark_group_vms.dto.DriverStatusCountSummary;
import com.musa.stark_group_vms.dto.MaintenanceAggregateSummary;
import com.musa.stark_group_vms.dto.MaintenanceSummaryResponse;
import com.musa.stark_group_vms.dto.VehicleStatusCountSummary;
import com.musa.stark_group_vms.entity.MaintenanceRecord;
import com.musa.stark_group_vms.entity.Vehicle;
import com.musa.stark_group_vms.mapper.MaintenanceRecordMapper;
import com.musa.stark_group_vms.repository.DriverRepository;
import com.musa.stark_group_vms.repository.MaintenanceRecordRepository;
import com.musa.stark_group_vms.repository.VehicleDocumentRepository;
import com.musa.stark_group_vms.repository.VehicleRepository;
import com.musa.stark_group_vms.service.impl.DashboardServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceImplTest {

    @Mock
    private VehicleRepository vehicleRepository;

    @Mock
    private DriverRepository driverRepository;

    @Mock
    private VehicleDocumentRepository vehicleDocumentRepository;

    @Mock
    private MaintenanceRecordRepository maintenanceRecordRepository;

    private DashboardServiceImpl dashboardService;

    private final LocalDate fixedToday = LocalDate.of(2026, 12, 3);

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(
                Instant.parse("2026-12-03T10:00:00Z"),
                ZoneId.of("UTC")
        );
        dashboardService = new DashboardServiceImpl(
                vehicleRepository,
                driverRepository,
                vehicleDocumentRepository,
                maintenanceRecordRepository,
                new MaintenanceRecordMapper(),
                fixedClock
        );
    }

    @Test
    void getSummary_AggregatesAllFleetCounts() {
        when(vehicleRepository.getVehicleStatusSummary())
                .thenReturn(new VehicleStatusCountSummary(12L, 8L, 2L, 2L));
        when(driverRepository.getDriverStatusSummary())
                .thenReturn(new DriverStatusCountSummary(6L, 5L, 1L));
        when(vehicleDocumentRepository.getDocumentExpiryCounts(fixedToday, fixedToday.plusDays(30)))
                .thenReturn(new DocumentExpiryCounts(1L, 3L, 4L));
        when(maintenanceRecordRepository.getMaintenanceAggregateSummary(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), BigDecimal.ZERO))
                .thenReturn(new MaintenanceAggregateSummary(9L, new BigDecimal("42500.75"), 2L, new BigDecimal("7500.00")));

        DashboardSummaryResponse result = dashboardService.getSummary();

        assertThat(result.totalVehicles()).isEqualTo(12L);
        assertThat(result.activeVehicles()).isEqualTo(8L);
        assertThat(result.inactiveVehicles()).isEqualTo(2L);
        assertThat(result.maintenanceVehicles()).isEqualTo(2L);
        assertThat(result.totalDrivers()).isEqualTo(6L);
        assertThat(result.expiredDocuments()).isEqualTo(1L);
        assertThat(result.expiringSoonDocuments()).isEqualTo(3L);
        assertThat(result.totalMaintenanceRecords()).isEqualTo(9L);
        assertThat(result.totalMaintenanceCost()).isEqualByComparingTo("42500.75");
    }

    @Test
    void getDocumentExpirySummary_Uses30DayInclusiveWindow() {
        LocalDate expectedEnd = LocalDate.of(2027, 1, 2);
        when(vehicleDocumentRepository.getDocumentExpiryCounts(fixedToday, expectedEnd))
                .thenReturn(new DocumentExpiryCounts(2L, 5L, 8L));

        DocumentExpirySummaryResponse result = dashboardService.getDocumentExpirySummary();

        assertThat(result.expiredDocuments()).isEqualTo(2L);
        assertThat(result.expiringSoonDocuments()).isEqualTo(5L);
        assertThat(result.validDocuments()).isEqualTo(8L);
        assertThat(result.totalDocumentsWithExpiry()).isEqualTo(15L);
        assertThat(result.expiringWindowDays()).isEqualTo(30);
        assertThat(result.windowStartDate()).isEqualTo(fixedToday);
        assertThat(result.windowEndDate()).isEqualTo(expectedEnd);
    }

    @Test
    void getMaintenanceSummary_EmptyTables_ReturnsZeroTotalsAndEmptyRecentList() {
        LocalDate monthStart = LocalDate.of(2026, 12, 1);
        LocalDate monthEnd = LocalDate.of(2026, 12, 31);

        when(maintenanceRecordRepository.getMaintenanceAggregateSummary(monthStart, monthEnd, BigDecimal.ZERO))
                .thenReturn(new MaintenanceAggregateSummary(0L, null, 0L, null));
        when(maintenanceRecordRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));

        MaintenanceSummaryResponse result = dashboardService.getMaintenanceSummary();

        assertThat(result.totalRecords()).isZero();
        assertThat(result.totalCost()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.currentMonthRecords()).isZero();
        assertThat(result.currentMonthCost()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.currentMonthStart()).isEqualTo(monthStart);
        assertThat(result.currentMonthEnd()).isEqualTo(monthEnd);
        assertThat(result.recentRecords()).isEmpty();
    }

    @Test
    void getMaintenanceSummary_MapsRecentRecordsAndTotals() {
        LocalDate monthStart = LocalDate.of(2026, 12, 1);
        LocalDate monthEnd = LocalDate.of(2026, 12, 31);
        Vehicle vehicle = Vehicle.builder().id(1L).vehicleNumber("dhaka-metro-ga-11-1001").build();
        MaintenanceRecord record = MaintenanceRecord.builder()
                .id(10L)
                .vehicle(vehicle)
                .maintenanceType("Oil Change")
                .maintenanceDate(fixedToday)
                .cost(new BigDecimal("3000.00"))
                .createdAt(LocalDateTime.now())
                .build();

        when(maintenanceRecordRepository.getMaintenanceAggregateSummary(monthStart, monthEnd, BigDecimal.ZERO))
                .thenReturn(new MaintenanceAggregateSummary(4L, new BigDecimal("18000.00"), 1L, new BigDecimal("3000.00")));
        when(maintenanceRecordRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(record)));

        MaintenanceSummaryResponse result = dashboardService.getMaintenanceSummary();

        assertThat(result.totalRecords()).isEqualTo(4L);
        assertThat(result.totalCost()).isEqualByComparingTo("18000.00");
        assertThat(result.currentMonthRecords()).isEqualTo(1L);
        assertThat(result.currentMonthCost()).isEqualByComparingTo("3000.00");
        assertThat(result.recentRecords()).hasSize(1);
        assertThat(result.recentRecords().getFirst().vehicleNumber()).isEqualTo("dhaka-metro-ga-11-1001");
    }
}
