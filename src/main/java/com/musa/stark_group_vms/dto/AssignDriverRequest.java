package com.musa.stark_group_vms.dto;

import jakarta.validation.constraints.NotNull;

public record AssignDriverRequest(
        @NotNull(message = "Driver ID must not be null")
        Long driverId
) {
}
