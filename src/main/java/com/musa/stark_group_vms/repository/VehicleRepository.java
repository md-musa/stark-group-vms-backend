package com.musa.stark_group_vms.repository;

import com.musa.stark_group_vms.dto.VehicleStatusCountSummary;
import com.musa.stark_group_vms.entity.Vehicle;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, Long>, JpaSpecificationExecutor<Vehicle> {

    @Override
    @EntityGraph(attributePaths = "driver")
    Page<Vehicle> findAll(Specification<Vehicle> spec, Pageable pageable);

    boolean existsByVehicleNumber(String vehicleNumber);

    boolean existsByVehicleNumberAndIdNot(String vehicleNumber, Long id);

    Optional<Vehicle> findByVehicleNumber(String vehicleNumber);

    boolean existsByDriverId(Long driverId);

    @Query("""
            SELECT new com.musa.stark_group_vms.dto.VehicleStatusCountSummary(
                COUNT(v),
                COUNT(CASE WHEN v.status = com.musa.stark_group_vms.enums.VehicleStatus.ACTIVE THEN 1 END),
                COUNT(CASE WHEN v.status = com.musa.stark_group_vms.enums.VehicleStatus.INACTIVE THEN 1 END),
                COUNT(CASE WHEN v.status = com.musa.stark_group_vms.enums.VehicleStatus.MAINTENANCE THEN 1 END)
            )
            FROM Vehicle v
            """)
    VehicleStatusCountSummary getVehicleStatusSummary();
}
