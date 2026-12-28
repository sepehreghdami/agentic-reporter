package com.agenticreporter.sql;

import com.agenticreporter.identity.BusinessProfile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Decides whether the model may write queries for a business (docs/ARCHITECTURE.md, "The SQL switch"). */
@Component
public class SqlSwitch {

    private final JdbcClient applicationDatabase;
    private final SqlProperties properties;

    SqlSwitch(JdbcClient applicationDatabase, SqlProperties properties) {
        this.applicationDatabase = applicationDatabase;
        this.properties = properties;
    }

    public boolean isOn(BusinessProfile business) {
        return applicationDatabase.sql("SELECT coalesce(sql_enabled, :default) FROM tenant WHERE id = :id")
                .param("default", properties.enabled()).param("id", business.id()).query(Boolean.class).single();
    }
}
