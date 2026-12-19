package com.enterprise.tfx.limit.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Real PostgreSQL verification of Flyway V1..V13 migrations and Wave 2B limit schema hardening.
 * Skips automatically when Docker is unavailable so offline/sandboxed builds stay green.
 */
@Testcontainers(disabledWithoutDocker = true)
class LimitSchemaPostgresIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("tfx_test")
            .withUsername("tfx_owner")
            .withPassword("tfx_test_secret");

    @Test
    void flywayAppliesV1ThroughV13AndEnforcesLimitBreachImmutabilityAndNoCrossModuleFks() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .load();
        flyway.migrate();

        try (Connection conn = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()
        )) {
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(
                         "SELECT COUNT(*) FROM pg_constraint "
                                 + "WHERE contype = 'f' AND conrelid IN ("
                                 + "'counterparty_limits'::regclass, "
                                 + "'limit_utilizations'::regclass, "
                                 + "'limit_breach_events'::regclass)"
                 )) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getInt(1))
                        .as("V12 must remove all cross-module foreign keys from limit tables")
                        .isZero();
            }

            UUID breachId = UUID.randomUUID();
            try (PreparedStatement insert = conn.prepareStatement(
                    "INSERT INTO limit_breach_events "
                            + "(breach_id, counterparty_id, deal_id, breach_type, "
                            + "requested_amount_vnd, available_limit_vnd, current_utilization_vnd, limit_amount_vnd) "
                            + "VALUES (?, ?, ?, 'EXCEEDED', 1000.0000, 500.0000, 500.0000, 1000.0000)"
            )) {
                insert.setObject(1, breachId);
                insert.setObject(2, UUID.randomUUID());
                insert.setObject(3, UUID.randomUUID());
                assertThat(insert.executeUpdate()).isEqualTo(1);
            }

            try (PreparedStatement update = conn.prepareStatement(
                    "UPDATE limit_breach_events SET breach_type = 'WARNING' WHERE breach_id = ?"
            )) {
                update.setObject(1, breachId);
                assertThatThrownBy(update::executeUpdate)
                        .isInstanceOf(SQLException.class)
                        .hasMessageContaining("append-only");
            }

            try (PreparedStatement delete = conn.prepareStatement(
                    "DELETE FROM limit_breach_events WHERE breach_id = ?"
            )) {
                delete.setObject(1, breachId);
                assertThatThrownBy(delete::executeUpdate)
                        .isInstanceOf(SQLException.class)
                        .hasMessageContaining("append-only");
            }

            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery(
                         "SELECT COUNT(*) FROM permissions WHERE code IN ('LIMIT_READ', 'LIMIT_UPDATE') AND is_active = TRUE"
                 )) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getInt(1)).isEqualTo(2);
            }
        }
    }
}
