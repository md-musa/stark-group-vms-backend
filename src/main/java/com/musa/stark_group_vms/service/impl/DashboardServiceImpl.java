package com.musa.stark_group_vms.service.impl;

import com.musa.stark_group_vms.dto.DashboardSummaryResponse;
import com.musa.stark_group_vms.dto.DocumentExpiryCounts;
import com.musa.stark_group_vms.dto.DocumentExpirySummaryResponse;
import com.musa.stark_group_vms.dto.DriverStatusCountSummary;
import com.musa.stark_group_vms.dto.MaintenanceAggregateSummary;
import com.musa.stark_group_vms.dto.MaintenanceRecordResponse;
import com.musa.stark_group_vms.dto.MaintenanceSummaryResponse;
import com.musa.stark_group_vms.dto.VehicleStatusCountSummary;
import com.musa.stark_group_vms.mapper.MaintenanceRecordMapper;
import com.musa.stark_group_vms.repository.DriverRepository;
import com.musa.stark_group_vms.repository.MaintenanceRecordRepository;
import com.musa.stark_group_vms.repository.VehicleDocumentRepository;
import com.musa.stark_group_vms.repository.VehicleRepository;
import com.musa.stark_group_vms.service.DashboardService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
public class DashboardServiceImpl implements DashboardService {

    private static final int EXPIRING_WINDOW_DAYS = 30;
    private static final int RECENT_MAINTENANCE_LIMIT = 5;

    private final VehicleRepository vehicleRepository;
    private final DriverRepository driverRepository;
    private final VehicleDocumentRepository vehicleDocumentRepository;
    private final MaintenanceRecordRepository maintenanceRecordRepository;
    private final MaintenanceRecordMapper maintenanceRecordMapper;
    private final Clock clock;

    @Autowired
    public DashboardServiceImpl(
            VehicleRepository vehicleRepository,
            DriverRepository driverRepository,
            VehicleDocumentRepository vehicleDocumentRepository,
            MaintenanceRecordRepository maintenanceRecordRepository,
            MaintenanceRecordMapper maintenanceRecordMapper
    ) {
        this(
                vehicleRepository,
                driverRepository,
                vehicleDocumentRepository,
                maintenanceRecordRepository,
                maintenanceRecordMapper,
                Clock.systemDefaultZone()
        );
    }

    public DashboardServiceImpl(
            VehicleRepository vehicleRepository,
            DriverRepository driverRepository,
            VehicleDocumentRepository vehicleDocumentRepository,
            MaintenanceRecordRepository maintenanceRecordRepository,
            MaintenanceRecordMapper maintenanceRecordMapper,
            Clock clock
    ) {
        this.vehicleRepository = vehicleRepository;
        this.driverRepository = driverRepository;
        this.vehicleDocumentRepository = vehicleDocumentRepository;
        this.maintenanceRecordRepository = maintenanceRecordRepository;
        this.maintenanceRecordMapper = maintenanceRecordMapper;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary() {
        LocalDate today = LocalDate.now(clock);
        LocalDate soonEnd = today.plusDays(EXPIRING_WINDOW_DAYS);
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate monthEnd = today.withDayOfMonth(today.lengthOfMonth());

        VehicleStatusCountSummary vehicleSummary = vehicleRepository.getVehicleStatusSummary();
        DriverStatusCountSummary driverSummary = driverRepository.getDriverStatusSummary();
        DocumentExpiryCounts documentCounts = vehicleDocumentRepository.getDocumentExpiryCounts(today, soonEnd);
        MaintenanceAggregateSummary maintenanceSummary = maintenanceRecordRepository.getMaintenanceAggregateSummary(
                monthStart, monthEnd, BigDecimal.ZERO
        );

        return new DashboardSummaryResponse(
                vehicleSummary.totalVehicles(),
                vehicleSummary.activeVehicles(),
                vehicleSummary.inactiveVehicles(),
                vehicleSummary.maintenanceVehicles(),
                driverSummary.totalDrivers(),
                driverSummary.activeDrivers(),
                driverSummary.inactiveDrivers(),
                documentCounts.expiredDocuments(),
                documentCounts.expiringSoonDocuments(),
                maintenanceSummary.totalRecords(),
                maintenanceSummary.totalCost()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentExpirySummaryResponse getDocumentExpirySummary() {
        LocalDate today = LocalDate.now(clock);
        LocalDate soonEnd = today.plusDays(EXPIRING_WINDOW_DAYS);

        DocumentExpiryCounts counts = vehicleDocumentRepository.getDocumentExpiryCounts(today, soonEnd);
        long totalWithExpiry = counts.expiredDocuments() + counts.expiringSoonDocuments() + counts.validDocuments();

        return new DocumentExpirySummaryResponse(
                counts.expiredDocuments(),
                counts.expiringSoonDocuments(),
                counts.validDocuments(),
                totalWithExpiry,
                EXPIRING_WINDOW_DAYS,
                today,
                soonEnd
        );
    }

    @Override
    @Transactional(readOnly = true)
    public MaintenanceSummaryResponse getMaintenanceSummary() {
        LocalDate today = LocalDate.now(clock);
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate monthEnd = today.withDayOfMonth(today.lengthOfMonth());

        MaintenanceAggregateSummary summary = maintenanceRecordRepository.getMaintenanceAggregateSummary(
                monthStart, monthEnd, BigDecimal.ZERO
        );

        PageRequest recentPageable = PageRequest.of(
                0,
                RECENT_MAINTENANCE_LIMIT,
                Sort.by(Sort.Direction.DESC, "maintenanceDate")
                        .and(Sort.by(Sort.Direction.DESC, "createdAt"))
                        .and(Sort.by(Sort.Direction.DESC, "id"))
        );

        List<MaintenanceRecordResponse> recentRecords = maintenanceRecordRepository.findAll(recentPageable)
                .getContent()
                .stream()
                .map(maintenanceRecordMapper::toResponse)
                .toList();

        return new MaintenanceSummaryResponse(
                summary.totalRecords(),
                summary.totalCost(),
                summary.currentMonthRecords(),
                summary.currentMonthCost(),
                monthStart,
                monthEnd,
                recentRecords
        );
    }
}
