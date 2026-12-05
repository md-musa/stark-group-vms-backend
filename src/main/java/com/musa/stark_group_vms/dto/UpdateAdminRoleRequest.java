package com.musa.stark_group_vms.dto;

import com.musa.stark_group_vms.enums.Role;
import jakarta.validation.constraints.NotNull;

public record UpdateAdminRoleRequest(
        @NotNull(message = "Role is required.")
        Role role
) {
}
