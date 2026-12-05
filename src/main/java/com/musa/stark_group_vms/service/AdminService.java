package com.musa.stark_group_vms.service;

import com.musa.stark_group_vms.dto.CreateAdminRequest;
import com.musa.stark_group_vms.dto.UpdateAdminRoleRequest;
import com.musa.stark_group_vms.dto.UserResponse;

import java.util.List;

public interface AdminService {

    UserResponse createAdmin(CreateAdminRequest request);

    List<UserResponse> getAllAdmins();

    UserResponse updateRole(Long userId, UpdateAdminRoleRequest request);

    void deleteAdmin(Long userId);
}
