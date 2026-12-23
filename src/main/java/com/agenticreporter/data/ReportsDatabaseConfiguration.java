package com.agenticreporter.data;

import com.agenticreporter.data.ReportsDatabaseProperties.Login;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

/**
 * The two connection pools for reports. They are no default candidates: whoever asks for "the" DataSource gets the one of
 * the application's own tables, and only {@link LockedDatabase} reads business data.
 */
@Configuration(proxyBeanMethods = false)
class ReportsDatabaseConfiguration {

    static final String WITH_COSTS = "reportsWithCosts";
    static final String WITHOUT_COSTS = "reportsWithoutCosts";
    private static final long CONNECTION_TIMEOUT_MILLIS = 3_000;
    /**
     * Behind the lock PostgreSQL expects far too few rows. For some joins it then chose a loop that took 5 seconds and
     * more instead of 0.1. Compiling a query (JIT) also takes longer here than it saves.
     */
    private static final String PLANNER_SETTINGS = "SET enable_nestloop = off; SET jit = off";

    @Bean(name = WITH_COSTS, defaultCandidate = false)
    HikariDataSource reportsWithCosts(ReportsDatabaseProperties properties) {
        return pool(WITH_COSTS, properties, properties.withCosts());
    }

    @Bean(name = WITHOUT_COSTS, defaultCandidate = false)
    HikariDataSource reportsWithoutCosts(ReportsDatabaseProperties properties) {
        return pool(WITHOUT_COSTS, properties, properties.withoutCosts());
    }

    @Bean
    LockedDatabase lockedDatabase(AccessCards cards, ReportsDatabaseProperties properties,
                                  @Qualifier(WITH_COSTS) DataSource withCosts, @Qualifier(WITHOUT_COSTS) DataSource withoutCosts) {
        return new LockedDatabase(cards, withCosts, withoutCosts, properties.queryTimeout(), properties.maxRows());
    }

    private static HikariDataSource pool(String name, ReportsDatabaseProperties properties, Login login) {
        HikariConfig config = new HikariConfig();
        config.setPoolName(name);
        config.setJdbcUrl(properties.url());
        config.setUsername(login.username());
        config.setPassword(login.password());
        config.setMaximumPoolSize(properties.poolSize());
        config.setMinimumIdle(1);
        config.setConnectionTimeout(CONNECTION_TIMEOUT_MILLIS);
        config.setConnectionInitSql(PLANNER_SETTINGS);
        config.setInitializationFailTimeout(-1);                                    // the application also starts while the replica is down
        config.addDataSourceProperty("maxResultBuffer", properties.maxResultSize());
        config.addDataSourceProperty("ApplicationName", "agentic-reporter");
        return new HikariDataSource(config);
    }
}
