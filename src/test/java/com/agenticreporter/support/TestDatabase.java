package com.agenticreporter.support;

import com.github.dockerjava.api.model.Ulimit;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

/** One PostgreSQL for all integration tests of a run. It is set up with the same scripts as the database for development. */
public final class TestDatabase {

    /** A new one for every run of the tests. */
    private static final String PASSWORD = UUID.randomUUID().toString();
    private static final long MEMORY_PER_PROCESS = 512L * 1024 * 1024;

    private static final PostgreSQLContainer CONTAINER = new PostgreSQLContainer("postgres:17.12")
            .withDatabaseName("postgres")
            .withUsername("postgres")
            .withPassword(PASSWORD)
            .withEnv("REPORTER_DB_PASSWORD", PASSWORD)
            .withCopyFileToContainer(MountableFile.forHostPath("database/init/00_roles.sql"), "/docker-entrypoint-initdb.d/00_roles.sql")
            .withCopyFileToContainer(MountableFile.forHostPath("database/init/01_passwords.sh"), "/docker-entrypoint-initdb.d/01_passwords.sh")
            .withCreateContainerCmdModifier(command -> command.getHostConfig()
                    .withUlimits(List.of(new Ulimit("data", MEMORY_PER_PROCESS, MEMORY_PER_PROCESS))));

    static {
        CONTAINER.start();
    }

    private TestDatabase() {
    }

    /** For the settings of the application that is under test. */
    static String password() {
        return PASSWORD;
    }

    public static String url() {
        return "jdbc:postgresql://%s:%d/reporter".formatted(CONTAINER.getHost(), CONTAINER.getMappedPort(PostgreSQLContainer.POSTGRESQL_PORT));
    }

    /** A connection of its own for one of the database users. */
    public static Connection connect(String user) throws SQLException {
        return DriverManager.getConnection(url(), user, PASSWORD);
    }

    /** Statements of one of the database users, each in its own transaction. The administrator {@code postgres} sees every row. */
    public static JdbcClient as(String user) {
        return JdbcClient.create(new DriverManagerDataSource(url(), user, PASSWORD));
    }
}
