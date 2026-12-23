package com.agenticreporter.identity.dev;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/** @param key signs the tokens of the development profile. In production the ERP signs them, and this application only knows the public key. */
@ConfigurationProperties("reporter.dev-login")
record DevLoginProperties(String key, @DefaultValue("12h") Duration validFor) {
}
