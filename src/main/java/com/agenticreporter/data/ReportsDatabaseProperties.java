package com.agenticreporter.data;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * The database that reports read from. The address may be that of a replica.
 *
 * @param withCosts    the database user for people who may see costs
 * @param withoutCosts the database user for everybody else
 * @param poolSize     connections for each of the two users
 */
@ConfigurationProperties("reporter.reports-database")
public record ReportsDatabaseProperties(String url, Login withCosts, Login withoutCosts,
                                        @DefaultValue("10") int poolSize,
                                        @DefaultValue("5s") Duration queryTimeout,
                                        @DefaultValue("50000") int maxRows,
                                        @DefaultValue("20M") String maxResultSize) {

    public record Login(String username, String password) {

        @Override
        public String toString() {
            return "Login[" + username + "]";
        }
    }
}
