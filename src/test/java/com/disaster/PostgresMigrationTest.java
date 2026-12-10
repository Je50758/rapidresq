package com.disaster;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Runs the real Flyway migrations against PostgreSQL and checks that the schema
 * and indexes exist. Skipped when RRQ_TEST_DB_URL is not set, so the normal H2
 * suite stays self-contained.
 *
 * <p>Run with:
 * {@code RRQ_TEST_DB_URL=jdbc:postgresql://127.0.0.1:5433/rapidresq_test mvn test}</p>
 */
@EnabledIfEnvironmentVariable(named = "RRQ_TEST_DB_URL", matches = ".+")
class PostgresMigrationTest {

    private static String url() {
        return System.getenv("RRQ_TEST_DB_URL");
    }

    private static String user() {
        return System.getenv().getOrDefault("RRQ_TEST_DB_USER", "postgres");
    }

    private static String password() {
        return System.getenv().getOrDefault("RRQ_TEST_DB_PASSWORD", "postgres");
    }

    @Test
    @DisplayName("Flyway migrations apply, validate and create the expected schema")
    void migrationsApplyAndValidate() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(url(), user(), password())
                .locations("classpath:db/migration")
                .cleanDisabled(false)
                .load();

        flyway.clean();
        var result = flyway.migrate();
        assertTrue(result.migrationsExecuted >= 5, "All migrations (V1 baseline, V2 SOS, V3 missing persons, V4 notifications, V5 inventory) should execute on an empty database");
        flyway.validate();

        List<String> tables = new ArrayList<>();
        List<String> indexes = new ArrayList<>();
        try (Connection c = DriverManager.getConnection(url(), user(), password());
             Statement s = c.createStatement()) {
            ResultSet rs = s.executeQuery(
                    "select table_name from information_schema.tables where table_schema='public'");
            while (rs.next()) tables.add(rs.getString(1));
            rs = s.executeQuery("select indexname from pg_indexes where schemaname='public'");
            while (rs.next()) indexes.add(rs.getString(1));
        }

        for (String t : new String[]{"users", "incidents", "incident_confirmations", "response_teams",
                "resources", "relief_needs", "donation_records", "safe_locations",
                "verification_checks", "volunteer_signals", "mission_reports", "escalation_logs",
                "sos_requests", "missing_persons", "person_sightings", "reunification_claims",
                "user_notifications", "notification_preferences",
                "warehouses", "inventory_items", "stock_distributions"}) {
            assertTrue(tables.contains(t), "Missing table: " + t);
        }
        for (String i : new String[]{"idx_incidents_status", "idx_incidents_priority",
                "idx_response_teams_status", "idx_volunteer_signals_target_user",
                "idx_sos_status", "idx_missing_status", "idx_claim_state",
                "idx_notif_user_created", "idx_notif_user_read",
                "idx_item_warehouse", "idx_dist_warehouse"}) {
            assertTrue(indexes.contains(i), "Missing index: " + i);
        }
        assertTrue(tables.contains("flyway_schema_history"), "Flyway history table should exist");
    }
}
