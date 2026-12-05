package com.musa.stark_group_vms.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.musa.stark_group_vms.dto.CreateAdminRequest;
import com.musa.stark_group_vms.dto.LoginRequest;
import com.musa.stark_group_vms.dto.LogoutRequest;
import com.musa.stark_group_vms.dto.RefreshTokenRequest;
import com.musa.stark_group_vms.dto.UpdateAdminRoleRequest;
import com.musa.stark_group_vms.entity.RefreshToken;
import com.musa.stark_group_vms.entity.User;
import com.musa.stark_group_vms.enums.Role;
import com.musa.stark_group_vms.repository.RefreshTokenRepository;
import com.musa.stark_group_vms.repository.UserRepository;
import com.musa.stark_group_vms.security.JwtService;
import com.musa.stark_group_vms.security.LoginRateLimiterService;
import com.musa.stark_group_vms.security.SecurityProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "cors.allowed-origins=*")
@AutoConfigureMockMvc
class AuthAndSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private LoginRateLimiterService loginRateLimiterService;

    @Autowired
    private SecurityProperties securityProperties;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @BeforeEach
    void setUp() {
        loginRateLimiterService.reset();
        resetNonBootstrapState();
    }

    @AfterEach
    void tearDown() {
        loginRateLimiterService.reset();
        resetNonBootstrapState();
    }

    private void resetNonBootstrapState() {
        refreshTokenRepository.deleteAll();
        userRepository.findAll().stream()
                .filter(u -> !SecurityProperties.DEV_BOOTSTRAP_EMAIL.equalsIgnoreCase(u.getEmail()))
                .forEach(userRepository::delete);

        userRepository.findByEmailIgnoreCase(SecurityProperties.DEV_BOOTSTRAP_EMAIL).ifPresent(superAdmin -> {
            superAdmin.setFailedLoginAttempts(0);
            superAdmin.setLockedUntil(null);
            superAdmin.setEnabled(true);
            superAdmin.setRole(Role.SUPER_ADMIN);
            superAdmin.setPasswordHash(passwordEncoder.encode(SecurityProperties.DEV_BOOTSTRAP_PASSWORD));
            userRepository.save(superAdmin);
        });
    }

    private JsonNode loginAs(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    @Test
    void bootstrap_InitializesSuperAdminWithBcryptHash() {
        User superAdmin = userRepository.findByEmailIgnoreCase(SecurityProperties.DEV_BOOTSTRAP_EMAIL)
                .orElseThrow();

        assertEquals(Role.SUPER_ADMIN, superAdmin.getRole());
        assertTrue(superAdmin.isEnabled());
        assertNotEquals(SecurityProperties.DEV_BOOTSTRAP_PASSWORD, superAdmin.getPasswordHash());
        assertTrue(passwordEncoder.matches(SecurityProperties.DEV_BOOTSTRAP_PASSWORD, superAdmin.getPasswordHash()));
    }

    @Test
    void login_ValidCredentials_ReturnsTokensAndStoresHashedRefreshToken() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest(SecurityProperties.DEV_BOOTSTRAP_EMAIL, SecurityProperties.DEV_BOOTSTRAP_PASSWORD)
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").value(securityProperties.getJwt().getAccessTokenExpirationSeconds()))
                .andExpect(jsonPath("$.user.email").value(SecurityProperties.DEV_BOOTSTRAP_EMAIL))
                .andExpect(jsonPath("$.user.role").value("SUPER_ADMIN"))
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        String rawRefreshToken = json.get("refreshToken").asText();
        String expectedHash = jwtService.hashToken(rawRefreshToken);

        RefreshToken stored = refreshTokenRepository.findByTokenHash(expectedHash).orElseThrow();
        assertFalse(stored.isRevoked());
        assertNotEquals(rawRefreshToken, stored.getTokenHash());
        assertTrue(refreshTokenRepository.findByTokenHash(rawRefreshToken).isEmpty());
    }

    @Test
    void login_WrongPasswordOrUnknownEmail_ReturnsIdenticalGenericUnauthorizedError() throws Exception {
        MvcResult wrongPasswordResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest(SecurityProperties.DEV_BOOTSTRAP_EMAIL, "WrongPassword!1")
                        )))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid email or password."))
                .andReturn();

        MvcResult unknownEmailResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest("nobody@fleetora.local", "WrongPassword!1")
                        )))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid email or password."))
                .andReturn();

        JsonNode wrongJson = objectMapper.readTree(wrongPasswordResult.getResponse().getContentAsString());
        JsonNode unknownJson = objectMapper.readTree(unknownEmailResult.getResponse().getContentAsString());
        assertEquals(wrongJson.get("message").asText(), unknownJson.get("message").asText());
    }

    @Test
    void me_RequiresAuthenticationAndReturnsCurrentUser() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        JsonNode login = loginAs(SecurityProperties.DEV_BOOTSTRAP_EMAIL, SecurityProperties.DEV_BOOTSTRAP_PASSWORD);
        String accessToken = login.get("accessToken").asText();

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(SecurityProperties.DEV_BOOTSTRAP_EMAIL))
                .andExpect(jsonPath("$.role").value("SUPER_ADMIN"));
    }

    @Test
    void refresh_RotatesTokenInvalidatesPreviousAndRevokesOnReuse() throws Exception {
        JsonNode login = loginAs(SecurityProperties.DEV_BOOTSTRAP_EMAIL, SecurityProperties.DEV_BOOTSTRAP_PASSWORD);
        String firstRefresh = login.get("refreshToken").asText();

        MvcResult refreshResult = mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(firstRefresh))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn();

        JsonNode refreshedJson = objectMapper.readTree(refreshResult.getResponse().getContentAsString());
        String secondRefresh = refreshedJson.get("refreshToken").asText();
        assertNotEquals(firstRefresh, secondRefresh);

        RefreshToken oldTokenEntity = refreshTokenRepository.findByTokenHash(jwtService.hashToken(firstRefresh)).orElseThrow();
        assertTrue(oldTokenEntity.isRevoked());
        assertEquals(jwtService.hashToken(secondRefresh), oldTokenEntity.getReplacedByTokenHash());

        // Reusing already-rotated refresh token must fail with 401 and revoke active session tokens
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(firstRefresh))))
                .andExpect(status().isUnauthorized());

        RefreshToken secondTokenEntity = refreshTokenRepository.findByTokenHash(jwtService.hashToken(secondRefresh)).orElseThrow();
        assertTrue(secondTokenEntity.isRevoked());
    }

    @Test
    void logout_RevokesRefreshTokenAndRejectsInvalidCredentials() throws Exception {
        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LogoutRequest("invalid-refresh-token"))))
                .andExpect(status().isUnauthorized());

        JsonNode login = loginAs(SecurityProperties.DEV_BOOTSTRAP_EMAIL, SecurityProperties.DEV_BOOTSTRAP_PASSWORD);
        String refreshToken = login.get("refreshToken").asText();

        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LogoutRequest(refreshToken))))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(refreshToken))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LogoutRequest(refreshToken))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_AccountLockoutAfterMaxFailedAttemptsBlocksEvenValidPassword() throws Exception {
        int maxFailed = securityProperties.getAuth().getMaxFailedAttempts();

        for (int i = 0; i < maxFailed; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    new LoginRequest(SecurityProperties.DEV_BOOTSTRAP_EMAIL, "WrongPass#99")
                            )))
                    .andExpect(status().isUnauthorized());
        }

        User lockedUser = userRepository.findByEmailIgnoreCase(SecurityProperties.DEV_BOOTSTRAP_EMAIL).orElseThrow();
        assertNotNull(lockedUser.getLockedUntil());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest(SecurityProperties.DEV_BOOTSTRAP_EMAIL, SecurityProperties.DEV_BOOTSTRAP_PASSWORD)
                        )))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password."));
    }

    @Test
    void login_ExceedingIpRateLimit_Returns429() throws Exception {
        int maxAttempts = securityProperties.getAuth().getRateLimitMaxAttempts();

        for (int i = 0; i < maxAttempts; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .with(req -> {
                                req.setRemoteAddr("10.10.10.99");
                                return req;
                            })
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    new LoginRequest("unknown-rate@fleetora.local", "WrongPass#99")
                            )))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/auth/login")
                        .with(req -> {
                            req.setRemoteAddr("10.10.10.99");
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest("unknown-rate@fleetora.local", "WrongPass#99")
                        )))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    void adminManagement_EnforcesRoleHierarchyValidationAndLastSuperAdminProtection() throws Exception {
        JsonNode superAdminLogin = loginAs(SecurityProperties.DEV_BOOTSTRAP_EMAIL, SecurityProperties.DEV_BOOTSTRAP_PASSWORD);
        String superAdminToken = superAdminLogin.get("accessToken").asText();
        long superAdminId = superAdminLogin.get("user").get("id").asLong();

        // Create ADMIN by SUPER_ADMIN succeeds
        MvcResult createResult = mockMvc.perform(post("/api/admins")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAdminRequest("ops.admin@fleetora.local", "OpsAdmin@123"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("ops.admin@fleetora.local"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andReturn();
        long opsAdminId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // Duplicate email -> 409
        mockMvc.perform(post("/api/admins")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAdminRequest("OPS.ADMIN@fleetora.local", "OpsAdmin@123"))))
                .andExpect(status().isConflict());

        // Weak password -> 400
        mockMvc.perform(post("/api/admins")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAdminRequest("weak@fleetora.local", "weak"))))
                .andExpect(status().isBadRequest());

        // Login as created ADMIN
        JsonNode adminLogin = loginAs("ops.admin@fleetora.local", "OpsAdmin@123");
        String adminToken = adminLogin.get("accessToken").asText();

        // ADMIN cannot create another admin or modify/delete admins -> 403
        mockMvc.perform(post("/api/admins")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAdminRequest("another@fleetora.local", "StrongPass@123"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(patch("/api/admins/" + superAdminId + "/role")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateAdminRoleRequest(Role.ADMIN))))
                .andExpect(status().isForbidden());

        // Last SUPER_ADMIN cannot be demoted or deleted
        mockMvc.perform(patch("/api/admins/" + superAdminId + "/role")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateAdminRoleRequest(Role.ADMIN))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("last SUPER_ADMIN")));

        mockMvc.perform(delete("/api/admins/" + superAdminId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("last SUPER_ADMIN")));

        // Regular ADMIN can be deleted by SUPER_ADMIN
        mockMvc.perform(delete("/api/admins/" + opsAdminId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void existingApiRoutes_RejectUnauthenticatedAndAllowAuthenticatedAdmin() throws Exception {
        mockMvc.perform(get("/api/vehicles")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/drivers")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/maintenance/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/vehicles/1/documents")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/documents/1/download")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/dashboard/summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/admins")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        JsonNode superAdminLogin = loginAs(SecurityProperties.DEV_BOOTSTRAP_EMAIL, SecurityProperties.DEV_BOOTSTRAP_PASSWORD);
        String superAdminToken = superAdminLogin.get("accessToken").asText();

        mockMvc.perform(post("/api/admins")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateAdminRequest("fleet.admin@fleetora.local", "FleetAdmin@123"))))
                .andExpect(status().isCreated());

        JsonNode adminLogin = loginAs("fleet.admin@fleetora.local", "FleetAdmin@123");
        String adminToken = adminLogin.get("accessToken").asText();

        mockMvc.perform(get("/api/vehicles").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/drivers").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/dashboard/summary").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void cors_AllowsOriginsFromAnyHostWithoutCredentials() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:6888")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:6888"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, not("*")))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));

        mockMvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "https://untrusted.example.com")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://untrusted.example.com"));
    }
}
