package com.example.advisor.trade.audit;

import com.example.advisor.trade.audit.HistoricalTradeAuditRules.DuplicateClassification;
import com.example.advisor.trade.audit.HistoricalTradeAuditRules.DuplicateGroupStats;
import com.example.advisor.trade.audit.HistoricalTradeAuditRules.ParentStatusResult;
import com.example.advisor.trade.audit.HistoricalTradeAuditRules.ParentStatusStats;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.io.BufferedWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class HistoricalTradeAuditService {

    private final DataSource dataSource;

    @Transactional(readOnly = true)
    public AuditRunResult runAudit(Path outputDir) throws IOException, SQLException {
        Files.createDirectories(outputDir);
        List<Map<String, String>> repeatRows = auditDuplicateTaskAccountOrders();
        List<Map<String, String>> businessKeyRows = auditNullBusinessKeyGroups();
        List<Map<String, String>> parentRows = auditParentStatuses();
        List<Map<String, String>> violationRows = auditConsistencyViolations();
        List<Map<String, String>> rowCountRows = query(ROW_COUNT_SQL);
        List<Map<String, String>> summaryRows = auditSummary(repeatRows, businessKeyRows, parentRows, violationRows);

        writeCsv(outputDir.resolve("historical-trade-reconciliation.csv"), repeatRows);
        writeCsv(outputDir.resolve("historical-business-key-candidates.csv"), businessKeyRows);
        writeCsv(outputDir.resolve("historical-parent-status-audit.csv"), parentRows);
        writeCsv(outputDir.resolve("trade-consistency-violations.csv"), violationRows);
        writeCsv(outputDir.resolve("historical-audit-row-counts.csv"), rowCountRows);
        writeCsv(outputDir.resolve("historical-audit-summary.csv"), summaryRows);

        return new AuditRunResult(outputDir, repeatRows.size(), businessKeyRows.size(), parentRows.size(), violationRows.size());
    }

    List<Map<String, String>> auditDuplicateTaskAccountOrders() throws SQLException {
        List<Map<String, String>> rows = query(DUPLICATE_TASK_ACCOUNT_SQL);
        List<Map<String, String>> result = new ArrayList<>(rows.size());
        int index = 1;
        for (Map<String, String> row : rows) {
            DuplicateClassification classification = HistoricalTradeAuditRules.classifyDuplicateGroup(new DuplicateGroupStats(
                    intValue(row, "order_count"),
                    intValue(row, "submitted_order_count"),
                    intValue(row, "delivery_order_count"),
                    intValue(row, "success_delivery_order_count"),
                    intValue(row, "fee_linked_order_count"),
                    intValue(row, "error_record_count"),
                    intValue(row, "side_effect_order_count")));
            Map<String, String> out = new LinkedHashMap<>();
            out.put("audit_id", auditId("HD-REPEAT", index++));
            out.put("classification", classification.name());
            out.put("severity", classification == DuplicateClassification.E ? "P0" : classification == DuplicateClassification.F ? "P1" : "P2");
            out.putAll(row);
            out.put("classification_reason", classificationReason(classification, row));
            out.put("suggested_action", HistoricalTradeAuditRules.duplicateSuggestion(classification));
            result.add(out);
        }
        return result;
    }

    List<Map<String, String>> auditNullBusinessKeyGroups() throws SQLException {
        List<Map<String, String>> rows = query(NULL_BUSINESS_KEY_GROUP_SQL);
        List<Map<String, String>> result = new ArrayList<>(rows.size());
        int index = 1;
        for (Map<String, String> row : rows) {
            int orderCount = intValue(row, "order_count");
            int nullCandidateCount = intValue(row, "null_candidate_count");
            int distinctCandidateCount = intValue(row, "distinct_candidate_count");
            String derivability = nullCandidateCount == 0 && distinctCandidateCount == orderCount
                    ? "UNIQUE_DERIVABLE"
                    : "NOT_UNIQUE_DERIVABLE";
            Map<String, String> out = new LinkedHashMap<>();
            out.put("audit_id", auditId("HD-BKEY", index++));
            out.put("derivability", derivability);
            out.putAll(row);
            out.put("suggested_action", "UNIQUE_DERIVABLE".equals(derivability)
                    ? "本阶段不回填；下一阶段可按候选键逐条回填"
                    : "不得自动回填；需人工确认有效记录与候选键冲突");
            result.add(out);
        }
        return result;
    }

    List<Map<String, String>> auditParentStatuses() throws SQLException {
        List<Map<String, String>> rows = query(PARENT_STATUS_SQL);
        List<Map<String, String>> result = new ArrayList<>(rows.size());
        int index = 1;
        for (Map<String, String> row : rows) {
            ParentStatusResult status = HistoricalTradeAuditRules.recomputeParentStatus(new ParentStatusStats(
                    row.get("current_status"),
                    intValue(row, "order_count"),
                    intValue(row, "actionable_order_count"),
                    intValue(row, "cancelled_order_count"),
                    intValue(row, "created_order_count"),
                    intValue(row, "success_or_recovered_order_count"),
                    intValue(row, "open_error_count"),
                    intValue(row, "active_retry_order_count")));
            Map<String, String> out = new LinkedHashMap<>();
            out.put("audit_id", auditId("HD-PARENT", index++));
            out.putAll(row);
            out.put("suggested_status", status.suggestedStatus());
            out.put("safe_auto_fix", String.valueOf(status.safelyAutoFixable()
                    && intValue(row, "duplicate_account_order_count") == 0));
            out.put("inconsistency_reason", status.reason());
            out.put("suggested_action", "true".equals(out.get("safe_auto_fix"))
                    ? "下一阶段可通过幂等数据修复更新父任务状态"
                    : "存在未完成子交易、重复交易或差错链路，需人工确认");
            result.add(out);
        }
        return result;
    }

    List<Map<String, String>> auditConsistencyViolations() throws SQLException {
        List<Map<String, String>> rows = query(CONSISTENCY_SQL);
        List<Map<String, String>> result = new ArrayList<>(rows.size());
        int index = 1;
        for (Map<String, String> row : rows) {
            Map<String, String> out = new LinkedHashMap<>();
            out.put("audit_id", auditId("HD-CONSISTENCY", index++));
            out.putAll(row);
            result.add(out);
        }
        return result;
    }

    private List<Map<String, String>> auditSummary(List<Map<String, String>> repeatRows,
                                                   List<Map<String, String>> businessKeyRows,
                                                   List<Map<String, String>> parentRows,
                                                   List<Map<String, String>> violationRows) throws SQLException {
        List<Map<String, String>> rows = new ArrayList<>();
        rows.add(metric("generated_at", LocalDateTime.now().toString()));
        rows.add(metric("duplicate_task_account_groups", String.valueOf(repeatRows.size())));
        rows.add(metric("null_business_key_suspicious_groups", String.valueOf(businessKeyRows.size())));
        rows.add(metric("unique_derivable_null_business_key_groups", countBy(businessKeyRows, "derivability", "UNIQUE_DERIVABLE")));
        rows.add(metric("parent_status_exception_groups", String.valueOf(parentRows.size())));
        rows.add(metric("consistency_violations", String.valueOf(violationRows.size())));
        for (Map<String, String> row : query(SUMMARY_COUNT_SQL)) {
            rows.add(metric(row.get("metric"), row.get("value")));
        }
        return rows;
    }

    private List<Map<String, String>> query(String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            connection.setReadOnly(true);
            statement.setFetchSize(500);
            try (ResultSet rs = statement.executeQuery(AuditSqlDialect.adapt(connection, sql))) {
                ResultSetMetaData metaData = rs.getMetaData();
                List<Map<String, String>> rows = new ArrayList<>();
                while (rs.next()) {
                    Map<String, String> row = new LinkedHashMap<>();
                    for (int i = 1; i <= metaData.getColumnCount(); i++) {
                        Object value = rs.getObject(i);
                        row.put(metaData.getColumnLabel(i), value == null ? "" : String.valueOf(value));
                    }
                    rows.add(row);
                }
                return rows;
            }
        }
    }

    private void writeCsv(Path path, List<Map<String, String>> rows) throws IOException {
        List<String> headers = rows.isEmpty() ? List.of("empty") : new ArrayList<>(rows.get(0).keySet());
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            writer.write(String.join(",", headers));
            writer.newLine();
            for (Map<String, String> row : rows) {
                List<String> values = new ArrayList<>(headers.size());
                for (String header : headers) {
                    values.add(csv(row.get(header)));
                }
                writer.write(String.join(",", values));
                writer.newLine();
            }
        }
    }

    private Map<String, String> metric(String metric, String value) {
        Map<String, String> row = new LinkedHashMap<>();
        row.put("metric", metric);
        row.put("value", value == null ? "" : value);
        return row;
    }

    private String countBy(List<Map<String, String>> rows, String key, String value) {
        return String.valueOf(rows.stream().filter(row -> Objects.equals(value, row.get(key))).count());
    }

    private String classificationReason(DuplicateClassification classification, Map<String, String> row) {
        return switch (classification) {
            case A -> "多张有效订单均未下单且无交割/费用/差错副作用";
            case B -> "仅一张订单进入执行或副作用链路";
            case C -> "多张订单进入执行，但仅一张存在成功或部分成功交割";
            case D -> "多张订单存在成功交割，但费用入账证据不超过一张";
            case E -> "多张订单存在成功交割且多张订单有费用入账证据";
            case F -> "状态、交割或关联证据不足以可靠归类";
        } + "; order_ids=" + row.get("order_ids");
    }

    private int intValue(Map<String, String> row, String key) {
        String value = row.get(key);
        if (value == null || value.isBlank()) {
            return 0;
        }
        return new BigDecimal(value).intValue();
    }

    private String auditId(String prefix, int index) {
        return prefix + "-" + String.format("%03d", index);
    }

    private String csv(String value) {
        String text = value == null ? "" : value;
        if (text.contains("\"")) {
            text = text.replace("\"", "\"\"");
        }
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return "\"" + text + "\"";
        }
        return text;
    }

    public record AuditRunResult(Path outputDir, int duplicateGroupCount, int nullBusinessKeyGroupCount,
                                 int parentExceptionCount, int consistencyViolationCount) {
    }

    private static final String DUPLICATE_TASK_ACCOUNT_SQL = """
            WITH order_audit AS (
                SELECT
                    o.id,
                    o.order_no,
                    o.task_id,
                    o.account_rebalance_id,
                    o.wealth_account_id,
                    o.product_id,
                    COALESCE(o.order_type, '') AS order_type,
                    COALESCE(o.source_type, '') AS source_type,
                    COALESCE(o.status, '') AS status,
                    o.business_key,
                    o.created_at,
                    o.updated_at,
                    CASE WHEN o.status IN ('SUBMITTED','PROCESSING','PARTIAL_CONFIRMED','CONFIRMED','SUCCESS','FAILED') THEN 1 ELSE 0 END AS submitted_flag,
                    (SELECT GROUP_CONCAT(DISTINCT i.fund_id ORDER BY i.fund_id SEPARATOR '|') FROM trade_order_item i WHERE i.order_id = o.id) AS fund_ids,
                    (SELECT GROUP_CONCAT(DISTINCT i.direction ORDER BY i.direction SEPARATOR '|') FROM trade_order_item i WHERE i.order_id = o.id) AS directions,
                    (SELECT COALESCE(SUM(i.amount),0) FROM trade_order_item i WHERE i.order_id = o.id) AS requested_amount,
                    (SELECT COALESCE(SUM(i.share_amount),0) FROM trade_order_item i WHERE i.order_id = o.id) AS requested_share,
                    (SELECT COUNT(*) FROM delivery_order d WHERE d.order_id = o.id) AS delivery_count,
                    (SELECT COUNT(*) FROM delivery_order d WHERE d.order_id = o.id AND d.result IN ('SUCCESS','PARTIAL_SUCCESS')) AS success_delivery_count,
                    (SELECT GROUP_CONCAT(d.id ORDER BY d.id SEPARATOR '|') FROM delivery_order d WHERE d.order_id = o.id) AS delivery_ids,
                    (SELECT GROUP_CONCAT(d.delivery_no ORDER BY d.id SEPARATOR '|') FROM delivery_order d WHERE d.order_id = o.id) AS delivery_nos,
                    (SELECT GROUP_CONCAT(d.result ORDER BY d.id SEPARATOR '|') FROM delivery_order d WHERE d.order_id = o.id) AS delivery_results,
                    (SELECT COALESCE(SUM(d.confirmed_amount),0) FROM delivery_order d WHERE d.order_id = o.id AND d.result IN ('SUCCESS','PARTIAL_SUCCESS')) AS confirmed_amount,
                    (SELECT COALESCE(SUM(d.confirmed_share),0) FROM delivery_order d WHERE d.order_id = o.id AND d.result IN ('SUCCESS','PARTIAL_SUCCESS')) AS confirmed_share,
                    (SELECT COUNT(*) FROM fee_detail f WHERE f.trade_order_id = o.id OR f.order_id = o.id OR f.settlement_id IN (SELECT d.id FROM delivery_order d WHERE d.order_id = o.id)) AS fee_count,
                    (SELECT COUNT(*) FROM error_trade_record e WHERE e.order_id = o.id OR e.settlement_id IN (SELECT d.id FROM delivery_order d WHERE d.order_id = o.id)) AS error_count,
                    (SELECT GROUP_CONCAT(e.id ORDER BY e.id SEPARATOR '|') FROM error_trade_record e WHERE e.order_id = o.id OR e.settlement_id IN (SELECT d.id FROM delivery_order d WHERE d.order_id = o.id)) AS error_ids,
                    (SELECT COUNT(*) FROM trade_order r WHERE r.original_order_id = o.id OR r.error_record_id IN (SELECT e.id FROM error_trade_record e WHERE e.order_id = o.id)) AS retry_count,
                    (SELECT GROUP_CONCAT(r.id ORDER BY r.id SEPARATOR '|') FROM trade_order r WHERE r.original_order_id = o.id OR r.error_record_id IN (SELECT e.id FROM error_trade_record e WHERE e.order_id = o.id)) AS retry_order_ids,
                    (SELECT COUNT(*) FROM client_message m WHERE m.related_id = o.id AND m.related_type IN ('TRADE_ORDER','ORDER','TRADE')) AS client_message_count
                FROM trade_order o
                WHERE o.task_id IS NOT NULL
                  AND (o.order_type IS NULL OR o.order_type <> 'ERROR_RETRY')
                  AND o.status NOT IN ('CANCELLED','REJECTED')
            )
            SELECT
                task_id,
                wealth_account_id,
                MIN(account_rebalance_id) AS account_rebalance_id,
                MIN(product_id) AS product_id,
                COUNT(*) AS order_count,
                SUM(submitted_flag) AS submitted_order_count,
                SUM(CASE WHEN delivery_count > 0 THEN 1 ELSE 0 END) AS delivery_order_count,
                SUM(CASE WHEN success_delivery_count > 0 THEN 1 ELSE 0 END) AS success_delivery_order_count,
                SUM(CASE WHEN fee_count > 0 THEN 1 ELSE 0 END) AS fee_linked_order_count,
                SUM(error_count) AS error_record_count,
                SUM(CASE WHEN submitted_flag = 1 OR delivery_count > 0 OR fee_count > 0 OR error_count > 0 THEN 1 ELSE 0 END) AS side_effect_order_count,
                GROUP_CONCAT(id ORDER BY id SEPARATOR '|') AS order_ids,
                GROUP_CONCAT(order_no ORDER BY id SEPARATOR '|') AS order_nos,
                GROUP_CONCAT(status ORDER BY id SEPARATOR '|') AS order_statuses,
                GROUP_CONCAT(COALESCE(business_key,'NULL') ORDER BY id SEPARATOR '|') AS business_keys,
                GROUP_CONCAT(fund_ids ORDER BY id SEPARATOR ';') AS fund_ids,
                GROUP_CONCAT(directions ORDER BY id SEPARATOR ';') AS directions,
                GROUP_CONCAT(requested_amount ORDER BY id SEPARATOR '|') AS requested_amounts,
                GROUP_CONCAT(requested_share ORDER BY id SEPARATOR '|') AS requested_shares,
                GROUP_CONCAT(delivery_ids ORDER BY id SEPARATOR ';') AS delivery_ids,
                GROUP_CONCAT(delivery_nos ORDER BY id SEPARATOR ';') AS delivery_nos,
                GROUP_CONCAT(delivery_results ORDER BY id SEPARATOR ';') AS delivery_results,
                SUM(confirmed_amount) AS confirmed_amount,
                SUM(confirmed_share) AS confirmed_share,
                SUM(fee_count) AS fee_count,
                GROUP_CONCAT(error_ids ORDER BY id SEPARATOR ';') AS error_ids,
                GROUP_CONCAT(retry_order_ids ORDER BY id SEPARATOR ';') AS retry_order_ids,
                SUM(client_message_count) AS client_message_count,
                MIN(created_at) AS first_created_at,
                MAX(updated_at) AS last_updated_at
            FROM order_audit
            GROUP BY task_id, wealth_account_id
            HAVING COUNT(*) > 1
            ORDER BY task_id, wealth_account_id
            """;

    private static final String NULL_BUSINESS_KEY_GROUP_SQL = """
            WITH key_audit AS (
                SELECT
                    o.*,
                    CASE
                        WHEN o.account_rebalance_id IS NOT NULL THEN CONCAT('AR:', o.account_rebalance_id)
                        WHEN o.error_record_id IS NOT NULL THEN CONCAT('ER:', o.error_record_id)
                        WHEN o.order_type = 'ERROR_RETRY' THEN NULL
                        WHEN o.task_id IS NOT NULL AND o.wealth_account_id IS NOT NULL THEN CONCAT('REB:', o.task_id, ':ACCOUNT:', o.wealth_account_id)
                        WHEN o.order_no IS NOT NULL AND o.order_no LIKE 'TO%' THEN CONCAT('CLIENT:', o.order_no)
                        ELSE NULL
                    END AS candidate_business_key,
                    CASE
                        WHEN o.account_rebalance_id IS NOT NULL THEN 'ACCOUNT_REBALANCE'
                        WHEN o.error_record_id IS NOT NULL THEN 'ERROR_RETRY'
                        WHEN o.order_type = 'ERROR_RETRY' THEN 'ERROR_RETRY_MISSING_ERROR_RECORD'
                        WHEN o.task_id IS NOT NULL AND o.wealth_account_id IS NOT NULL THEN 'REBALANCE_TASK_ACCOUNT'
                        WHEN o.order_no IS NOT NULL AND o.order_no LIKE 'TO%' THEN 'CLIENT_STANDALONE_ORDER'
                        ELSE 'INSUFFICIENT_SOURCE_FIELDS'
                    END AS candidate_reason
                FROM trade_order o
                WHERE o.business_key IS NULL
                  AND o.status NOT IN ('CANCELLED','REJECTED')
            )
            SELECT
                COALESCE(task_id,0) AS task_id,
                COALESCE(account_rebalance_id,0) AS account_rebalance_id,
                COALESCE(wealth_account_id,0) AS wealth_account_id,
                COALESCE(product_id,0) AS product_id,
                COALESCE(order_type,'') AS order_type,
                COALESCE(source_type,'') AS source_type,
                COALESCE(status,'') AS status,
                COUNT(*) AS order_count,
                SUM(CASE WHEN candidate_business_key IS NULL THEN 1 ELSE 0 END) AS null_candidate_count,
                COUNT(DISTINCT candidate_business_key) AS distinct_candidate_count,
                GROUP_CONCAT(id ORDER BY id SEPARATOR '|') AS order_ids,
                GROUP_CONCAT(order_no ORDER BY id SEPARATOR '|') AS order_nos,
                GROUP_CONCAT(candidate_business_key ORDER BY id SEPARATOR '|') AS candidate_business_keys,
                GROUP_CONCAT(candidate_reason ORDER BY id SEPARATOR '|') AS candidate_reasons,
                MIN(created_at) AS first_created_at,
                MAX(updated_at) AS last_updated_at
            FROM key_audit
            GROUP BY COALESCE(task_id,0), COALESCE(account_rebalance_id,0), COALESCE(wealth_account_id,0),
                     COALESCE(product_id,0), COALESCE(order_type,''), COALESCE(source_type,''), COALESCE(status,'')
            HAVING COUNT(*) > 1
            ORDER BY task_id, account_rebalance_id, wealth_account_id, product_id, order_type, source_type, status
            """;

    private static final String PARENT_STATUS_SQL = """
            WITH task_orders AS (
                SELECT
                    rt.id AS task_id,
                    rt.task_no,
                    rt.status AS current_status,
                    rt.task_status,
                    o.id AS order_id,
                    o.wealth_account_id,
                    o.status AS order_status,
                    CASE WHEN o.status NOT IN ('CANCELLED','REJECTED') THEN 1 ELSE 0 END AS actionable_flag,
                    CASE WHEN o.status = 'CANCELLED' THEN 1 ELSE 0 END AS cancelled_flag,
                    CASE WHEN o.status IN ('CREATED','PENDING_APPROVAL') THEN 1 ELSE 0 END AS created_flag,
                    CASE
                        WHEN o.status IN ('CONFIRMED','SUCCESS') THEN 1
                        WHEN o.status IN ('PARTIAL_CONFIRMED','FAILED')
                             AND EXISTS (SELECT 1 FROM error_trade_record e WHERE e.order_id = o.id)
                             AND NOT EXISTS (
                                 SELECT 1
                                 FROM error_trade_record e
                                 LEFT JOIN trade_order r ON r.id = e.retry_order_id
                                 WHERE e.order_id = o.id
                                   AND (e.handle_status <> 'RESOLVED' OR r.id IS NULL OR r.status NOT IN ('CONFIRMED','SUCCESS'))
                             )
                        THEN 1
                        ELSE 0
                    END AS success_or_recovered_flag,
                    (SELECT COUNT(*) FROM error_trade_record e WHERE e.order_id = o.id AND e.handle_status NOT IN ('RESOLVED','CLOSED','IGNORED')) AS open_error_count,
                    (SELECT COUNT(*) FROM trade_order r WHERE r.original_order_id = o.id AND r.order_type = 'ERROR_RETRY' AND r.status IN ('CREATED','PENDING_APPROVAL','SUBMITTED','PROCESSING','PARTIAL_CONFIRMED')) AS active_retry_order_count
                FROM rebalance_task rt
                JOIN trade_order o ON o.task_id = rt.id AND (o.order_type IS NULL OR o.order_type <> 'ERROR_RETRY')
                WHERE rt.status = 'COMPLETED'
            )
            SELECT
                task_id,
                task_no,
                current_status,
                task_status,
                COUNT(*) AS order_count,
                SUM(actionable_flag) AS actionable_order_count,
                SUM(cancelled_flag) AS cancelled_order_count,
                SUM(created_flag) AS created_order_count,
                SUM(success_or_recovered_flag) AS success_or_recovered_order_count,
                SUM(open_error_count) AS open_error_count,
                SUM(active_retry_order_count) AS active_retry_order_count,
                COUNT(*) - COUNT(DISTINCT wealth_account_id) AS duplicate_account_order_count,
                GROUP_CONCAT(CONCAT(order_id, ':', order_status) ORDER BY order_id SEPARATOR '|') AS child_order_statuses
            FROM task_orders
            GROUP BY task_id, task_no, current_status, task_status
            HAVING SUM(CASE WHEN order_status NOT IN ('CONFIRMED','SUCCESS','CANCELLED','REJECTED') THEN 1 ELSE 0 END) > 0
            ORDER BY task_id
            """;

    private static final String CONSISTENCY_SQL = """
            SELECT 'T01' AS rule_id, '交易与交割' AS rule_category, 'P1' AS severity,
                   o.task_id, o.order_no, d.delivery_no, o.wealth_account_id AS account_id, o.status AS current_status,
                   '未下单或终止交易不应有成功交割' AS expected_result, d.result AS actual_result,
                   d.confirmed_amount AS difference_amount, d.confirmed_share AS difference_share,
                   CONCAT('order_id=', o.id, ';delivery_id=', d.id) AS evidence,
                   '人工核对交割来源，禁止自动改状态' AS suggested_action
            FROM trade_order o JOIN delivery_order d ON d.order_id = o.id
            WHERE o.status IN ('CREATED','PENDING_APPROVAL','REJECTED','CANCELLED') AND d.result IN ('SUCCESS','PARTIAL_SUCCESS')
            UNION ALL
            SELECT 'T02','交易与交割','P1', o.task_id, o.order_no, NULL, o.wealth_account_id, o.status,
                   '成功交易必须有成功交割依据','无成功交割', NULL, NULL,
                   CONCAT('order_id=', o.id), '核对交割是否缺失或订单状态是否历史误置'
            FROM trade_order o
            WHERE o.status IN ('CONFIRMED','SUCCESS')
              AND NOT EXISTS (SELECT 1 FROM delivery_order d WHERE d.order_id = o.id AND d.result IN ('SUCCESS','PARTIAL_SUCCESS'))
            UNION ALL
            SELECT 'T03','交易与交割','P1', o.task_id, o.order_no, d.delivery_no, o.wealth_account_id, o.status,
                   '失败交易不应存在成功交割', d.result, d.confirmed_amount, d.confirmed_share,
                   CONCAT('order_id=', o.id, ';delivery_id=', d.id), '核对订单失败原因与交割入账'
            FROM trade_order o JOIN delivery_order d ON d.order_id = o.id
            WHERE o.status = 'FAILED' AND d.result IN ('SUCCESS','PARTIAL_SUCCESS')
            UNION ALL
            SELECT 'T04','交易与交割','P1', o.task_id, o.order_no, d.delivery_no, o.wealth_account_id, o.status,
                   '确认金额不得超过申请金额', CONCAT('confirmed=', d.confirmed_amount, ';requested=', i.amount),
                   d.confirmed_amount - i.amount, NULL,
                   CONCAT('order_item_id=', i.id, ';delivery_id=', d.id), '人工核对确认金额'
            FROM trade_order_item i JOIN trade_order o ON o.id = i.order_id JOIN delivery_order d ON d.order_item_id = i.id
            WHERE i.amount IS NOT NULL AND i.amount > 0 AND d.confirmed_amount IS NOT NULL AND d.confirmed_amount > i.amount
            UNION ALL
            SELECT 'T05','交易与交割','P1', o.task_id, o.order_no, d.delivery_no, o.wealth_account_id, o.status,
                   '确认份额不得超过申请份额', CONCAT('confirmed=', d.confirmed_share, ';requested=', i.share_amount),
                   NULL, d.confirmed_share - i.share_amount,
                   CONCAT('order_item_id=', i.id, ';delivery_id=', d.id), '人工核对确认份额'
            FROM trade_order_item i JOIN trade_order o ON o.id = i.order_id JOIN delivery_order d ON d.order_item_id = i.id
            WHERE i.share_amount IS NOT NULL AND i.share_amount > 0 AND d.confirmed_share IS NOT NULL AND d.confirmed_share > i.share_amount
            UNION ALL
            SELECT 'T06','交易与交割','P1', o.task_id, o.order_no, NULL, o.wealth_account_id, o.status,
                   '多次交割累计不得超过原申请金额', CONCAT('confirmed_sum=', SUM(COALESCE(d.confirmed_amount,0)), ';requested=', i.amount),
                   SUM(COALESCE(d.confirmed_amount,0)) - i.amount, NULL,
                   CONCAT('order_item_id=', i.id), '人工核对重复交割'
            FROM trade_order_item i JOIN trade_order o ON o.id = i.order_id JOIN delivery_order d ON d.order_item_id = i.id AND d.result IN ('SUCCESS','PARTIAL_SUCCESS')
            WHERE i.amount IS NOT NULL AND i.amount > 0
            GROUP BY o.task_id, o.order_no, o.wealth_account_id, o.status, i.id, i.amount
            HAVING SUM(COALESCE(d.confirmed_amount,0)) > i.amount
            UNION ALL
            SELECT 'T07','差错与补单','P1', o.task_id, o.order_no, NULL, o.wealth_account_id, o.status,
                   '补单累计不得超过原失败金额或份额',
                   CONCAT('retry_amount=', SUM(COALESCE(i.amount,0)), ';failed_amount=', e.failed_amount, ';retry_share=', SUM(COALESCE(i.share_amount,0)), ';failed_share=', e.failed_share),
                   GREATEST(SUM(COALESCE(i.amount,0)) - COALESCE(e.failed_amount,0), 0),
                   GREATEST(SUM(COALESCE(i.share_amount,0)) - COALESCE(e.failed_share,0), 0),
                   CONCAT('error_record_id=', e.id), '人工核对补单占用失败部分'
            FROM error_trade_record e JOIN trade_order o ON o.error_record_id = e.id JOIN trade_order_item i ON i.order_id = o.id
            WHERE o.status NOT IN ('CANCELLED','REJECTED','FAILED')
            GROUP BY e.id, e.failed_amount, e.failed_share, o.task_id, o.order_no, o.wealth_account_id, o.status
            HAVING (COALESCE(e.failed_amount,0) > 0 AND SUM(COALESCE(i.amount,0)) > COALESCE(e.failed_amount,0))
                OR (COALESCE(e.failed_share,0) > 0 AND SUM(COALESCE(i.share_amount,0)) > COALESCE(e.failed_share,0))
            UNION ALL
            SELECT 'H01','交割与持仓','P0', NULL, NULL, NULL, p.wealth_account_id, 'POSITION',
                   '持仓份额、市值和成本不得为负', CONCAT('share=', p.share_amount, ';market=', p.market_value, ';cost=', p.cost_amount),
                   p.market_value, p.share_amount,
                   CONCAT('position_id=', p.id, ';fund_id=', p.fund_id), '人工核对持仓来源并制定修复方案'
            FROM account_position p
            WHERE p.share_amount < 0 OR p.market_value < 0 OR p.cost_amount < 0
            UNION ALL
            SELECT 'H02','交割与持仓','P2', o.task_id, o.order_no, d.delivery_no, o.wealth_account_id, o.status,
                   '买入成功后应能追踪到账户持仓', '当前账户基金持仓不存在或为零',
                   d.confirmed_amount, d.confirmed_share,
                   CONCAT('order_item_id=', i.id, ';fund_id=', i.fund_id, ';delivery_id=', d.id),
                   '可能已后续赎回，需结合流水人工确认'
            FROM trade_order o JOIN trade_order_item i ON i.order_id = o.id JOIN delivery_order d ON d.order_item_id = i.id
            WHERE i.direction IN ('BUY','SUBSCRIBE') AND d.result IN ('SUCCESS','PARTIAL_SUCCESS')
              AND NOT EXISTS (SELECT 1 FROM account_position p WHERE p.wealth_account_id = o.wealth_account_id AND p.fund_id = i.fund_id AND p.share_amount > 0)
            UNION ALL
            SELECT 'F01','费用','P1', o.task_id, o.order_no, d.delivery_no, o.wealth_account_id, o.status,
                   '失败交割不应收取成功交易费用', CONCAT('fee_count=', COUNT(f.id)),
                   SUM(f.fee_amount), NULL,
                   CONCAT('delivery_id=', d.id), '人工核对费用是否应冲正'
            FROM delivery_order d JOIN trade_order o ON o.id = d.order_id JOIN fee_detail f ON f.settlement_id = d.id OR f.trade_order_id = o.id OR f.order_id = o.id
            WHERE d.result = 'FAILED'
            GROUP BY o.task_id, o.order_no, d.delivery_no, o.wealth_account_id, o.status, d.id
            HAVING COUNT(f.id) > 0
            UNION ALL
            SELECT 'F02','费用','P1', NULL, NULL, NULL, account_id, 'FEE',
                   '同一交易同类费用不应重复', CONCAT('duplicate_fee_count=', COUNT(*)),
                   SUM(fee_amount), NULL,
                   CONCAT('trade_order_id=', trade_order_id, ';fee_type=', fee_type, ';fee_date=', fee_date), '人工确认是否重复收费'
            FROM fee_detail
            WHERE trade_order_id IS NOT NULL
            GROUP BY account_id, trade_order_id, fee_type, fee_amount, fee_date
            HAVING COUNT(*) > 1
            UNION ALL
            SELECT 'E01','差错与补单','P1', o.task_id, o.order_no, d.delivery_no, o.wealth_account_id, o.status,
                   '失败或部分失败交割应有差错记录', '无差错记录',
                   d.confirmed_amount, d.confirmed_share,
                   CONCAT('delivery_id=', d.id), '补充人工差错识别或确认无需处理原因'
            FROM delivery_order d JOIN trade_order o ON o.id = d.order_id
            WHERE d.result IN ('FAILED','PARTIAL_SUCCESS')
              AND NOT EXISTS (SELECT 1 FROM error_trade_record e WHERE e.settlement_id = d.id)
            UNION ALL
            SELECT 'E02','差错与补单','P2', o.task_id, o.order_no, d.delivery_no, o.wealth_account_id, o.status,
                   '全部成功交割不应生成差错记录', CONCAT('error_count=', COUNT(e.id)),
                   d.confirmed_amount, d.confirmed_share,
                   CONCAT('delivery_id=', d.id), '人工核对差错记录是否历史遗留'
            FROM delivery_order d JOIN trade_order o ON o.id = d.order_id JOIN error_trade_record e ON e.settlement_id = d.id
            WHERE d.result = 'SUCCESS'
            GROUP BY o.task_id, o.order_no, d.delivery_no, o.wealth_account_id, o.status, d.id, d.confirmed_amount, d.confirmed_share
            UNION ALL
            SELECT 'E03','差错与补单','P1', o.task_id, o.order_no, NULL, o.wealth_account_id, o.status,
                   '已终态差错不应存在未完成补单', CONCAT('error_status=', e.handle_status, ';retry_status=', o.status),
                   NULL, NULL,
                   CONCAT('error_record_id=', e.id, ';retry_order_id=', o.id), '关闭补单前需人工核对'
            FROM error_trade_record e JOIN trade_order o ON o.error_record_id = e.id
            WHERE e.handle_status IN ('RESOLVED','CLOSED','IGNORED') AND o.status IN ('CREATED','PENDING_APPROVAL','SUBMITTED','PROCESSING','PARTIAL_CONFIRMED')
            UNION ALL
            SELECT 'E04','差错与补单','P1', o.task_id, o.order_no, NULL, o.wealth_account_id, o.status,
                   '补单必须追溯原交易、原交割和差错记录', '关联字段缺失',
                   NULL, NULL,
                   CONCAT('retry_order_id=', o.id, ';original_order_id=', COALESCE(o.original_order_id,0), ';original_delivery_id=', COALESCE(o.original_delivery_id,0), ';error_record_id=', COALESCE(o.error_record_id,0)),
                   '不得自动修复，需人工确认来源链路'
            FROM trade_order o
            WHERE o.order_type = 'ERROR_RETRY' AND (o.original_order_id IS NULL OR o.original_delivery_id IS NULL OR o.error_record_id IS NULL)
            """;

    private static final String ROW_COUNT_SQL = """
            SELECT 'trade_order' AS table_name, COUNT(*) AS row_count FROM trade_order
            UNION ALL SELECT 'delivery_order', COUNT(*) FROM delivery_order
            UNION ALL SELECT 'rebalance_task', COUNT(*) FROM rebalance_task
            UNION ALL SELECT 'account_rebalance', COUNT(*) FROM account_rebalance
            UNION ALL SELECT 'error_handling_task', COUNT(*) FROM error_handling_task
            UNION ALL SELECT 'account_position', COUNT(*) FROM account_position
            UNION ALL SELECT 'transaction_flow', COUNT(*) FROM transaction_flow
            UNION ALL SELECT 'fee_detail', COUNT(*) FROM fee_detail
            """;

    private static final String SUMMARY_COUNT_SQL = """
            SELECT 'account_rebalance_duplicate_groups' AS metric, COUNT(*) AS value FROM (
                SELECT account_rebalance_id FROM trade_order WHERE account_rebalance_id IS NOT NULL AND status NOT IN ('CANCELLED','REJECTED') GROUP BY account_rebalance_id HAVING COUNT(*) > 1
            ) t
            UNION ALL SELECT 'error_retry_duplicate_groups', COUNT(*) FROM (
                SELECT error_record_id FROM trade_order WHERE error_record_id IS NOT NULL AND order_type='ERROR_RETRY' AND status NOT IN ('CANCELLED','REJECTED') GROUP BY error_record_id HAVING COUNT(*) > 1
            ) t
            UNION ALL SELECT 'null_business_key_rows', COUNT(*) FROM trade_order WHERE business_key IS NULL
            UNION ALL SELECT 'terminal_error_with_active_retry', COUNT(*) FROM error_trade_record e JOIN trade_order o ON o.error_record_id=e.id WHERE e.handle_status IN ('RESOLVED','CLOSED','IGNORED') AND o.status IN ('CREATED','PENDING_APPROVAL','SUBMITTED','PROCESSING','PARTIAL_CONFIRMED')
            UNION ALL SELECT 'negative_position_rows', COUNT(*) FROM account_position WHERE share_amount < 0 OR market_value < 0 OR cost_amount < 0
            """;
}
