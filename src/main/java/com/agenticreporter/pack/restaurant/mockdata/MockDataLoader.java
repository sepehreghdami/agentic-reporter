package com.agenticreporter.pack.restaurant.mockdata;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Properties;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Fills an empty development database when the application starts. A business that already exists is left alone. */
@Component
@Profile("dev")
class MockDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MockDataLoader.class);
    private static final int BUSINESSES_AT_THE_SAME_TIME = 3;

    private final MockDataProperties properties;
    private final JdbcTemplate erp;
    private final TransactionTemplate transaction;

    MockDataLoader(MockDataProperties properties) {
        this.properties = properties;
        DriverManagerDataSource database = new DriverManagerDataSource(properties.url(), properties.username(), properties.password());
        Properties driver = new Properties();
        driver.setProperty("reWriteBatchedInserts", "true");            // many rows in one INSERT
        database.setConnectionProperties(driver);
        this.erp = new JdbcTemplate(database);
        this.transaction = new TransactionTemplate(new DataSourceTransactionManager(database));
    }

    @Override
    public void run(ApplicationArguments arguments) throws InterruptedException {
        try (ExecutorService threads = Executors.newFixedThreadPool(BUSINESSES_AT_THE_SAME_TIME)) {
            for (Future<Void> loaded : threads.invokeAll(MockBusinesses.all().stream().map(business -> Executors.<Void>callable(() -> load(business), null)).toList())) {
                loaded.get();
            }
        } catch (ExecutionException e) {
            throw new IllegalStateException("The mock data could not be written", e.getCause());
        }
    }

    private void load(MockBusiness business) {
        transaction.executeWithoutResult(status -> {
            if (exists(business)) {
                return;
            }
            MockDataWriter writer = new MockDataWriter(erp, business.id());
            writer.writeMasterData(business, properties.from().atStartOfDay(business.timeZone()).toOffsetDateTime());
            new OrderGenerator(business, properties.until(), properties.seed()).generate(properties.from(), writer::write);
            writer.flush();
            log.info("Mock data for {} is ready", business.name());
        });
    }

    private boolean exists(MockBusiness business) {
        return Boolean.TRUE.equals(erp.queryForObject("SELECT EXISTS (SELECT FROM tenant WHERE id = ?)", Boolean.class, business.id()));
    }
}
