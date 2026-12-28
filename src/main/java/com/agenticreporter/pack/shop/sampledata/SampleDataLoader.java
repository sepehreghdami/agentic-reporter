package com.agenticreporter.pack.shop.sampledata;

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
class SampleDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SampleDataLoader.class);
    private static final int SHOPS_AT_THE_SAME_TIME = 3;

    private final SampleDataProperties properties;
    private final JdbcTemplate shopSystem;
    private final TransactionTemplate transaction;

    SampleDataLoader(SampleDataProperties properties) {
        this.properties = properties;
        DriverManagerDataSource database = new DriverManagerDataSource(properties.url(), properties.username(), properties.password());
        Properties driver = new Properties();
        driver.setProperty("reWriteBatchedInserts", "true");            // many rows in one INSERT
        database.setConnectionProperties(driver);
        this.shopSystem = new JdbcTemplate(database);
        this.transaction = new TransactionTemplate(new DataSourceTransactionManager(database));
    }

    @Override
    public void run(ApplicationArguments arguments) throws InterruptedException {
        try (ExecutorService threads = Executors.newFixedThreadPool(SHOPS_AT_THE_SAME_TIME)) {
            for (Future<Void> loaded : threads.invokeAll(SampleShops.all().stream().map(business -> Executors.<Void>callable(() -> load(business), null)).toList())) {
                loaded.get();
            }
        } catch (ExecutionException e) {
            throw new IllegalStateException("The sample data could not be written", e.getCause());
        }
    }

    private void load(SampleShop business) {
        transaction.executeWithoutResult(status -> {
            if (exists(business)) {
                return;
            }
            SampleDataWriter writer = new SampleDataWriter(shopSystem, business.id());
            writer.writeMasterData(business, properties.from().atStartOfDay(business.timeZone()).toOffsetDateTime());
            new OrderGenerator(business, properties.until(), properties.seed()).generate(properties.from(), writer::write);
            writer.flush();
            log.info("Sample data for {} is ready", business.name());
        });
    }

    private boolean exists(SampleShop business) {
        return Boolean.TRUE.equals(shopSystem.queryForObject("SELECT EXISTS (SELECT FROM tenant WHERE id = ?)", Boolean.class, business.id()));
    }
}
