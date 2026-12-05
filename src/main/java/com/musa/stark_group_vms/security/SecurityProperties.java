package com.musa.stark_group_vms.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.security")
public class SecurityProperties {

    public static final String DEV_DEFAULT_JWT_SECRET = "dev-only-jwt-secret-key-change-this-in-production-32bytes!";
    public static final String DEV_BOOTSTRAP_EMAIL = "admin@fleetora.local";
    public static final String DEV_BOOTSTRAP_PASSWORD = "Fleetora@123";

    private Jwt jwt = new Jwt();
    private Bootstrap bootstrap = new Bootstrap();
    private Auth auth = new Auth();

    @Getter
    @Setter
    public static class Jwt {
        private String secret = DEV_DEFAULT_JWT_SECRET;
        private String issuer = "fleetora-vms";
        private long accessTokenExpirationSeconds = 900;
        private long refreshTokenExpirationSeconds = 604800;
    }

    @Getter
    @Setter
    public static class Bootstrap {
        private String superAdminEmail = "";
        private String superAdminPassword = "";
    }

    @Getter
    @Setter
    public static class Auth {
        private int maxFailedAttempts = 5;
        private long lockoutSeconds = 900;
        private int rateLimitMaxAttempts = 15;
        private long rateLimitWindowSeconds = 60;
    }
}
