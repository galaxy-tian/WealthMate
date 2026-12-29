package com.example.advisor.trade.audit;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DatabaseMetaData;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuditSqlDialectTest {

    @Test
    void keepsMysqlSqlUnchanged() throws Exception {
        String sql = "SELECT GROUP_CONCAT(id ORDER BY id SEPARATOR '|') AS ids FROM trade_order";
        Connection connection = connectionFor("MySQL");

        assertThat(AuditSqlDialect.adapt(connection, sql)).isEqualTo(sql);
    }

    @Test
    void adaptsAuditSqlForKingbase() throws Exception {
        String sql = """
                SELECT GROUP_CONCAT(DISTINCT i.fund_id ORDER BY i.fund_id SEPARATOR '|') AS fund_ids,
                       GROUP_CONCAT(CONCAT(d.id, ':', d.result) ORDER BY d.id SEPARATOR '|') AS delivery_status,
                       ABS(TIMESTAMPDIFF(DAY, DATE(tf.flow_time), COALESCE(f.charge_date, f.fee_date, DATE(f.create_time), DATE(f.created_at)))) AS day_gap
                FROM fee_detail f
                JOIN trade_order o ON (o.id <=> f.trade_order_id)
                """;

        String adapted = AuditSqlDialect.adapt(connectionFor("KingbaseES"), sql);

        assertThat(adapted).contains("STRING_AGG(DISTINCT CAST(i.fund_id AS VARCHAR), '|' ORDER BY CAST(i.fund_id AS VARCHAR))");
        assertThat(adapted).contains("STRING_AGG(CAST(CONCAT(d.id, ':', d.result) AS VARCHAR), '|' ORDER BY d.id)");
        assertThat(adapted).contains("CAST(COALESCE(f.charge_date, f.fee_date, DATE(f.create_time), DATE(f.created_at)) AS DATE) - CAST(tf.flow_time AS DATE)");
        assertThat(adapted).contains("(o.id IS NOT DISTINCT FROM f.trade_order_id)");
    }

    private Connection connectionFor(String productName) throws Exception {
        Connection connection = mock(Connection.class);
        DatabaseMetaData metaData = mock(DatabaseMetaData.class);
        when(connection.getMetaData()).thenReturn(metaData);
        when(metaData.getDatabaseProductName()).thenReturn(productName);
        return connection;
    }
}
