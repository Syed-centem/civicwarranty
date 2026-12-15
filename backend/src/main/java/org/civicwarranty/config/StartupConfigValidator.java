package org.civicwarranty.config;

import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;

@Component
@Lazy(false)
public class StartupConfigValidator {

    private final Environment env;
    private final AppProperties props;

    public StartupConfigValidator(Environment env, AppProperties props) {
        this.env = env;
        this.props = props;
    }

    @PostConstruct
    public void validateRequiredInfrastructure() {
        List<String> missing = new ArrayList<>();
        if (!StringUtils.hasText(env.getProperty("spring.datasource.url"))) {
            missing.add("DB_URL (spring.datasource.url)");
        }
        if (!StringUtils.hasText(env.getProperty("spring.datasource.username"))) {
            missing.add("DB_USERNAME (spring.datasource.username)");
        }
        if (!StringUtils.hasText(env.getProperty("spring.datasource.password"))) {
            missing.add("DB_PASSWORD (spring.datasource.password)");
        }
        if (!StringUtils.hasText(env.getProperty("spring.mail.host"))) {
            missing.add("SMTP_HOST (spring.mail.host)");
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Missing required startup configuration: " + String.join(", ", missing));
        }

        validateKeystoreLoadable();
    }

    private void validateKeystoreLoadable() {
        String pathStr = props.getDsc().getKeystorePath();
        Path path = Path.of(pathStr);
        if (!Files.exists(path)) {
            throw new IllegalStateException("DSC keystore not found at DSC_KEYSTORE_PATH: " + path.toAbsolutePath());
        }
        try (InputStream is = Files.newInputStream(path)) {
            KeyStore ks = KeyStore.getInstance("PKCS12");
            char[] pwd = props.getDsc().getKeystorePassword().toCharArray();
            ks.load(is, pwd);
            if (!ks.containsAlias(props.getDsc().getKeyAlias())) {
                throw new IllegalStateException("DSC keystore missing alias: " + props.getDsc().getKeyAlias());
            }
            if (ks.getKey(props.getDsc().getKeyAlias(), pwd) == null) {
                throw new IllegalStateException("DSC keystore private key missing for alias: " + props.getDsc().getKeyAlias());
            }
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to load PKCS#12 DSC keystore at " + pathStr + ": " + ex.getMessage(), ex);
        }
    }
}
