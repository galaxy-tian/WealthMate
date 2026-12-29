package com.example.advisor.trade.audit;

import com.example.advisor.trade.audit.TradeExceptionAuditRules.AuditDecision;
import com.example.advisor.trade.audit.TradeExceptionAuditRules.ErrorChainFacts;
import com.example.advisor.trade.audit.TradeExceptionAuditRules.FeeAuditFacts;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.io.BufferedWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class TradeExceptionChainAuditService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);

    private final DataSource dataSource;

    @Transactional(readOnly = true)
    public ExceptionAuditRunResult runAudit(Path outputDir) throws IOException, SQLException {
        Files.createDirectories(outputDir);
        List<Map<String, String>> feeRows = auditFailedSettlementFees();
        List<Map<String, String>> violationRows = auditErrorRuleViolations();
        List<Map<String, String>> errorChainRows = auditErrorChains();
        List<Map<String, String>> manualRows = manualReviewRows(feeRows, errorChainRows);

        writeCsv(outputDir.resolve("failed-settlement-fee-audit.csv"), feeRows);
        writeCsv(outputDir.resolve("trade-error-chain-violations.csv"), violationRows);
        writeCsv(outputDir.resolve("trade-error-chain-audit.csv"), errorChainRows);
        writeCsv(outputDir.resolve("manual-financial-review-required.csv"), manualRows);

        long distinctFeeIssues = feeRows.stream()
                .map(row -> row.get("fee_id"))
                .filter(value -> value != null && !value.isBlank())
                .distinct()
                .count();
        return new ExceptionAuditRunResult(outputDir, feeRows.size(), (int) distinctFeeIssues,
                violationRows.size(), errorChainRows.size(), manualRows.size());
    }

    private List<Map<String, String>> auditFailedSettlementFees() throws SQLException {
        List<Map<String, String>> rows = query(FEE_AUDIT_SQL);
        List<Map<String, String>> result = new ArrayList<>(rows.size());
        int index = 1;
        for (Map<String, String> row : rows) {
            boolean linkedToFailedDelivery = Objects.equals(row.get("fee_settlement_id"), row.get("delivery_order_id"));
            boolean feeMatchesSuccessfulPart = TradeExceptionAuditRules.matchesSuccessfulFee(
                    decimal(row, "successful_amount"), decimal(row, "fee_rate"), decimal(row, "fee_amount"));
            AuditDecision decision = TradeExceptionAuditRules.classifyFee(new FeeAuditFacts(
                    decimal(row, "fee_amount"),
                    intValue(row, "cash_flow_count"),
                    decimal(row, "cash_flow_amount"),
                    intValue(row, "refund_flow_count"),
                    decimal(row, "refund_flow_amount"),
                    intValue(row, "duplicate_fee_count"),
                    intValue(row, "successful_detail_count"),
                    linkedToFailedDelivery,
                    feeMatchesSuccessfulPart));

            Map<String, String> out = new LinkedHashMap<>();
            out.put("audit_no", auditId("FEE", index++));
            out.put("fee_id", row.get("fee_id"));
            out.put("fee_no", row.get("fee_no"));
            out.put("trade_order_id", row.get("trade_order_id"));
            out.put("trade_order_no", row.get("order_no"));
            out.put("delivery_order_id", row.get("delivery_order_id"));
            out.put("delivery_no", row.get("delivery_no"));
            out.put("wealth_account_id", row.get("wealth_account_id"));
            out.put("fee_type", row.get("fee_type"));
            out.put("fee_amount", row.get("fee_amount"));
            out.put("fee_status", row.get("fee_status"));
            out.put("fee_rate", row.get("fee_rate"));
            out.put("calculation_base", row.get("calculation_base"));
            out.put("delivery_status", row.get("delivery_status"));
            out.put("trade_direction", row.get("direction"));
            out.put("trade_order_status", row.get("trade_order_status"));
            out.put("successful_detail_count", row.get("successful_detail_count"));
            out.put("successful_amount", row.get("successful_amount"));
            out.put("successful_quantity", row.get("successful_quantity"));
            out.put("cash_flow_id", intValue(row, "cash_flow_count") == 0 ? "" : row.get("cash_flow_id"));
            out.put("cash_flow_amount", intValue(row, "cash_flow_count") == 0 ? "" : row.get("cash_flow_amount"));
            out.put("refund_flow_id", intValue(row, "refund_flow_count") == 0 ? "" : row.get("refund_flow_id"));
            out.put("refund_flow_amount", intValue(row, "refund_flow_count") == 0 ? "" : row.get("refund_flow_amount"));
            out.put("net_cash_impact", netCashImpact(row));
            out.put("duplicate_fee_count", row.get("duplicate_fee_count"));
            out.put("classification", decision.classification());
            out.put("risk_level", decision.riskLevel());
            out.put("evidence", feeEvidence(row, linkedToFailedDelivery, feeMatchesSuccessfulPart));
            out.put("suggested_action", decision.suggestedAction());
            result.add(out);
        }
        return result;
    }

    private List<Map<String, String>> auditErrorRuleViolations() throws SQLException {
        List<Map<String, String>> rows = query(ERROR_RULE_VIOLATION_SQL);
        List<Map<String, String>> result = new ArrayList<>(rows.size());
        int index = 1;
        for (Map<String, String> row : rows) {
            Map<String, String> out = new LinkedHashMap<>();
            out.put("violation_no", auditId("ERR-V", index++));
            out.putAll(row);
            result.add(out);
        }
        return result;
    }

    private List<Map<String, String>> auditErrorChains() throws SQLException {
        List<Map<String, String>> result = new ArrayList<>();
        int index = 1;
        for (Map<String, String> row : query(ERROR_MISSING_RECORD_CHAIN_SQL)) {
            AuditDecision decision = TradeExceptionAuditRules.classifyErrorChain(new ErrorChainFacts(
                    true, false, false, false, false, false,
                    false, false, false, false, false, false));
            Map<String, String> out = errorOutputBase(auditId("ERR", index++), row);
        out.put("classification", decision.classification());
        out.put("issue_tags", e01Tags(row));
        out.put("risk_level", decision.riskLevel());
        out.put("requested_excess_amount", "");
        out.put("requested_excess_quantity", "");
        out.put("actual_excess_amount", "");
        out.put("actual_excess_quantity", "");
        out.put("suggested_action", decision.suggestedAction());
        result.add(out);
        }
        for (Map<String, String> row : query(ERROR_RETRY_TRACE_CHAIN_SQL)) {
            BigDecimal failedAmount = nullableDecimal(row, "failed_amount");
            BigDecimal failedQuantity = nullableDecimal(row, "failed_quantity");
            BigDecimal retryAmount = decimal(row, "retry_amount");
            BigDecimal retryQuantity = decimal(row, "retry_quantity");
            BigDecimal retrySuccessAmount = decimal(row, "retry_success_amount");
            BigDecimal retrySuccessQuantity = decimal(row, "retry_success_quantity");
            boolean hasFailedAmount = failedAmount != null && failedAmount.compareTo(BigDecimal.ZERO) > 0;
            boolean hasFailedQuantity = failedQuantity != null && failedQuantity.compareTo(BigDecimal.ZERO) > 0;
            boolean retryRequestExceeds = (hasFailedAmount && retryAmount.compareTo(failedAmount) > 0)
                    || (hasFailedQuantity && retryQuantity.compareTo(failedQuantity) > 0);
            boolean retrySettlementExceeds = (hasFailedAmount && retrySuccessAmount.compareTo(failedAmount) > 0)
                    || (hasFailedQuantity && retrySuccessQuantity.compareTo(failedQuantity) > 0);
            boolean retryMissingTraceability = intValue(row, "missing_original_order_count") > 0
                    || intValue(row, "missing_original_delivery_count") > 0
                    || intValue(row, "missing_error_record_count") > 0;
            boolean duplicateEffectiveRetry = intValue(row, "active_retry_count") > 1;
            AuditDecision decision = TradeExceptionAuditRules.classifyErrorChain(new ErrorChainFacts(
                    false, false, false, false, duplicateEffectiveRetry,
                    retryRequestExceeds || retrySettlementExceeds,
                    false, false, false, retryMissingTraceability,
                    retrySettlementExceeds, false));

            Map<String, String> out = errorOutputBase(auditId("ERR", index++), row);
            out.put("classification", decision.classification());
            out.put("issue_tags", e04Tags(row, retryRequestExceeds, retrySettlementExceeds));
            out.put("risk_level", decision.riskLevel());
            out.put("requested_excess_amount", positiveDelta(retryAmount, failedAmount));
            out.put("requested_excess_quantity", positiveDelta(retryQuantity, failedQuantity));
            out.put("actual_excess_amount", positiveDelta(retrySuccessAmount, failedAmount));
            out.put("actual_excess_quantity", positiveDelta(retrySuccessQuantity, failedQuantity));
            out.put("suggested_action", decision.suggestedAction());
            result.add(out);
        }
        return result;
    }

    private Map<String, String> errorOutputBase(String auditNo, Map<String, String> row) {
        Map<String, String> out = new LinkedHashMap<>();
        out.put("audit_no", auditNo);
        out.put("source_rule_ids", row.get("source_rule_ids"));
        out.put("chain_key", row.get("chain_key"));
        out.put("error_task_id", row.get("error_task_id"));
        out.put("error_record_id", row.get("error_record_id"));
        out.put("original_trade_order_id", row.get("original_trade_order_id"));
        out.put("original_trade_order_no", row.get("original_trade_order_no"));
        out.put("original_delivery_order_id", row.get("original_delivery_order_id"));
        out.put("original_delivery_no", row.get("original_delivery_no"));
        out.put("wealth_account_id", row.get("wealth_account_id"));
        out.put("original_fund_id", row.get("original_fund_id"));
        out.put("replacement_fund_id", row.get("replacement_fund_id"));
        out.put("failed_reason", row.get("failed_reason"));
        out.put("original_amount", row.get("original_amount"));
        out.put("original_quantity", row.get("original_quantity"));
        out.put("successful_amount", row.get("successful_amount"));
        out.put("successful_quantity", row.get("successful_quantity"));
        out.put("failed_amount", row.get("failed_amount"));
        out.put("failed_quantity", row.get("failed_quantity"));
        out.put("retry_order_id", row.get("retry_order_id"));
        out.put("retry_order_no", row.get("retry_order_no"));
        out.put("retry_business_key", row.get("retry_business_key"));
        out.put("retry_amount", row.get("retry_amount"));
        out.put("retry_quantity", row.get("retry_quantity"));
        out.put("retry_status", row.get("retry_status"));
        out.put("retry_delivery_status", row.get("retry_delivery_status"));
        out.put("retry_success_amount", row.get("retry_success_amount"));
        out.put("retry_success_quantity", row.get("retry_success_quantity"));
        out.put("error_status", row.get("error_status"));
        out.put("still_pending_part", row.get("still_pending_part"));
        out.put("duplicate_retry_count", row.get("duplicate_retry_count"));
        out.put("state_conflict", row.get("state_conflict"));
        out.put("evidence", row.get("evidence"));
        return out;
    }

    private List<Map<String, String>> manualReviewRows(List<Map<String, String>> feeRows,
                                                       List<Map<String, String>> errorChainRows) {
        List<Map<String, String>> rows = new ArrayList<>();
        for (Map<String, String> row : feeRows) {
            if (Set.of("FEE-D", "FEE-E", "FEE-F").contains(row.get("classification"))) {
                Map<String, String> out = manualBase(row, "FAILED_SETTLEMENT_FEE");
                out.put("amount", row.get("net_cash_impact"));
                out.put("quantity", "");
                out.put("fee_amount", row.get("fee_amount"));
                out.put("required_confirmation", "确认费用是否实际扣款、是否需要退款或冲正");
                rows.add(out);
            }
        }
        for (Map<String, String> row : errorChainRows) {
            String classification = row.get("classification");
            if (Set.of("ERR-F", "ERR-G", "ERR-I", "ERR-J", "ERR-K").contains(classification)) {
                Map<String, String> out = manualBase(row, "TRADE_ERROR_CHAIN");
                out.put("amount", firstText(row.get("actual_excess_amount"), row.get("requested_excess_amount"), row.get("retry_amount")));
                out.put("quantity", firstText(row.get("actual_excess_quantity"), row.get("requested_excess_quantity"), row.get("retry_quantity")));
                out.put("fee_amount", "");
                out.put("required_confirmation", "ERR-G".equals(classification)
                        ? "核对补单是否超过失败部分，并确认资金/持仓是否需要冲正"
                        : "补单缺少可追溯来源，确认是否取消、补关联或人工保留");
                rows.add(out);
            }
        }
        int index = 1;
        for (Map<String, String> row : rows) {
            row.put("review_no", auditId("MANUAL", index++));
        }
        return rows;
    }

    private Map<String, String> manualBase(Map<String, String> source, String sourceType) {
        Map<String, String> out = new LinkedHashMap<>();
        out.put("review_no", "");
        out.put("source_audit_no", source.get("audit_no"));
        out.put("source_type", sourceType);
        out.put("classification", source.get("classification"));
        out.put("risk_level", source.get("risk_level"));
        out.put("wealth_account_id", source.get("wealth_account_id"));
        out.put("trade_order_id", firstText(source.get("trade_order_id"), source.get("original_trade_order_id"), source.get("retry_order_id")));
        out.put("delivery_order_id", firstText(source.get("delivery_order_id"), source.get("original_delivery_order_id")));
        out.put("evidence", source.get("evidence"));
        out.put("suggested_action", source.get("suggested_action"));
        return out;
    }

    private String feeEvidence(Map<String, String> row, boolean linkedToFailedDelivery, boolean feeMatchesSuccessfulPart) {
        return "fee_settlement_id=" + row.get("fee_settlement_id")
                + ";fee_trade_order_id=" + row.get("fee_trade_order_id")
                + ";linked_to_failed_delivery=" + linkedToFailedDelivery
                + ";cash_flow_count=" + row.get("cash_flow_count")
                + ";refund_flow_count=" + row.get("refund_flow_count")
                + ";successful_detail_count=" + row.get("successful_detail_count")
                + ";fee_matches_successful_part=" + feeMatchesSuccessfulPart
                + ";duplicate_fee_count=" + row.get("duplicate_fee_count");
    }

    private String e01Tags(Map<String, String> row) {
        Set<String> tags = new LinkedHashSet<>();
        tags.add("MISSING_ERROR_RECORD");
        if ("PARTIAL_SUCCESS".equals(row.get("original_delivery_status"))) {
            tags.add("PARTIAL_FAILED_REMAINDER");
        }
        if (hasText(row.get("error_task_id"))) {
            tags.add("LEGACY_TASK_EXISTS_WITHOUT_ERROR_RECORD");
        }
        return String.join("|", tags);
    }

    private String e04Tags(Map<String, String> row, boolean retryRequestExceeds, boolean retrySettlementExceeds) {
        Set<String> tags = new LinkedHashSet<>();
        if (intValue(row, "missing_original_order_count") > 0) {
            tags.add("MISSING_ORIGINAL_ORDER");
        }
        if (intValue(row, "missing_original_delivery_count") > 0) {
            tags.add("MISSING_ORIGINAL_DELIVERY");
        }
        if (intValue(row, "missing_error_record_count") > 0) {
            tags.add("MISSING_ERROR_RECORD");
        }
        if (intValue(row, "retry_item_count") == 0) {
            tags.add("RETRY_DETAIL_MISSING");
        }
        if (!hasText(row.get("retry_delivery_status"))) {
            tags.add("RETRY_DELIVERY_MISSING");
        }
        if (intValue(row, "duplicate_retry_count") > 1) {
            tags.add("MULTIPLE_RETRY_FOR_ORIGIN");
        }
        if (intValue(row, "active_retry_count") > 0) {
            tags.add("ACTIVE_TRACELESS_RETRY");
        }
        if (intValue(row, "confirmed_retry_order_count") > 0 && intValue(row, "missing_error_record_count") > 0) {
            tags.add("RETRY_CONFIRMED_WITHOUT_ERROR_RECORD");
        }
        if (retryRequestExceeds) {
            tags.add("RETRY_REQUEST_EXCEEDS_FAILED");
        }
        if (retrySettlementExceeds) {
            tags.add("RETRY_SETTLEMENT_EXCEEDS_FAILED");
        }
        return String.join("|", tags);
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

    private String netCashImpact(Map<String, String> row) {
        if (intValue(row, "cash_flow_count") == 0 && intValue(row, "refund_flow_count") == 0) {
            return amount(ZERO);
        }
        return amount(decimal(row, "cash_flow_amount").add(decimal(row, "refund_flow_amount")));
    }

    private String positiveDelta(BigDecimal value, BigDecimal baseline) {
        if (baseline == null || baseline.compareTo(BigDecimal.ZERO) <= 0) {
            return "";
        }
        BigDecimal delta = value.subtract(baseline);
        return delta.compareTo(BigDecimal.ZERO) > 0 ? amount(delta) : "";
    }

    private BigDecimal decimal(Map<String, String> row, String key) {
        String value = row.get(key);
        if (value == null || value.isBlank()) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(value);
    }

    private BigDecimal nullableDecimal(Map<String, String> row, String key) {
        String value = row.get(key);
        if (value == null || value.isBlank()) {
            return null;
        }
        return new BigDecimal(value);
    }

    private int intValue(Map<String, String> row, String key) {
        String value = row.get(key);
        if (value == null || value.isBlank()) {
            return 0;
        }
        return new BigDecimal(value).intValue();
    }

    private String amount(BigDecimal value) {
        if (value == null) {
            return "";
        }
        return value.setScale(6, RoundingMode.HALF_UP).toPlainString();
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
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

    public record ExceptionAuditRunResult(Path outputDir, int feeRawCount, int distinctFeeIssueCount,
                                          int errorViolationCount, int errorChainCount, int manualReviewCount) {
    }

    private static final String FEE_AUDIT_SQL = """
            SELECT
                d.id AS delivery_order_id,
                d.delivery_no,
                d.result AS delivery_status,
                d.direction,
                o.id AS trade_order_id,
                o.order_no,
                o.status AS trade_order_status,
                o.order_type,
                o.wealth_account_id,
                o.product_id,
                f.id AS fee_id,
                f.fee_no,
                f.fee_type,
                f.fee_amount,
                f.status AS fee_status,
                f.fee_rate,
                f.calculation_base,
                f.fee_date,
                f.charge_date,
                f.create_time,
                f.created_at AS fee_created_at,
                f.settlement_id AS fee_settlement_id,
                f.trade_order_id AS fee_trade_order_id,
                f.order_id AS fee_order_id,
                (SELECT COUNT(*)
                   FROM delivery_order sd
                  WHERE sd.order_id = o.id
                    AND sd.result IN ('SUCCESS','PARTIAL_SUCCESS')) AS successful_detail_count,
                (SELECT COALESCE(SUM(sd.confirmed_amount),0)
                   FROM delivery_order sd
                  WHERE sd.order_id = o.id
                    AND sd.result IN ('SUCCESS','PARTIAL_SUCCESS')) AS successful_amount,
                (SELECT COALESCE(SUM(sd.confirmed_share),0)
                   FROM delivery_order sd
                  WHERE sd.order_id = o.id
                    AND sd.result IN ('SUCCESS','PARTIAL_SUCCESS')) AS successful_quantity,
                (SELECT GROUP_CONCAT(sd.id ORDER BY sd.id SEPARATOR '|')
                   FROM delivery_order sd
                  WHERE sd.order_id = o.id
                    AND sd.result IN ('SUCCESS','PARTIAL_SUCCESS')) AS successful_delivery_ids,
                (SELECT COUNT(*)
                   FROM transaction_flow tf
                  WHERE tf.account_id = f.account_id
                    AND tf.product_id = f.product_id
                    AND UPPER(tf.flow_type) = 'FEE'
                    AND ABS(ABS(tf.amount) - ABS(f.fee_amount)) < 0.000001
                    AND ABS(TIMESTAMPDIFF(DAY, DATE(tf.flow_time),
                        COALESCE(f.charge_date, f.fee_date, DATE(f.create_time), DATE(f.created_at)))) <= 1) AS cash_flow_count,
                (SELECT GROUP_CONCAT(tf.id ORDER BY tf.id SEPARATOR '|')
                   FROM transaction_flow tf
                  WHERE tf.account_id = f.account_id
                    AND tf.product_id = f.product_id
                    AND UPPER(tf.flow_type) = 'FEE'
                    AND ABS(ABS(tf.amount) - ABS(f.fee_amount)) < 0.000001
                    AND ABS(TIMESTAMPDIFF(DAY, DATE(tf.flow_time),
                        COALESCE(f.charge_date, f.fee_date, DATE(f.create_time), DATE(f.created_at)))) <= 1) AS cash_flow_id,
                (SELECT COALESCE(SUM(tf.amount),0)
                   FROM transaction_flow tf
                  WHERE tf.account_id = f.account_id
                    AND tf.product_id = f.product_id
                    AND UPPER(tf.flow_type) = 'FEE'
                    AND ABS(ABS(tf.amount) - ABS(f.fee_amount)) < 0.000001
                    AND ABS(TIMESTAMPDIFF(DAY, DATE(tf.flow_time),
                        COALESCE(f.charge_date, f.fee_date, DATE(f.create_time), DATE(f.created_at)))) <= 1) AS cash_flow_amount,
                (SELECT COUNT(*)
                   FROM transaction_flow tf
                  WHERE tf.account_id = f.account_id
                    AND tf.product_id = f.product_id
                    AND ABS(ABS(tf.amount) - ABS(f.fee_amount)) < 0.000001
                    AND (UPPER(tf.flow_type) IN ('FEE_REFUND','FEE_REVERSAL','REFUND','REVERSAL')
                         OR tf.remark LIKE '%退款%' OR tf.remark LIKE '%冲正%' OR LOWER(tf.remark) LIKE '%refund%'
                         OR LOWER(tf.remark) LIKE '%reversal%')) AS refund_flow_count,
                (SELECT GROUP_CONCAT(tf.id ORDER BY tf.id SEPARATOR '|')
                   FROM transaction_flow tf
                  WHERE tf.account_id = f.account_id
                    AND tf.product_id = f.product_id
                    AND ABS(ABS(tf.amount) - ABS(f.fee_amount)) < 0.000001
                    AND (UPPER(tf.flow_type) IN ('FEE_REFUND','FEE_REVERSAL','REFUND','REVERSAL')
                         OR tf.remark LIKE '%退款%' OR tf.remark LIKE '%冲正%' OR LOWER(tf.remark) LIKE '%refund%'
                         OR LOWER(tf.remark) LIKE '%reversal%')) AS refund_flow_id,
                (SELECT COALESCE(SUM(tf.amount),0)
                   FROM transaction_flow tf
                  WHERE tf.account_id = f.account_id
                    AND tf.product_id = f.product_id
                    AND ABS(ABS(tf.amount) - ABS(f.fee_amount)) < 0.000001
                    AND (UPPER(tf.flow_type) IN ('FEE_REFUND','FEE_REVERSAL','REFUND','REVERSAL')
                         OR tf.remark LIKE '%退款%' OR tf.remark LIKE '%冲正%' OR LOWER(tf.remark) LIKE '%refund%'
                         OR LOWER(tf.remark) LIKE '%reversal%')) AS refund_flow_amount,
                (SELECT COUNT(*)
                   FROM fee_detail df
                  WHERE df.account_id = f.account_id
                    AND df.product_id = f.product_id
                    AND (df.order_id <=> f.order_id)
                    AND (df.trade_order_id <=> f.trade_order_id)
                    AND (df.settlement_id <=> f.settlement_id)
                    AND df.fee_type = f.fee_type
                    AND ABS(df.fee_amount - f.fee_amount) < 0.000001
                    AND df.fee_date = f.fee_date) AS duplicate_fee_count
            FROM delivery_order d
            JOIN trade_order o ON o.id = d.order_id
            JOIN fee_detail f ON f.settlement_id = d.id OR f.trade_order_id = o.id OR f.order_id = o.id
            WHERE d.result = 'FAILED'
            ORDER BY d.id, f.id
            """;

    private static final String ERROR_RULE_VIOLATION_SQL = """
            SELECT
                'E01' AS rule_id,
                CONCAT('DELIVERY:', d.id) AS chain_key,
                o.id AS trade_order_id,
                o.order_no,
                d.id AS delivery_order_id,
                d.delivery_no,
                NULL AS retry_order_id,
                o.wealth_account_id,
                d.result AS current_status,
                CASE WHEN d.result = 'PARTIAL_SUCCESS'
                     THEN GREATEST(COALESCE(i.amount,0) - COALESCE(d.confirmed_amount,0), 0)
                     ELSE COALESCE(i.amount,0) END AS difference_amount,
                CASE WHEN d.result = 'PARTIAL_SUCCESS'
                     THEN GREATEST(COALESCE(i.share_amount,0) - COALESCE(d.confirmed_share,0), 0)
                     ELSE COALESCE(i.share_amount,0) END AS difference_share,
                CONCAT('delivery_id=', d.id, ';order_id=', o.id) AS evidence,
                '补充人工差错识别或确认无需处理原因' AS suggested_action
            FROM delivery_order d
            JOIN trade_order o ON o.id = d.order_id
            JOIN trade_order_item i ON i.id = d.order_item_id
            WHERE d.result IN ('FAILED','PARTIAL_SUCCESS')
              AND NOT EXISTS (SELECT 1 FROM error_trade_record e WHERE e.settlement_id = d.id)
            UNION ALL
            SELECT
                'E04' AS rule_id,
                CASE
                    WHEN o.original_order_id IS NULL AND o.original_delivery_id IS NULL AND o.error_record_id IS NULL
                        THEN CONCAT('RETRY:', o.id)
                    WHEN o.error_record_id IS NOT NULL
                        THEN CONCAT('ERROR:', o.error_record_id)
                    ELSE CONCAT('ORIGIN:', COALESCE(o.original_order_id,0), ':DELIVERY:', COALESCE(o.original_delivery_id,0),
                                ':ACCOUNT:', o.wealth_account_id, ':PRODUCT:', o.product_id)
                END AS chain_key,
                NULL AS trade_order_id,
                NULL AS order_no,
                NULL AS delivery_order_id,
                NULL AS delivery_no,
                o.id AS retry_order_id,
                o.wealth_account_id,
                o.status AS current_status,
                NULL AS difference_amount,
                NULL AS difference_share,
                CONCAT('retry_order_id=', o.id, ';original_order_id=', COALESCE(o.original_order_id,0),
                       ';original_delivery_id=', COALESCE(o.original_delivery_id,0),
                       ';error_record_id=', COALESCE(o.error_record_id,0)) AS evidence,
                '不得自动修复，需人工确认来源链路' AS suggested_action
            FROM trade_order o
            WHERE o.order_type = 'ERROR_RETRY'
              AND (o.original_order_id IS NULL OR o.original_delivery_id IS NULL OR o.error_record_id IS NULL)
            ORDER BY rule_id, chain_key, retry_order_id, delivery_order_id
            """;

    private static final String ERROR_MISSING_RECORD_CHAIN_SQL = """
            SELECT
                'E01' AS source_rule_ids,
                CONCAT('DELIVERY:', d.id) AS chain_key,
                (SELECT GROUP_CONCAT(t.id ORDER BY t.id SEPARATOR '|')
                   FROM error_handling_task t
                  WHERE t.delivery_order_id = d.id) AS error_task_id,
                NULL AS error_record_id,
                o.id AS original_trade_order_id,
                o.order_no AS original_trade_order_no,
                d.id AS original_delivery_order_id,
                d.delivery_no AS original_delivery_no,
                d.result AS original_delivery_status,
                o.wealth_account_id,
                i.fund_id AS original_fund_id,
                NULL AS replacement_fund_id,
                COALESCE(d.error_reason, d.error_code, '') AS failed_reason,
                COALESCE(i.amount,0) AS original_amount,
                COALESCE(i.share_amount,0) AS original_quantity,
                COALESCE(d.confirmed_amount,0) AS successful_amount,
                COALESCE(d.confirmed_share,0) AS successful_quantity,
                CASE WHEN d.result = 'PARTIAL_SUCCESS'
                     THEN GREATEST(COALESCE(i.amount,0) - COALESCE(d.confirmed_amount,0), 0)
                     ELSE COALESCE(i.amount,0) END AS failed_amount,
                CASE WHEN d.result = 'PARTIAL_SUCCESS'
                     THEN GREATEST(COALESCE(i.share_amount,0) - COALESCE(d.confirmed_share,0), 0)
                     ELSE COALESCE(i.share_amount,0) END AS failed_quantity,
                (SELECT GROUP_CONCAT(r.id ORDER BY r.id SEPARATOR '|')
                   FROM trade_order r
                  WHERE r.order_type = 'ERROR_RETRY'
                    AND (r.original_delivery_id = d.id OR r.original_order_id = o.id)) AS retry_order_id,
                (SELECT GROUP_CONCAT(r.order_no ORDER BY r.id SEPARATOR '|')
                   FROM trade_order r
                  WHERE r.order_type = 'ERROR_RETRY'
                    AND (r.original_delivery_id = d.id OR r.original_order_id = o.id)) AS retry_order_no,
                (SELECT GROUP_CONCAT(COALESCE(r.business_key,'') ORDER BY r.id SEPARATOR '|')
                   FROM trade_order r
                  WHERE r.order_type = 'ERROR_RETRY'
                    AND (r.original_delivery_id = d.id OR r.original_order_id = o.id)) AS retry_business_key,
                NULL AS retry_amount,
                NULL AS retry_quantity,
                (SELECT GROUP_CONCAT(r.status ORDER BY r.id SEPARATOR '|')
                   FROM trade_order r
                  WHERE r.order_type = 'ERROR_RETRY'
                    AND (r.original_delivery_id = d.id OR r.original_order_id = o.id)) AS retry_status,
                NULL AS retry_delivery_status,
                0 AS retry_success_amount,
                0 AS retry_success_quantity,
                NULL AS error_status,
                'true' AS still_pending_part,
                0 AS duplicate_retry_count,
                'MISSING_ERROR_RECORD' AS state_conflict,
                CONCAT('delivery_id=', d.id, ';result=', d.result, ';order_id=', o.id) AS evidence
            FROM delivery_order d
            JOIN trade_order o ON o.id = d.order_id
            JOIN trade_order_item i ON i.id = d.order_item_id
            WHERE d.result IN ('FAILED','PARTIAL_SUCCESS')
              AND NOT EXISTS (SELECT 1 FROM error_trade_record e WHERE e.settlement_id = d.id)
            ORDER BY d.id
            """;

    private static final String ERROR_RETRY_TRACE_CHAIN_SQL = """
            WITH retry_base AS (
                SELECT
                    CASE
                        WHEN o.original_order_id IS NULL AND o.original_delivery_id IS NULL AND o.error_record_id IS NULL
                            THEN CONCAT('RETRY:', o.id)
                        WHEN o.error_record_id IS NOT NULL
                            THEN CONCAT('ERROR:', o.error_record_id)
                        ELSE CONCAT('ORIGIN:', COALESCE(o.original_order_id,0), ':DELIVERY:', COALESCE(o.original_delivery_id,0),
                                    ':ACCOUNT:', o.wealth_account_id, ':PRODUCT:', o.product_id)
                    END AS chain_key,
                    o.*
                FROM trade_order o
                WHERE o.order_type = 'ERROR_RETRY'
                  AND (o.original_order_id IS NULL OR o.original_delivery_id IS NULL OR o.error_record_id IS NULL)
            ),
            retry_group AS (
                SELECT
                    chain_key,
                    MIN(id) AS min_retry_order_id,
                    COUNT(*) AS retry_order_count,
                    GROUP_CONCAT(id ORDER BY id SEPARATOR '|') AS retry_order_id,
                    GROUP_CONCAT(order_no ORDER BY id SEPARATOR '|') AS retry_order_no,
                    GROUP_CONCAT(status ORDER BY id SEPARATOR '|') AS retry_status,
                    GROUP_CONCAT(COALESCE(business_key,'') ORDER BY id SEPARATOR '|') AS retry_business_key,
                    MIN(wealth_account_id) AS wealth_account_id,
                    MIN(product_id) AS product_id,
                    MIN(original_order_id) AS original_trade_order_id,
                    MIN(original_delivery_id) AS original_delivery_order_id,
                    MIN(error_record_id) AS error_record_id_min,
                    GROUP_CONCAT(DISTINCT original_fund_id ORDER BY original_fund_id SEPARATOR '|') AS original_fund_id,
                    GROUP_CONCAT(DISTINCT replacement_fund_id ORDER BY replacement_fund_id SEPARATOR '|') AS replacement_fund_id,
                    GROUP_CONCAT(DISTINCT error_record_id ORDER BY error_record_id SEPARATOR '|') AS error_record_id,
                    SUM(CASE WHEN original_order_id IS NULL THEN 1 ELSE 0 END) AS missing_original_order_count,
                    SUM(CASE WHEN original_delivery_id IS NULL THEN 1 ELSE 0 END) AS missing_original_delivery_count,
                    SUM(CASE WHEN error_record_id IS NULL THEN 1 ELSE 0 END) AS missing_error_record_count,
                    SUM(CASE WHEN status IN ('CREATED','PENDING_APPROVAL','SUBMITTED','PROCESSING','PARTIAL_CONFIRMED') THEN 1 ELSE 0 END) AS active_retry_count,
                    SUM(CASE WHEN status IN ('CONFIRMED','SUCCESS','PARTIAL_CONFIRMED') THEN 1 ELSE 0 END) AS confirmed_retry_order_count,
                    SUM(CASE WHEN status = 'FAILED' THEN 1 ELSE 0 END) AS failed_retry_order_count
                FROM retry_base
                GROUP BY chain_key
            ),
            item_group AS (
                SELECT
                    rb.chain_key,
                    COUNT(i.id) AS retry_item_count,
                    GROUP_CONCAT(DISTINCT i.fund_id ORDER BY i.fund_id SEPARATOR '|') AS retry_fund_ids,
                    COALESCE(SUM(i.amount),0) AS retry_amount,
                    COALESCE(SUM(i.share_amount),0) AS retry_quantity
                FROM retry_base rb
                LEFT JOIN trade_order_item i ON i.order_id = rb.id
                GROUP BY rb.chain_key
            ),
            delivery_group AS (
                SELECT
                    rb.chain_key,
                    COUNT(d.id) AS retry_delivery_count,
                    GROUP_CONCAT(CONCAT(d.id, ':', d.result) ORDER BY d.id SEPARATOR '|') AS retry_delivery_status,
                    COALESCE(SUM(CASE WHEN d.result IN ('SUCCESS','PARTIAL_SUCCESS') THEN d.confirmed_amount ELSE 0 END),0) AS retry_success_amount,
                    COALESCE(SUM(CASE WHEN d.result IN ('SUCCESS','PARTIAL_SUCCESS') THEN d.confirmed_share ELSE 0 END),0) AS retry_success_quantity
                FROM retry_base rb
                LEFT JOIN delivery_order d ON d.order_id = rb.id
                GROUP BY rb.chain_key
            )
            SELECT
                'E04' AS source_rule_ids,
                rg.chain_key,
                (SELECT GROUP_CONCAT(t.id ORDER BY t.id SEPARATOR '|')
                   FROM error_handling_task t
                  WHERE t.delivery_order_id = rg.original_delivery_order_id) AS error_task_id,
                rg.error_record_id,
                rg.original_trade_order_id,
                oo.order_no AS original_trade_order_no,
                rg.original_delivery_order_id,
                od.delivery_no AS original_delivery_no,
                od.result AS original_delivery_status,
                rg.wealth_account_id,
                COALESCE(NULLIF(rg.original_fund_id,''), CAST(oi.fund_id AS CHAR), ig.retry_fund_ids) AS original_fund_id,
                COALESCE(NULLIF(rg.replacement_fund_id,''), ig.retry_fund_ids) AS replacement_fund_id,
                COALESCE(od.error_reason, od.error_code, '') AS failed_reason,
                CASE WHEN od.id IS NULL THEN NULL ELSE COALESCE(oi.amount,0) END AS original_amount,
                CASE WHEN od.id IS NULL THEN NULL ELSE COALESCE(oi.share_amount,0) END AS original_quantity,
                CASE WHEN od.id IS NULL THEN NULL ELSE COALESCE(od.confirmed_amount,0) END AS successful_amount,
                CASE WHEN od.id IS NULL THEN NULL ELSE COALESCE(od.confirmed_share,0) END AS successful_quantity,
                CASE WHEN od.id IS NULL THEN NULL
                     WHEN od.result = 'PARTIAL_SUCCESS' THEN GREATEST(COALESCE(oi.amount,0) - COALESCE(od.confirmed_amount,0), 0)
                     ELSE COALESCE(oi.amount,0) END AS failed_amount,
                CASE WHEN od.id IS NULL THEN NULL
                     WHEN od.result = 'PARTIAL_SUCCESS' THEN GREATEST(COALESCE(oi.share_amount,0) - COALESCE(od.confirmed_share,0), 0)
                     ELSE COALESCE(oi.share_amount,0) END AS failed_quantity,
                rg.retry_order_id,
                rg.retry_order_no,
                rg.retry_business_key,
                ig.retry_amount,
                ig.retry_quantity,
                rg.retry_status,
                dg.retry_delivery_status,
                dg.retry_success_amount,
                dg.retry_success_quantity,
                e.handle_status AS error_status,
                CASE WHEN rg.error_record_id_min IS NULL OR e.handle_status NOT IN ('RESOLVED','CLOSED','IGNORED')
                     THEN 'true' ELSE 'false' END AS still_pending_part,
                CASE WHEN rg.retry_order_count > 1 THEN rg.retry_order_count ELSE 0 END AS duplicate_retry_count,
                CASE WHEN rg.error_record_id_min IS NULL THEN 'MISSING_ERROR_RECORD' ELSE '' END AS state_conflict,
                rg.missing_original_order_count,
                rg.missing_original_delivery_count,
                rg.missing_error_record_count,
                rg.active_retry_count,
                rg.confirmed_retry_order_count,
                rg.failed_retry_order_count,
                ig.retry_item_count,
                dg.retry_delivery_count,
                CONCAT('retry_order_ids=', rg.retry_order_id, ';original_order_id=', COALESCE(rg.original_trade_order_id,0),
                       ';original_delivery_id=', COALESCE(rg.original_delivery_order_id,0),
                       ';error_record_id=', COALESCE(rg.error_record_id,'')) AS evidence
            FROM retry_group rg
            LEFT JOIN item_group ig ON ig.chain_key = rg.chain_key
            LEFT JOIN delivery_group dg ON dg.chain_key = rg.chain_key
            LEFT JOIN delivery_order od ON od.id = rg.original_delivery_order_id
            LEFT JOIN trade_order oo ON oo.id = rg.original_trade_order_id
            LEFT JOIN trade_order_item oi ON oi.id = od.order_item_id
            LEFT JOIN error_trade_record e ON e.id = rg.error_record_id_min
            ORDER BY
                CASE WHEN rg.original_delivery_order_id IS NULL THEN 1 ELSE 0 END,
                rg.original_trade_order_id,
                rg.original_delivery_order_id,
                rg.wealth_account_id,
                rg.product_id,
                rg.min_retry_order_id
            """;
}
