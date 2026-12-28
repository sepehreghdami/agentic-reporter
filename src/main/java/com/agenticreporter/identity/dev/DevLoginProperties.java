package com.agenticreporter.identity.dev;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * The login of the development profile. In production the shop system signs the tokens, and this application only knows the
 * public key.
 *
 * @param key signs the tokens. Empty: the application makes a random key when it starts
 */
@ConfigurationProperties("reporter.dev-login")
record DevLoginProperties(@DefaultValue("") String key, @DefaultValue("12h") Duration validFor) {
}
