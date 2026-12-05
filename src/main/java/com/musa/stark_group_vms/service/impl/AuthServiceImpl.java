package com.musa.stark_group_vms.service.impl;

import com.musa.stark_group_vms.dto.AuthResponse;
import com.musa.stark_group_vms.dto.LoginRequest;
import com.musa.stark_group_vms.dto.LogoutRequest;
import com.musa.stark_group_vms.dto.RefreshTokenRequest;
import com.musa.stark_group_vms.dto.UserResponse;
import com.musa.stark_group_vms.entity.RefreshToken;
import com.musa.stark_group_vms.entity.User;
import com.musa.stark_group_vms.exception.InvalidTokenException;
import com.musa.stark_group_vms.exception.ResourceNotFoundException;
import com.musa.stark_group_vms.repository.RefreshTokenRepository;
import com.musa.stark_group_vms.repository.UserRepository;
import com.musa.stark_group_vms.security.JwtService;
import com.musa.stark_group_vms.security.LoginRateLimiterService;
import com.musa.stark_group_vms.security.SecurityProperties;
import com.musa.stark_group_vms.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final String INVALID_CREDENTIALS_MESSAGE = "Invalid email or password.";
    private static final String INVALID_REFRESH_TOKEN_MESSAGE = "Invalid or expired refresh token.";
    // Valid BCrypt hash used for constant-time work when email does not exist.
    private static final String DUMMY_BCRYPT_HASH =
            "$2a$10$7EqJtq98hPqEX7fNZaFWoOHi7fL6r6qS4fP0v6k0kU2u7mP8W1mQe";

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final SecurityProperties securityProperties;
    private final LoginRateLimiterService loginRateLimiterService;

    @Override
    @Transactional(noRollbackFor = BadCredentialsException.class)
    public AuthResponse login(LoginRequest request, String clientIp) {
        loginRateLimiterService.checkRateLimit(clientIp);

        String normalizedEmail = request.email().trim().toLowerCase();
        Optional<User> maybeUser = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (maybeUser.isEmpty()) {
            passwordEncoder.matches(request.password(), DUMMY_BCRYPT_HASH);
            throw new BadCredentialsException(INVALID_CREDENTIALS_MESSAGE);
        }

        User user = maybeUser.get();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        if (!user.isEnabled() || (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now))) {
            passwordEncoder.matches(request.password(), DUMMY_BCRYPT_HASH);
            throw new BadCredentialsException(INVALID_CREDENTIALS_MESSAGE);
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            int attempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(attempts);
            if (attempts >= securityProperties.getAuth().getMaxFailedAttempts()) {
                user.setLockedUntil(now.plusSeconds(securityProperties.getAuth().getLockoutSeconds()));
            }
            userRepository.save(user);
            throw new BadCredentialsException(INVALID_CREDENTIALS_MESSAGE);
        }

        if (user.getFailedLoginAttempts() > 0 || user.getLockedUntil() != null) {
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
            userRepository.save(user);
        }

        return issueTokensForUser(user, now);
    }

    @Override
    @Transactional(noRollbackFor = InvalidTokenException.class)
    public AuthResponse refresh(RefreshTokenRequest request) {
        String tokenHash = jwtService.hashToken(request.refreshToken().trim());
        RefreshToken existingToken = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new InvalidTokenException(INVALID_REFRESH_TOKEN_MESSAGE));

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        if (existingToken.isRevoked()) {
            refreshTokenRepository.revokeAllActiveByUser(existingToken.getUser(), now);
            throw new InvalidTokenException(INVALID_REFRESH_TOKEN_MESSAGE);
        }

        if (existingToken.getExpiresAt().isBefore(now)) {
            existingToken.setRevoked(true);
            existingToken.setRevokedAt(now);
            refreshTokenRepository.save(existingToken);
            throw new InvalidTokenException(INVALID_REFRESH_TOKEN_MESSAGE);
        }

        User user = existingToken.getUser();
        if (!user.isEnabled() || (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now))) {
            throw new InvalidTokenException(INVALID_REFRESH_TOKEN_MESSAGE);
        }

        String newRawRefreshToken = jwtService.generateOpaqueRefreshToken();
        String newTokenHash = jwtService.hashToken(newRawRefreshToken);

        existingToken.setRevoked(true);
        existingToken.setRevokedAt(now);
        existingToken.setReplacedByTokenHash(newTokenHash);
        refreshTokenRepository.save(existingToken);

        RefreshToken rotatedToken = RefreshToken.builder()
                .user(user)
                .tokenHash(newTokenHash)
                .expiresAt(now.plusSeconds(jwtService.getRefreshTokenExpirationSeconds()))
                .revoked(false)
                .build();
        refreshTokenRepository.save(rotatedToken);

        String accessToken = jwtService.generateAccessToken(user);
        return new AuthResponse(
                accessToken,
                newRawRefreshToken,
                "Bearer",
                jwtService.getAccessTokenExpirationSeconds(),
                toUserResponse(user)
        );
    }

    @Override
    @Transactional(noRollbackFor = InvalidTokenException.class)
    public void logout(LogoutRequest request) {
        String tokenHash = jwtService.hashToken(request.refreshToken().trim());
        RefreshToken existingToken = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new InvalidTokenException(INVALID_REFRESH_TOKEN_MESSAGE));

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (existingToken.isRevoked() || existingToken.getExpiresAt().isBefore(now)) {
            throw new InvalidTokenException(INVALID_REFRESH_TOKEN_MESSAGE);
        }

        existingToken.setRevoked(true);
        existingToken.setRevokedAt(now);
        refreshTokenRepository.save(existingToken);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String email) {
        User user = userRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return toUserResponse(user);
    }

    private AuthResponse issueTokensForUser(User user, LocalDateTime now) {
        String accessToken = jwtService.generateAccessToken(user);
        String rawRefreshToken = jwtService.generateOpaqueRefreshToken();

        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .tokenHash(jwtService.hashToken(rawRefreshToken))
                .expiresAt(now.plusSeconds(jwtService.getRefreshTokenExpirationSeconds()))
                .revoked(false)
                .build();
        refreshTokenRepository.save(refreshToken);

        return new AuthResponse(
                accessToken,
                rawRefreshToken,
                "Bearer",
                jwtService.getAccessTokenExpirationSeconds(),
                toUserResponse(user)
        );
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
