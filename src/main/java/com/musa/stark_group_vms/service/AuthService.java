package com.musa.stark_group_vms.service;

import com.musa.stark_group_vms.dto.AuthResponse;
import com.musa.stark_group_vms.dto.LoginRequest;
import com.musa.stark_group_vms.dto.LogoutRequest;
import com.musa.stark_group_vms.dto.RefreshTokenRequest;
import com.musa.stark_group_vms.dto.UserResponse;

public interface AuthService {

    AuthResponse login(LoginRequest request, String clientIp);

    AuthResponse refresh(RefreshTokenRequest request);

    void logout(LogoutRequest request);

    UserResponse getCurrentUser(String email);
}
