package com.musa.stark_group_vms.security;

import com.musa.stark_group_vms.entity.User;
import com.musa.stark_group_vms.enums.Role;
import com.musa.stark_group_vms.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class SuperAdminBootstrap implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityProperties securityProperties;
    private final Environment environment;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        boolean isProd = environment.acceptsProfiles(Profiles.of("prod"));
        String configuredEmail = trimToNull(securityProperties.getBootstrap().getSuperAdminEmail());
        String configuredPassword = trimToNull(securityProperties.getBootstrap().getSuperAdminPassword());

        if (isProd) {
            // Once production has an administrator, bootstrap credentials are no longer needed.
            // Check this first so stale or unset bootstrap variables cannot prevent normal startup.
            if (userRepository.countByRole(Role.SUPER_ADMIN) > 0) {
                return;
            }
            if (SecurityProperties.DEV_BOOTSTRAP_EMAIL.equalsIgnoreCase(configuredEmail)
                    || SecurityProperties.DEV_BOOTSTRAP_PASSWORD.equals(configuredPassword)) {
                throw new IllegalStateException(
                        "Demo SUPER_ADMIN bootstrap credentials are forbidden in production. "
                                + "Configure unique SUPER_ADMIN_EMAIL and SUPER_ADMIN_PASSWORD values."
                );
            }
            if (configuredEmail == null || configuredPassword == null) {
                throw new IllegalStateException(
                        "SUPER_ADMIN_EMAIL and SUPER_ADMIN_PASSWORD must be explicitly configured in production profile."
                );
            }
        } else {
            if (userRepository.countByRole(Role.SUPER_ADMIN) > 0) {
                return;
            }
        }

        String email = configuredEmail != null ? configuredEmail.toLowerCase() : SecurityProperties.DEV_BOOTSTRAP_EMAIL;
        String password = configuredPassword != null ? configuredPassword : SecurityProperties.DEV_BOOTSTRAP_PASSWORD;

        if (userRepository.existsByEmailIgnoreCase(email)) {
            log.warn("Bootstrap skipped: account with configured SUPER_ADMIN_EMAIL already exists without SUPER_ADMIN role.");
            return;
        }

        User superAdmin = User.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(password))
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .build();

        userRepository.save(superAdmin);
        log.info("Initialized initial SUPER_ADMIN account.");
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
