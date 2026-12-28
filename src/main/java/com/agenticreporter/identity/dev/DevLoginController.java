package com.agenticreporter.identity.dev;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

/** Takes the place of the login of the shop system, so that the system can be tried without it. There is no password. */
@RestController
@RequestMapping("/api/v1/dev")
@Profile("dev")
class DevLoginController {

    /** Our own people belong to no business, so this login is not in the table of users. */
    static final String STAFF = "staff";

    record User(String login, String business, String role) {
    }

    record TokenRequest(@NotBlank String login) {
    }

    record Token(String token, Instant expiresAt) {
    }

    private final JdbcClient applicationDatabase;
    private final JwtEncoder encoder;
    private final DevLoginProperties properties;

    DevLoginController(JdbcClient applicationDatabase, JwtEncoder encoder, DevLoginProperties properties) {
        this.applicationDatabase = applicationDatabase;
        this.encoder = encoder;
        this.properties = properties;
    }

    @GetMapping("/users")
    List<User> users() {
        return applicationDatabase.sql("SELECT u.login, t.name AS business, u.role FROM app_user u JOIN tenant t ON t.id = u.tenant_id WHERE u.active ORDER BY u.id")
                .query(User.class).list();
    }

    /** The clock of the application stands still in development, but a token needs the real time. */
    @PostMapping("/token")
    Token token(@Valid @RequestBody TokenRequest request) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(properties.validFor());
        JwtClaimsSet claims = JwtClaimsSet.builder().subject(request.login()).issuedAt(now).expiresAt(expiresAt)
                .claim("roles", request.login().equals(STAFF) ? List.of("STAFF") : List.of()).build();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new Token(token, expiresAt);
    }
}
