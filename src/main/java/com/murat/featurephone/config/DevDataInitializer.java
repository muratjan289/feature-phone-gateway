package com.murat.featurephone.config;

import com.murat.featurephone.persistence.entity.GatewayUserEntity;
import com.murat.featurephone.persistence.repository.GatewayUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Provisions the initial gateway user when explicitly enabled.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "gateway.bootstrap.enabled",
        havingValue = "true"
)
public class DevDataInitializer implements CommandLineRunner {

    private final GatewayUserRepository gatewayUserRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${gateway.bootstrap.username}")
    private String username;

    @Value("${gateway.bootstrap.password}")
    private String password;

    @Override
    public void run(String... args) {

        GatewayUserEntity user = gatewayUserRepository
                .findByUsername(username)
                .orElseGet(GatewayUserEntity::new);

        if (user.getPasswordHash() != null) {
            return;
        }

        if (password.isBlank()) {
            throw new IllegalStateException(
                    "Bootstrap password must not be empty"
            );
        }

        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));

        gatewayUserRepository.save(user);
    }
}