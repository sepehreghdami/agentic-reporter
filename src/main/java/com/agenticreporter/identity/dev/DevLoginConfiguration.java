package com.agenticreporter.identity.dev;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

@Configuration(proxyBeanMethods = false)
@Profile("dev")
class DevLoginConfiguration {

    private static final int KEY_BYTES = 32;
    private static final String ALGORITHM = "HmacSHA256";

    /** One key for signing and for checking. */
    @Bean
    SecretKey devLoginKey(DevLoginProperties properties) {
        return new SecretKeySpec(properties.key().isBlank() ? randomKey() : properties.key().getBytes(StandardCharsets.UTF_8), ALGORITHM);
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey devLoginKey) {
        return NimbusJwtDecoder.withSecretKey(devLoginKey).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey devLoginKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(devLoginKey));
    }

    private static byte[] randomKey() {
        byte[] key = new byte[KEY_BYTES];
        new SecureRandom().nextBytes(key);
        return key;
    }
}
