package org.civicwarranty.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    @NotBlank(message = "APP_FRONTEND_URL must not be blank")
    private String frontendUrl = "http://localhost:5173";

    @Min(1)
    private double dedupRadiusMeters = 35.0;

    @Min(1)
    private double repairGeofenceMeters = 100.0;

    @Valid
    private Jwt jwt = new Jwt();

    @Valid
    private S3 s3 = new S3();

    @Valid
    private Mail mail = new Mail();

    @Valid
    private Dsc dsc = new Dsc();

    @Valid
    private RateLimit rateLimit = new RateLimit();

    public String getFrontendUrl() { return frontendUrl; }
    public void setFrontendUrl(String frontendUrl) { this.frontendUrl = frontendUrl; }

    public double getDedupRadiusMeters() { return dedupRadiusMeters; }
    public void setDedupRadiusMeters(double dedupRadiusMeters) { this.dedupRadiusMeters = dedupRadiusMeters; }

    public double getRepairGeofenceMeters() { return repairGeofenceMeters; }
    public void setRepairGeofenceMeters(double repairGeofenceMeters) { this.repairGeofenceMeters = repairGeofenceMeters; }

    public Jwt getJwt() { return jwt; }
    public void setJwt(Jwt jwt) { this.jwt = jwt; }

    public S3 getS3() { return s3; }
    public void setS3(S3 s3) { this.s3 = s3; }

    public Mail getMail() { return mail; }
    public void setMail(Mail mail) { this.mail = mail; }

    public Dsc getDsc() { return dsc; }
    public void setDsc(Dsc dsc) { this.dsc = dsc; }

    public RateLimit getRateLimit() { return rateLimit; }
    public void setRateLimit(RateLimit rateLimit) { this.rateLimit = rateLimit; }

    public static class Jwt {
        @NotBlank(message = "JWT_SECRET is required")
        @Size(min = 32, message = "JWT_SECRET must be at least 32 characters")
        private String secret;

        @Min(60000)
        private long accessExpirationMs = 900_000L;

        @Min(60000)
        private long refreshExpirationMs = 604_800_000L;

        public String getSecret() { return secret; }
        public void setSecret(String secret) { this.secret = secret; }

        public long getAccessExpirationMs() { return accessExpirationMs; }
        public void setAccessExpirationMs(long accessExpirationMs) { this.accessExpirationMs = accessExpirationMs; }

        public long getRefreshExpirationMs() { return refreshExpirationMs; }
        public void setRefreshExpirationMs(long refreshExpirationMs) { this.refreshExpirationMs = refreshExpirationMs; }
    }

    public static class S3 {
        @NotBlank(message = "S3_ENDPOINT is required")
        private String endpoint;

        @NotBlank(message = "S3_REGION is required")
        private String region = "us-east-1";

        @NotBlank(message = "S3_BUCKET is required")
        private String bucket;

        @NotBlank(message = "S3_ACCESS_KEY is required")
        private String accessKey;

        @NotBlank(message = "S3_SECRET_KEY is required")
        private String secretKey;

        private boolean pathStyleAccess = true;

        public String getEndpoint() { return endpoint; }
        public void setEndpoint(String endpoint) { this.endpoint = endpoint; }

        public String getRegion() { return region; }
        public void setRegion(String region) { this.region = region; }

        public String getBucket() { return bucket; }
        public void setBucket(String bucket) { this.bucket = bucket; }

        public String getAccessKey() { return accessKey; }
        public void setAccessKey(String accessKey) { this.accessKey = accessKey; }

        public String getSecretKey() { return secretKey; }
        public void setSecretKey(String secretKey) { this.secretKey = secretKey; }

        public boolean isPathStyleAccess() { return pathStyleAccess; }
        public void setPathStyleAccess(boolean pathStyleAccess) { this.pathStyleAccess = pathStyleAccess; }
    }

    public static class Mail {
        @NotBlank(message = "SMTP_FROM is required")
        private String from = "notices@civicwarranty.gov.in";

        @NotBlank(message = "SANDBOX_DEFAULT_EMAIL is required")
        private String sandboxDefaultEmail = "sandbox-tour@civicwarranty.local";

        public String getFrom() { return from; }
        public void setFrom(String from) { this.from = from; }

        public String getSandboxDefaultEmail() { return sandboxDefaultEmail; }
        public void setSandboxDefaultEmail(String sandboxDefaultEmail) { this.sandboxDefaultEmail = sandboxDefaultEmail; }
    }

    public static class Dsc {
        @NotBlank(message = "DSC_KEYSTORE_PATH is required")
        private String keystorePath;

        @NotBlank(message = "DSC_KEYSTORE_PASSWORD is required")
        private String keystorePassword;

        @NotBlank(message = "DSC_KEY_ALIAS is required")
        private String keyAlias;

        public String getKeystorePath() { return keystorePath; }
        public void setKeystorePath(String keystorePath) { this.keystorePath = keystorePath; }

        public String getKeystorePassword() { return keystorePassword; }
        public void setKeystorePassword(String keystorePassword) { this.keystorePassword = keystorePassword; }

        public String getKeyAlias() { return keyAlias; }
        public void setKeyAlias(String keyAlias) { this.keyAlias = keyAlias; }
    }

    public static class RateLimit {
        @Min(1)
        private int authRequestsPerMinute = 30;

        @Min(1)
        private int publicIntakeRequestsPerMinute = 40;

        public int getAuthRequestsPerMinute() { return authRequestsPerMinute; }
        public void setAuthRequestsPerMinute(int authRequestsPerMinute) { this.authRequestsPerMinute = authRequestsPerMinute; }

        public int getPublicIntakeRequestsPerMinute() { return publicIntakeRequestsPerMinute; }
        public void setPublicIntakeRequestsPerMinute(int publicIntakeRequestsPerMinute) {
            this.publicIntakeRequestsPerMinute = publicIntakeRequestsPerMinute;
        }
    }
}
