package com.musa.stark_group_vms.security;

import com.musa.stark_group_vms.entity.User;
import com.musa.stark_group_vms.enums.Role;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String TEST_SECRET = "test-only-256-bit-jwt-signing-secret-key-at-least-32-bytes";

    private JwtService createJwtService(String secret, String issuer, long accessSeconds, String... profiles) {
        SecurityProperties props = new SecurityProperties();
        props.getJwt().setSecret(secret);
        props.getJwt().setIssuer(issuer);
        props.getJwt().setAccessTokenExpirationSeconds(accessSeconds);
        props.getJwt().setRefreshTokenExpirationSeconds(604800);

        MockEnvironment env = new MockEnvironment();
        if (profiles.length > 0) {
            env.setActiveProfiles(profiles);
        }

        JwtService service = new JwtService(props, env);
        service.init();
        return service;
    }

    @Test
    void generateAndValidateAccessToken_ValidToken_ReturnsClaims() {
        JwtService jwtService = createJwtService(TEST_SECRET, "fleetora-vms", 900);
        User user = User.builder()
                .id(42L)
                .email("admin@fleetora.local")
                .role(Role.SUPER_ADMIN)
                .build();

        String token = jwtService.generateAccessToken(user);
        Optional<JwtService.AccessTokenClaims> parsed = jwtService.parseAndValidateAccessToken(token);

        assertTrue(parsed.isPresent());
        assertEquals(42L, parsed.get().userId());
        assertEquals("admin@fleetora.local", parsed.get().email());
        assertEquals(Role.SUPER_ADMIN, parsed.get().role());
    }

    @Test
    void parseAndValidateAccessToken_ExpiredToken_ReturnsEmpty() {
        JwtService jwtService = createJwtService(TEST_SECRET, "fleetora-vms", -30);
        User user = User.builder().id(1L).email("a@b.com").role(Role.ADMIN).build();

        String expiredToken = jwtService.generateAccessToken(user);
        assertTrue(jwtService.parseAndValidateAccessToken(expiredToken).isEmpty());
    }

    @Test
    void parseAndValidateAccessToken_WrongIssuer_ReturnsEmpty() {
        JwtService issuerAService = createJwtService(TEST_SECRET, "other-issuer", 900);
        JwtService validatorService = createJwtService(TEST_SECRET, "fleetora-vms", 900);
        User user = User.builder().id(1L).email("a@b.com").role(Role.ADMIN).build();

        String tokenFromWrongIssuer = issuerAService.generateAccessToken(user);
        assertTrue(validatorService.parseAndValidateAccessToken(tokenFromWrongIssuer).isEmpty());
    }

    @Test
    void parseAndValidateAccessToken_TamperedSignature_ReturnsEmpty() {
        JwtService jwtService = createJwtService(TEST_SECRET, "fleetora-vms", 900);
        User user = User.builder().id(1L).email("a@b.com").role(Role.ADMIN).build();

        String token = jwtService.generateAccessToken(user);
        String tampered = token.substring(0, token.length() - 4) + "AAAA";
        assertTrue(jwtService.parseAndValidateAccessToken(tampered).isEmpty());
    }

    @Test
    void parseAndValidateAccessToken_WrongTokenType_ReturnsEmpty() {
        JwtService jwtService = createJwtService(TEST_SECRET, "fleetora-vms", 900);
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        Instant now = Instant.now();

        String nonAccessToken = Jwts.builder()
                .issuer("fleetora-vms")
                .subject("a@b.com")
                .claim("uid", 1L)
                .claim("role", "ADMIN")
                .claim("token_type", "refresh")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(300)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        assertTrue(jwtService.parseAndValidateAccessToken(nonAccessToken).isEmpty());
    }

    @Test
    void init_ProdProfileWithDevDefaultSecret_ThrowsIllegalState() {
        assertThrows(IllegalStateException.class, () ->
                createJwtService(SecurityProperties.DEV_DEFAULT_JWT_SECRET, "fleetora-vms", 900, "prod"));
    }

    @Test
    void init_ShortSecret_ThrowsIllegalState() {
        assertThrows(IllegalStateException.class, () ->
                createJwtService("too-short", "fleetora-vms", 900));
    }

    @Test
    void hashToken_ReturnsDeterministicSha256Hex() {
        JwtService jwtService = createJwtService(TEST_SECRET, "fleetora-vms", 900);
        String raw = jwtService.generateOpaqueRefreshToken();
        String hash1 = jwtService.hashToken(raw);
        String hash2 = jwtService.hashToken(raw);

        assertEquals(64, hash1.length());
        assertEquals(hash1, hash2);
        assertNotEquals(raw, hash1);
    }
}
