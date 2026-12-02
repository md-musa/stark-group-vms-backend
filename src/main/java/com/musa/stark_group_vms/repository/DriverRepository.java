package com.musa.stark_group_vms.repository;

import com.musa.stark_group_vms.dto.DriverStatusCountSummary;
import com.musa.stark_group_vms.entity.Driver;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface DriverRepository extends JpaRepository<Driver, Long>, JpaSpecificationExecutor<Driver> {

    boolean existsByLicenseNumber(String licenseNumber);

    boolean existsByLicenseNumberAndIdNot(String licenseNumber, Long id);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Long id);

    Optional<Driver> findByLicenseNumber(String licenseNumber);

    @Query("""
            SELECT new com.musa.stark_group_vms.dto.DriverStatusCountSummary(
                COUNT(d),
                COUNT(CASE WHEN d.status = com.musa.stark_group_vms.enums.DriverStatus.ACTIVE THEN 1 END),
                COUNT(CASE WHEN d.status = com.musa.stark_group_vms.enums.DriverStatus.INACTIVE THEN 1 END)
            )
            FROM Driver d
            """)
    DriverStatusCountSummary getDriverStatusSummary();
}
