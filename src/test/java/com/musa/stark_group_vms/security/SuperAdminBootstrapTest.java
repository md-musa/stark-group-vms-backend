package com.musa.stark_group_vms.security;

import com.musa.stark_group_vms.entity.User;
import com.musa.stark_group_vms.enums.Role;
import com.musa.stark_group_vms.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SuperAdminBootstrapTest {

    @Mock
    private UserRepository userRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Test
    void run_FirstRunDevWithoutEnv_CreatesDefaultSuperAdminWithBcrypt() {
        SecurityProperties props = new SecurityProperties();
        MockEnvironment env = new MockEnvironment();

        when(userRepository.countByRole(Role.SUPER_ADMIN)).thenReturn(0L);
        when(userRepository.existsByEmailIgnoreCase(SecurityProperties.DEV_BOOTSTRAP_EMAIL)).thenReturn(false);

        SuperAdminBootstrap bootstrap = new SuperAdminBootstrap(userRepository, passwordEncoder, props, env);
        bootstrap.run(new DefaultApplicationArguments());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        User saved = captor.getValue();
        assertEquals(SecurityProperties.DEV_BOOTSTRAP_EMAIL, saved.getEmail());
        assertEquals(Role.SUPER_ADMIN, saved.getRole());
        assertTrue(saved.isEnabled());
        assertNotEquals(SecurityProperties.DEV_BOOTSTRAP_PASSWORD, saved.getPasswordHash());
        assertTrue(passwordEncoder.matches(SecurityProperties.DEV_BOOTSTRAP_PASSWORD, saved.getPasswordHash()));
    }

    @Test
    void run_ExistingSuperAdmin_IsIdempotentAndDoesNotOverwrite() {
        SecurityProperties props = new SecurityProperties();
        MockEnvironment env = new MockEnvironment();

        when(userRepository.countByRole(Role.SUPER_ADMIN)).thenReturn(1L);

        SuperAdminBootstrap bootstrap = new SuperAdminBootstrap(userRepository, passwordEncoder, props, env);
        bootstrap.run(new DefaultApplicationArguments());

        verify(userRepository, never()).save(any());
    }

    @Test
    void run_ProdProfileMissingCredentials_ThrowsIllegalState() {
        SecurityProperties props = new SecurityProperties();
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        when(userRepository.countByRole(Role.SUPER_ADMIN)).thenReturn(0L);

        SuperAdminBootstrap bootstrap = new SuperAdminBootstrap(userRepository, passwordEncoder, props, env);
        assertThrows(IllegalStateException.class, () -> bootstrap.run(new DefaultApplicationArguments()));
        verify(userRepository, never()).save(any());
    }

    @Test
    void run_ProdProfileDemoDefaults_ThrowsIllegalState() {
        SecurityProperties props = new SecurityProperties();
        props.getBootstrap().setSuperAdminEmail(SecurityProperties.DEV_BOOTSTRAP_EMAIL);
        props.getBootstrap().setSuperAdminPassword(SecurityProperties.DEV_BOOTSTRAP_PASSWORD);
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        SuperAdminBootstrap bootstrap = new SuperAdminBootstrap(userRepository, passwordEncoder, props, env);
        assertThrows(IllegalStateException.class, () -> bootstrap.run(new DefaultApplicationArguments()));
        verify(userRepository, never()).save(any());
    }

    @Test
    void run_ProdProfileExplicitCredentials_CreatesSuperAdmin() {
        SecurityProperties props = new SecurityProperties();
        props.getBootstrap().setSuperAdminEmail("owner@company.com");
        props.getBootstrap().setSuperAdminPassword("StrongProd#2026");
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        when(userRepository.countByRole(Role.SUPER_ADMIN)).thenReturn(0L);
        when(userRepository.existsByEmailIgnoreCase("owner@company.com")).thenReturn(false);

        SuperAdminBootstrap bootstrap = new SuperAdminBootstrap(userRepository, passwordEncoder, props, env);
        bootstrap.run(new DefaultApplicationArguments());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        User saved = captor.getValue();
        assertEquals("owner@company.com", saved.getEmail());
        assertEquals(Role.SUPER_ADMIN, saved.getRole());
        assertTrue(passwordEncoder.matches("StrongProd#2026", saved.getPasswordHash()));
    }
}
