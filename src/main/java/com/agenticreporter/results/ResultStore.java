package com.agenticreporter.results;

import com.agenticreporter.reports.Label;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectReader;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Keeps the complete results of a run, so that an answer can show a table of any length (docs/ARCHITECTURE.md, "Results"). */
@Repository
public class ResultStore {

    private final JdbcClient database;
    private final JsonMapper json;
    private final ResultProperties properties;
    private final ObjectReader rowReader;

    ResultStore(JdbcClient database, JsonMapper json, ResultProperties properties) {
        this.database = database;
        this.json = json;
        this.properties = properties;
        this.rowReader = json.readerFor(new TypeReference<List<List<Object>>>() { }).with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    }

    public void save(UUID runId, StoredResult result) {
        database.sql("""
                        INSERT INTO run_result (run_id, result_id, label, columns, row_count, complete, data, expires_at)
                        VALUES (:run, :id, :label, CAST(:columns AS jsonb), :rows, :complete, :data, now() + make_interval(secs => :keep))""")
                .param("run", runId).param("id", result.id()).param("label", result.label().name())
                .param("columns", json.writeValueAsString(result.columns())).param("rows", result.rows().size()).param("complete", result.complete())
                .param("data", compress(result.rows())).param("keep", properties.keep().toSeconds()).update();
    }

    /** Who may read a result is decided by the caller, who knows the run and its user. */
    public Optional<StoredResult> find(UUID runId, String resultId) {
        return database.sql("""
                        SELECT r.result_id, r.label, r.columns, r.complete, r.data,
                               (SELECT s.purpose FROM run_step s WHERE s.run_id = r.run_id AND s.result_id = r.result_id LIMIT 1) AS title
                        FROM run_result r WHERE r.run_id = :run AND r.result_id = :id AND r.expires_at > now()""")
                .param("run", runId).param("id", resultId).query(this::read).optional();
    }

    /** The results of an answer that is shown again belong to the new run as well. They live no longer than the originals. */
    public void copy(UUID fromRun, UUID toRun) {
        database.sql("""
                        INSERT INTO run_result (run_id, result_id, label, columns, row_count, complete, data, expires_at)
                        SELECT :to, result_id, label, columns, row_count, complete, data, expires_at FROM run_result WHERE run_id = :from""")
                .param("from", fromRun).param("to", toRun).update();
    }

    @Scheduled(fixedDelayString = "PT1H")
    void deleteExpired() {
        database.sql("DELETE FROM run_result WHERE expires_at < now()").update();
    }

    private StoredResult read(ResultSet row, int number) throws SQLException {
        List<ResultColumn> columns = json.readValue(row.getString("columns"), new TypeReference<>() { });
        return new StoredResult(row.getString("result_id"), row.getString("title"), Label.valueOf(row.getString("label")), columns,
                decompress(row.getBytes("data")), row.getBoolean("complete"));
    }

    private byte[] compress(List<List<Object>> rows) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (OutputStream zip = new GZIPOutputStream(bytes)) {
            json.writeValue(zip, rows);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    private List<List<Object>> decompress(byte[] data) {
        try (GZIPInputStream zip = new GZIPInputStream(new ByteArrayInputStream(data))) {
            List<List<Object>> rows = rowReader.readValue(zip);
            rows.forEach(row -> row.replaceAll(ResultStore::asInAResult));
            return rows;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** JSON has several kinds of numbers. A result has only one. */
    private static Object asInAResult(Object value) {
        return value instanceof Number number && !(value instanceof BigDecimal) ? new BigDecimal(number.toString()) : value;
    }
}
