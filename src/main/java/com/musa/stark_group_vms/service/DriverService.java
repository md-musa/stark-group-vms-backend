package com.musa.stark_group_vms.service;

import com.musa.stark_group_vms.dto.CreateDriverRequest;
import com.musa.stark_group_vms.dto.DriverResponse;
import com.musa.stark_group_vms.dto.PageResponse;
import com.musa.stark_group_vms.dto.UpdateDriverRequest;
import com.musa.stark_group_vms.enums.DriverStatus;

public interface DriverService {

    DriverResponse createDriver(CreateDriverRequest request);

    PageResponse<DriverResponse> getDrivers(
            String search,
            DriverStatus status,
            int page,
            int size,
            String sortBy,
            String direction
    );

    DriverResponse getDriverById(Long id);

    DriverResponse updateDriver(Long id, UpdateDriverRequest request);

    void deleteDriver(Long id);
}
