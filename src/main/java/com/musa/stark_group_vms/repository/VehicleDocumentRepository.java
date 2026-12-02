package com.musa.stark_group_vms.repository;

import com.musa.stark_group_vms.entity.VehicleDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface VehicleDocumentRepository extends JpaRepository<VehicleDocument, Long>, JpaSpecificationExecutor<VehicleDocument> {

    List<VehicleDocument> findByVehicleId(Long vehicleId);

    List<VehicleDocument> findByVehicleIdOrderByUploadedAtDesc(Long vehicleId);
}
