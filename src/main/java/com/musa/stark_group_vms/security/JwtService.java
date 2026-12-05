package com.musa.stark_group_vms.security;

import com.musa.stark_group_vms.entity.User;
import com.musa.stark_group_vms.enums.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Service
public class JwtService {

    private static final String CLAIM_UID = "uid";
    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_TOKEN_TYPE = "token_type";
    private static final String TOKEN_TYPE_ACCESS = "access";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final SecurityProperties securityProperties;
    private final Environment environment;
    private SecretKey signingKey;

    public JwtService(SecurityProperties securityProperties, Environment environment) {
        this.securityProperties = securityProperties;
        this.environment = environment;
    }

    @PostConstruct
    void init() {
        String secret = securityProperties.getJwt().getSecret();
        boolean isProd = environment.acceptsProfiles(Profiles.of("prod"));

        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET must be configured.");
        }
        if (isProd && SecurityProperties.DEV_DEFAULT_JWT_SECRET.equals(secret)) {
            throw new IllegalStateException("Production profile requires an explicit JWT_SECRET; demo defaults are not allowed.");
        }

        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 bytes (256 bits).");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateAccessToken(User user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(securityProperties.getJwt().getAccessTokenExpirationSeconds());

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer(securityProperties.getJwt().getIssuer())
                .subject(user.getEmail())
                .claim(CLAIM_UID, user.getId())
                .claim(CLAIM_ROLE, user.getRole().name())
                .claim(CLAIM_TOKEN_TYPE, TOKEN_TYPE_ACCESS)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public Optional<AccessTokenClaims> parseAndValidateAccessToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(securityProperties.getJwt().getIssuer())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            String tokenType = claims.get(CLAIM_TOKEN_TYPE, String.class);
            if (!TOKEN_TYPE_ACCESS.equals(tokenType)) {
                return Optional.empty();
            }

            String email = claims.getSubject();
            Number uidNumber = claims.get(CLAIM_UID, Number.class);
            String roleName = claims.get(CLAIM_ROLE, String.class);
            if (email == null || email.isBlank() || uidNumber == null || roleName == null) {
                return Optional.empty();
            }

            Role role = Role.valueOf(roleName);
            return Optional.of(new AccessTokenClaims(uidNumber.longValue(), email, role));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public String generateOpaqueRefreshToken() {
        byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    public String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    public long getAccessTokenExpirationSeconds() {
        return securityProperties.getJwt().getAccessTokenExpirationSeconds();
    }

    public long getRefreshTokenExpirationSeconds() {
        return securityProperties.getJwt().getRefreshTokenExpirationSeconds();
    }

    public record AccessTokenClaims(Long userId, String email, Role role) {
    }
}
