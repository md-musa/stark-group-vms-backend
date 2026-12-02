package com.musa.stark_group_vms.repository;

import com.musa.stark_group_vms.dto.MaintenanceAggregateSummary;
import com.musa.stark_group_vms.entity.MaintenanceRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MaintenanceRecordRepository extends JpaRepository<MaintenanceRecord, Long>, JpaSpecificationExecutor<MaintenanceRecord> {

    List<MaintenanceRecord> findByVehicleId(Long vehicleId);

    @EntityGraph(attributePaths = "vehicle")
    Page<MaintenanceRecord> findByVehicleId(Long vehicleId, Pageable pageable);

    @EntityGraph(attributePaths = "vehicle")
    Optional<MaintenanceRecord> findWithVehicleById(Long id);

    @Override
    @EntityGraph(attributePaths = "vehicle")
    Page<MaintenanceRecord> findAll(Pageable pageable);

    @Query("""
            SELECT new com.musa.stark_group_vms.dto.MaintenanceAggregateSummary(
                COUNT(m),
                SUM(m.cost),
                COUNT(CASE WHEN m.maintenanceDate >= :monthStart AND m.maintenanceDate <= :monthEnd THEN 1 END),
                SUM(CASE WHEN m.maintenanceDate >= :monthStart AND m.maintenanceDate <= :monthEnd THEN m.cost ELSE :zero END)
            )
            FROM MaintenanceRecord m
            """)
    MaintenanceAggregateSummary getMaintenanceAggregateSummary(
            @Param("monthStart") LocalDate monthStart,
            @Param("monthEnd") LocalDate monthEnd,
            @Param("zero") BigDecimal zero
    );
}
