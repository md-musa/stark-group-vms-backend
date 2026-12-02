package com.musa.stark_group_vms.repository;

import com.musa.stark_group_vms.dto.DocumentExpiryCounts;
import com.musa.stark_group_vms.entity.VehicleDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface VehicleDocumentRepository extends JpaRepository<VehicleDocument, Long>, JpaSpecificationExecutor<VehicleDocument> {

    List<VehicleDocument> findByVehicleId(Long vehicleId);

    List<VehicleDocument> findByVehicleIdOrderByUploadedAtDesc(Long vehicleId);

    @Query("""
            SELECT new com.musa.stark_group_vms.dto.DocumentExpiryCounts(
                COUNT(CASE WHEN d.expiryDate IS NOT NULL AND d.expiryDate < :today THEN 1 END),
                COUNT(CASE WHEN d.expiryDate IS NOT NULL AND d.expiryDate >= :today AND d.expiryDate <= :soonEnd THEN 1 END),
                COUNT(CASE WHEN d.expiryDate IS NOT NULL AND d.expiryDate > :soonEnd THEN 1 END)
            )
            FROM VehicleDocument d
            """)
    DocumentExpiryCounts getDocumentExpiryCounts(
            @Param("today") LocalDate today,
            @Param("soonEnd") LocalDate soonEnd
    );
}
