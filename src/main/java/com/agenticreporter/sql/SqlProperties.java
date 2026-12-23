package com.agenticreporter.sql;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** @param enabled whether the model may write queries. A business can have its own setting in the column tenant.sql_enabled */
@ConfigurationProperties("reporter.sql")
record SqlProperties(@DefaultValue("true") boolean enabled) {
}
