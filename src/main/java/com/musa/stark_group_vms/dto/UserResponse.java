package com.musa.stark_group_vms.dto;

import com.musa.stark_group_vms.enums.Role;

import java.time.LocalDateTime;

public record UserResponse(
        Long id,
        String email,
        Role role,
        boolean enabled,
        LocalDateTime createdAt
) {
}
