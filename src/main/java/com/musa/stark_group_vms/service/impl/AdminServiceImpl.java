package com.musa.stark_group_vms.service.impl;

import com.musa.stark_group_vms.dto.CreateAdminRequest;
import com.musa.stark_group_vms.dto.UpdateAdminRoleRequest;
import com.musa.stark_group_vms.dto.UserResponse;
import com.musa.stark_group_vms.entity.User;
import com.musa.stark_group_vms.enums.Role;
import com.musa.stark_group_vms.exception.DuplicateResourceException;
import com.musa.stark_group_vms.exception.InvalidOperationException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import com.musa.stark_group_vms.repository.UserRepository;
import com.musa.stark_group_vms.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {

    private static final Pattern STRONG_PASSWORD_PATTERN =
            Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z\\d\\s])\\S{8,128}$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Transactional
    public UserResponse createAdmin(CreateAdminRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("An admin account with this email already exists.");
        }

        if (!STRONG_PASSWORD_PATTERN.matcher(request.password()).matches()) {
            throw new InvalidOperationException(
                    "Password must be 8-128 characters and include uppercase, lowercase, digit, and special character."
            );
        }

        User admin = User.builder()
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(Role.ADMIN)
                .enabled(true)
                .build();

        User saved = userRepository.save(admin);
        return toUserResponse(saved);
    }

    @Override
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Transactional(readOnly = true)
    public List<UserResponse> getAllAdmins() {
        return userRepository.findAllByOrderByCreatedAtAsc()
                .stream()
                .map(this::toUserResponse)
                .toList();
    }

    @Override
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Transactional
    public UserResponse updateRole(Long userId, UpdateAdminRoleRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found with id: " + userId));

        if (user.getRole() == Role.SUPER_ADMIN && request.role() != Role.SUPER_ADMIN) {
            if (userRepository.countByRole(Role.SUPER_ADMIN) <= 1) {
                throw new InvalidOperationException("Cannot demote the last SUPER_ADMIN.");
            }
        }

        user.setRole(request.role());
        User saved = userRepository.save(user);
        return toUserResponse(saved);
    }

    @Override
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Transactional
    public void deleteAdmin(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found with id: " + userId));

        if (user.getRole() == Role.SUPER_ADMIN && userRepository.countByRole(Role.SUPER_ADMIN) <= 1) {
            throw new InvalidOperationException("Cannot delete the last SUPER_ADMIN.");
        }

        userRepository.delete(user);
    }

    private UserResponse toUserResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getRole(),
                user.isEnabled(),
                user.getCreatedAt()
        );
    }
}
