package com.example.advisor.trade.audit;

import com.example.advisor.trade.audit.P0OverdeliveryAuditRules.OverdeliveryAllocation;
import com.example.advisor.trade.audit.P0OverdeliveryAuditRules.PositionImpact;
import com.example.advisor.trade.audit.P0OverdeliveryAuditRules.PositionImpactFacts;
import com.example.advisor.trade.audit.P0OverdeliveryAuditRules.SettlementSlice;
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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class P0OverdeliveryAuditService {

    private final DataSource dataSource;

    @Transactional(readOnly = true)
    public P0AuditRunResult runAudit(Path outputDir) throws IOException, SQLException {
        Files.createDirectories(outputDir);
        List<Target> targets = targets();
        List<Map<String, String>> timelineRows = new ArrayList<>();
        List<Map<String, String>> positionRows = new ArrayList<>();
        List<Map<String, String>> cashRows = new ArrayList<>();
        List<Map<String, String>> repairRows = new ArrayList<>();
        List<Map<String, String>> dryRunRows = new ArrayList<>();

        for (Target target : targets) {
            AuditFacts facts = loadFacts(target);
            timelineRows.addAll(timelineRows(facts));
            ImpactSummary summary = positionRows(facts, positionRows);
            cashRows.addAll(cashRows(facts));
            repairRows.add(repairRow(facts, summary));
            dryRunRows.add(dryRunRow(facts, summary));
        }

        writeCsv(outputDir.resolve("p0-overdelivery-timeline.csv"), timelineRows);
        writeCsv(outputDir.resolve("p0-overdelivery-position-impact.csv"), positionRows);
        writeCsv(outputDir.resolve("p0-overdelivery-cash-impact.csv"), cashRows);
        writeCsv(outputDir.resolve("p0-overdelivery-repair-plan.csv"), repairRows);
        writeCsv(outputDir.resolve("p0-overdelivery-dry-run.csv"), dryRunRows);

        return new P0AuditRunResult(outputDir, timelineRows.size(), positionRows.size(), cashRows.size(),
                repairRows.size(), dryRunRows.size());
    }

    private AuditFacts loadFacts(Target target) throws SQLException {
        Map<String, String> original = first(query("""
                SELECT d.id AS original_delivery_id, d.delivery_no AS original_delivery_no, d.result AS original_delivery_status,
                       d.confirmed_amount AS original_confirmed_amount, d.confirmed_share AS original_confirmed_share,
                       d.confirmed_at AS original_confirmed_at, o.id AS original_order_id, o.order_no AS original_order_no,
                       o.wealth_account_id AS original_account_id, o.product_id AS original_product_id,
                       i.id AS original_item_id, i.fund_id AS original_fund_id, f.fund_code AS original_fund_code,
                       i.direction AS original_direction, i.amount AS original_amount, i.share_amount AS original_share
                FROM delivery_order d
                JOIN trade_order o ON o.id = d.order_id
                JOIN trade_order_item i ON i.id = d.order_item_id
                LEFT JOIN fund f ON f.id = i.fund_id
                WHERE d.id = %d
                """.formatted(target.originalDeliveryId())));
        List<Map<String, String>> retryRows = query("""
                SELECT o.id AS order_id, o.order_no, o.order_type, o.source_type, o.status AS order_status,
                       o.wealth_account_id, o.product_id, o.original_order_id, o.original_delivery_id, o.error_record_id,
                       o.created_at AS order_created_at, o.submitted_at,
                       i.id AS item_id, i.fund_id, f.fund_code, i.direction, i.amount AS requested_amount,
                       i.share_amount AS requested_share, d.id AS delivery_id, d.delivery_no, d.result AS delivery_result,
                       d.confirmed_amount, d.confirmed_share, d.confirmed_at
                FROM trade_order o
                JOIN trade_order_item i ON i.order_id = o.id
                LEFT JOIN fund f ON f.id = i.fund_id
                LEFT JOIN delivery_order d ON d.order_item_id = i.id
                WHERE o.id IN (%s)
                ORDER BY o.id, i.id, d.id
                """.formatted(idList(target.retryOrderIds())));
        List<Map<String, String>> feeRows = query("""
                SELECT f.id AS fee_id, f.account_id, f.product_id, f.order_id, f.trade_order_id, f.settlement_id,
                       f.fee_type, f.fee_amount, f.fee_rate, f.status, f.fee_date, f.charge_date,
                       f.create_time, f.created_at
                FROM fee_detail f
                WHERE f.account_id = %d
                  AND (f.trade_order_id IN (%s) OR f.order_id IN (%s)
                       OR f.settlement_id IN (SELECT d.id FROM delivery_order d WHERE d.order_id IN (%s)))
                ORDER BY f.created_at, f.id
                """.formatted(target.accountId(), idList(target.retryOrderIds()), idList(target.retryOrderIds()),
                idList(target.retryOrderIds())));
        List<Map<String, String>> flowRows = query("""
                SELECT id AS flow_id, flow_no, account_id, product_id, flow_type, amount, before_amount,
                       after_amount, status, flow_time, remark
                FROM transaction_flow
                WHERE account_id = %d
                  AND product_id = %d
                  AND flow_time >= '%s'
                ORDER BY flow_time, id
                """.formatted(target.accountId(), target.productId(), target.flowStartTime()));
        Set<Long> fundIds = retryRows.stream()
                .map(row -> longValue(row, "fund_id"))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        List<Map<String, String>> positionRows = fundIds.isEmpty() ? List.of() : query("""
                SELECT p.wealth_account_id, p.fund_id, f.fund_code, p.share_amount, p.market_value,
                       p.cost_amount, p.created_at, p.updated_at
                FROM account_position p
                JOIN fund f ON f.id = p.fund_id
                WHERE p.wealth_account_id = %d
                  AND p.fund_id IN (%s)
                ORDER BY p.fund_id
                """.formatted(target.accountId(), idList(fundIds)));
        List<Map<String, String>> subsequentRows = fundIds.isEmpty() ? List.of() : query("""
                SELECT o.id AS order_id, o.order_no, o.order_type, o.status AS order_status,
                       i.fund_id, f.fund_code, i.direction, d.id AS delivery_id, d.delivery_no,
                       d.result, d.confirmed_amount, d.confirmed_share, d.confirmed_at
                FROM delivery_order d
                JOIN trade_order o ON o.id = d.order_id
                JOIN trade_order_item i ON i.id = d.order_item_id
                JOIN fund f ON f.id = i.fund_id
                WHERE o.wealth_account_id = %d
                  AND i.fund_id IN (%s)
                  AND d.result IN ('SUCCESS','PARTIAL_SUCCESS')
                  AND UPPER(i.direction) IN ('SELL','REDEEM')
                  AND d.confirmed_at > '%s'
                ORDER BY d.confirmed_at, d.id
                """.formatted(target.accountId(), idList(fundIds), target.firstSuccessTime()));
        List<Map<String, String>> accountRows = query("""
                SELECT id AS account_id, account_no, product_id, available_cash, frozen_amount, total_asset, updated_at
                FROM wealth_account
                WHERE id = %d
                """.formatted(target.accountId()));
        List<Map<String, String>> assetRows = query("""
                SELECT account_id, asset_date, total_asset, available_amount, frozen_amount, market_value,
                       accumulated_income, daily_income, created_at, updated_at
                FROM wealth_account_asset
                WHERE account_id = %d
                  AND asset_date BETWEEN '2026-06-06' AND '2026-06-15'
                ORDER BY asset_date
                """.formatted(target.accountId()));
        List<Map<String, String>> incomeRows = query("""
                SELECT account_id, product_id, COALESCE(fund_id, 0) AS fund_id, income_date, income_type,
                       COUNT(*) AS row_count, COALESCE(SUM(income_amount),0) AS income_amount,
                       COALESCE(SUM(accumulated_income),0) AS accumulated_income
                FROM income_detail
                WHERE account_id = %d
                  AND income_date BETWEEN '2026-06-06' AND '2026-06-15'
                GROUP BY account_id, product_id, fund_id, income_date, income_type
                ORDER BY income_date, product_id, fund_id, income_type
                """.formatted(target.accountId()));
        return new AuditFacts(target, original, retryRows, feeRows, flowRows, positionRows, subsequentRows,
                accountRows, assetRows, incomeRows);
    }

    private List<Map<String, String>> timelineRows(AuditFacts facts) {
        List<Map<String, String>> rows = new ArrayList<>();
        Target target = facts.target();
        Map<String, String> original = facts.original();
        rows.add(timeline(target.auditNo(), original.get("original_confirmed_at"), "ORIGINAL_DELIVERY",
                original.get("original_delivery_id"), original.get("original_delivery_no"),
                original.get("original_delivery_status"), original.get("original_direction"),
                original.get("original_fund_id"), original.get("original_amount"), original.get("original_share"),
                original.get("original_confirmed_amount"), original.get("original_confirmed_share"),
                "", "", "", "", "delivery_order",
                "original_order_id=" + original.get("original_order_id") + ";original_item_id=" + original.get("original_item_id")));
        for (Map<String, String> row : facts.retryRows()) {
            rows.add(timeline(target.auditNo(), row.get("confirmed_at"), "RETRY_DELIVERY",
                    row.get("delivery_id"), row.get("delivery_no"), row.get("delivery_result"), row.get("direction"),
                    row.get("fund_id"), row.get("requested_amount"), row.get("requested_share"),
                    row.get("confirmed_amount"), row.get("confirmed_share"), "", row.get("confirmed_share"),
                    "", "", "trade_order:" + row.get("order_id"),
                    "order_no=" + row.get("order_no") + ";item_id=" + row.get("item_id")));
        }
        for (Map<String, String> row : facts.feeRows()) {
            rows.add(timeline(target.auditNo(), firstText(row.get("create_time"), row.get("created_at")),
                    "FEE_DETAIL", row.get("fee_id"), row.get("fee_type"), row.get("status"), "",
                    "", "", "", "", "", row.get("fee_amount"), "", "", "",
                    "fee_detail", "trade_order_id=" + row.get("trade_order_id") + ";settlement_id=" + row.get("settlement_id")));
        }
        for (Map<String, String> row : facts.flowRows()) {
            rows.add(timeline(target.auditNo(), row.get("flow_time"), "TRANSACTION_FLOW",
                    row.get("flow_id"), row.get("flow_no"), row.get("status"), "",
                    "", "", "", "", "", "", "", row.get("amount"), row.get("flow_id"),
                    "transaction_flow", "flow_type=" + row.get("flow_type") + ";after_amount=" + row.get("after_amount")));
        }
        for (Map<String, String> row : facts.positionRows()) {
            rows.add(timeline(target.auditNo(), row.get("updated_at"), "CURRENT_POSITION",
                    row.get("fund_id"), row.get("fund_code"), "CURRENT", "",
                    row.get("fund_id"), "", "", "", row.get("share_amount"), "", row.get("share_amount"),
                    "", "", "account_position",
                    "market_value=" + row.get("market_value") + ";cost_amount=" + row.get("cost_amount")));
        }
        for (Map<String, String> row : facts.accountRows()) {
            rows.add(timeline(target.auditNo(), row.get("updated_at"), "CURRENT_ACCOUNT",
                    row.get("account_id"), row.get("account_no"), "CURRENT", "",
                    "", "", "", "", "", "", "", row.get("available_cash"), "",
                    "wealth_account", "frozen_amount=" + row.get("frozen_amount") + ";total_asset=" + row.get("total_asset")));
        }
        for (Map<String, String> row : facts.assetRows()) {
            rows.add(timeline(target.auditNo(), row.get("asset_date"), "ASSET_SNAPSHOT",
                    row.get("account_id"), row.get("asset_date"), "SNAPSHOT", "",
                    "", "", "", "", "", "", "", row.get("available_amount"), "",
                    "wealth_account_asset", "market_value=" + row.get("market_value") + ";daily_income=" + row.get("daily_income")));
        }
        for (Map<String, String> row : facts.incomeRows()) {
            rows.add(timeline(target.auditNo(), row.get("income_date"), "INCOME_SUMMARY",
                    row.get("account_id"), row.get("income_type"), "SUMMARY", "",
                    row.get("fund_id"), "", "", "", "", "", "", "", "",
                    "income_detail", "row_count=" + row.get("row_count") + ";income_amount=" + row.get("income_amount")));
        }
        rows.sort(Comparator.comparing(row -> row.getOrDefault("event_time", "")));
        return rows;
    }

    private ImpactSummary positionRows(AuditFacts facts, List<Map<String, String>> output) {
        Target target = facts.target();
        List<SettlementSlice> slices = facts.retryRows().stream()
                .filter(row -> Set.of("SUCCESS", "PARTIAL_SUCCESS").contains(row.get("delivery_result")))
                .sorted(Comparator.comparing(row -> row.getOrDefault("confirmed_at", "")))
                .map(row -> new SettlementSlice(target.auditNo(), longValue(row, "delivery_id"),
                        longValue(row, "fund_id"), row.get("fund_code"),
                        decimal(row, "confirmed_amount"), decimal(row, "confirmed_share")))
                .toList();
        BigDecimal failedAmount = failedAmount(facts.original());
        BigDecimal failedShare = failedShare(facts.original());
        List<OverdeliveryAllocation> allocations = P0OverdeliveryAuditRules.allocateOverdelivery(
                failedAmount, failedShare, slices);
        Map<Long, BigDecimal> overShareByFund = allocations.stream()
                .collect(Collectors.toMap(OverdeliveryAllocation::fundId, OverdeliveryAllocation::overShare, BigDecimal::add));
        Map<Long, BigDecimal> overAmountByFund = allocations.stream()
                .collect(Collectors.toMap(OverdeliveryAllocation::fundId, OverdeliveryAllocation::overAmount, BigDecimal::add));
        Map<Long, Map<String, String>> currentPositionByFund = facts.positionRows().stream()
                .collect(Collectors.toMap(row -> longValue(row, "fund_id"), Function.identity(), (left, right) -> left));
        Map<Long, BigDecimal> subsequentSellByFund = facts.subsequentSellRows().stream()
                .collect(Collectors.toMap(row -> longValue(row, "fund_id"),
                        row -> decimal(row, "confirmed_share"), BigDecimal::add));

        BigDecimal totalOverAmount = BigDecimal.ZERO;
        BigDecimal totalOverShare = BigDecimal.ZERO;
        BigDecimal totalRemainingShare = BigDecimal.ZERO;
        String positionClass = "POSITION-A";
        List<String> fundNotes = new ArrayList<>();
        for (Long fundId : overShareByFund.keySet().stream().sorted().toList()) {
            BigDecimal overAmount = scale(overAmountByFund.get(fundId));
            BigDecimal overShare = scale(overShareByFund.get(fundId));
            BigDecimal subsequentSellShare = scale(subsequentSellByFund.get(fundId));
            Map<String, String> current = currentPositionByFund.get(fundId);
            PositionImpact impact = P0OverdeliveryAuditRules.classifyPosition(new PositionImpactFacts(
                    overShare, subsequentSellShare, current == null ? null : decimal(current, "share_amount"),
                    true, current != null));
            totalOverAmount = totalOverAmount.add(overAmount);
            totalOverShare = totalOverShare.add(overShare);
            totalRemainingShare = totalRemainingShare.add(impact.remainingShare() == null ? BigDecimal.ZERO : impact.remainingShare());
            positionClass = mergePosition(positionClass, impact.classification());
            String fundCode = allocations.stream()
                    .filter(allocation -> Objects.equals(fundId, allocation.fundId()))
                    .map(OverdeliveryAllocation::fundCode)
                    .findFirst()
                    .orElse("");
            fundNotes.add(fundCode + ":overShare=" + overShare + ",remaining=" + impact.remainingShare());
            Map<String, String> row = new LinkedHashMap<>();
            row.put("audit_no", target.auditNo());
            row.put("account_id", String.valueOf(target.accountId()));
            row.put("fund_id", String.valueOf(fundId));
            row.put("fund_code", fundCode);
            row.put("position_class", impact.classification());
            row.put("original_failed_amount", failedAmount.toPlainString());
            row.put("original_failed_share", failedShare.toPlainString());
            row.put("retry_over_amount", overAmount.toPlainString());
            row.put("retry_over_share", overShare.toPlainString());
            row.put("subsequent_success_sell_share", subsequentSellShare.toPlainString());
            row.put("current_share", current == null ? "" : current.get("share_amount"));
            row.put("current_market_value", current == null ? "" : current.get("market_value"));
            row.put("current_cost_amount", current == null ? "" : current.get("cost_amount"));
            row.put("current_remaining_position_difference", impact.remainingShare() == null ? "" : impact.remainingShare().toPlainString());
            row.put("evidence", "delivery_allocations=" + allocationEvidence(allocations, fundId)
                    + ";subsequent_sell_deliveries=" + deliveryIds(facts.subsequentSellRows(), fundId));
            row.put("risk_notes", impact.reason());
            output.add(row);
        }
        String cashClass = P0OverdeliveryAuditRules.classifyCash(false, hasRefundOrReversal(facts.flowRows()), null);
        String scene = P0OverdeliveryAuditRules.scene(positionClass, cashClass);
        return new ImpactSummary(positionClass, cashClass, scene, scale(totalOverAmount), scale(totalOverShare),
                scale(totalRemainingShare), String.join("|", fundNotes));
    }

    private List<Map<String, String>> cashRows(AuditFacts facts) {
        Target target = facts.target();
        List<Map<String, String>> rows = new ArrayList<>();
        String cashClass = P0OverdeliveryAuditRules.classifyCash(false, hasRefundOrReversal(facts.flowRows()), null);
        BigDecimal candidateFlowAmount = facts.flowRows().stream()
                .filter(row -> "SUCCESS".equals(row.get("status")))
                .filter(row -> row.getOrDefault("flow_type", "").contains("RETRY")
                        || row.getOrDefault("flow_type", "").contains("CONFIRM"))
                .map(row -> decimal(row, "amount"))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal feeAmount = facts.feeRows().stream()
                .map(row -> decimal(row, "fee_amount"))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, String> row = new LinkedHashMap<>();
        row.put("audit_no", target.auditNo());
        row.put("account_id", String.valueOf(target.accountId()));
        row.put("product_id", String.valueOf(target.productId()));
        row.put("cash_class", cashClass);
        row.put("current_cash_difference", "");
        row.put("candidate_flow_ids", facts.flowRows().stream().map(flow -> flow.get("flow_id")).collect(Collectors.joining("|")));
        row.put("candidate_success_flow_amount", candidateFlowAmount.setScale(6, RoundingMode.HALF_UP).toPlainString());
        row.put("fee_detail_ids", facts.feeRows().stream().map(fee -> fee.get("fee_id")).collect(Collectors.joining("|")));
        row.put("fee_detail_amount", feeAmount.setScale(6, RoundingMode.HALF_UP).toPlainString());
        row.put("refund_or_reversal_found", String.valueOf(hasRefundOrReversal(facts.flowRows())));
        row.put("evidence_gap", "transaction_flow 无交易单/交割单外键，候选流水金额与确认金额不一致，不能给出精确现金差异");
        rows.add(row);
        return rows;
    }

    private Map<String, String> repairRow(AuditFacts facts, ImpactSummary summary) {
        Target target = facts.target();
        Map<String, String> row = new LinkedHashMap<>();
        row.put("audit_no", target.auditNo());
        row.put("scene", summary.scene());
        row.put("current_position_difference", summary.remainingShare().toPlainString());
        row.put("current_cash_difference", "UNKNOWN");
        row.put("current_fee_difference", "UNKNOWN");
        row.put("recommended_action", "先补充现金流水和份额批次证据；人工审批后新增账务冲正记录，不直接改历史交易/交割");
        row.put("alternative_action", "若业务确认现金未重复扣减，可仅做持仓冲正和资产/收益重算；若现金重复扣减，采用资金与持仓联合冲正");
        row.put("tables_affected", "account_position|wealth_account|transaction_flow|fee_detail|wealth_account_asset|income_detail|audit_remediation_record(建议新增)");
        row.put("manual_approval_required", "true");
        row.put("rollback_plan", "所有修复均以新增冲正记录实现，回滚时新增反向冲正并保留原审计链路");
        row.put("verification_sql", "SELECT * FROM account_position WHERE wealth_account_id=" + target.accountId()
                + "; SELECT * FROM transaction_flow WHERE account_id=" + target.accountId() + " ORDER BY id DESC LIMIT 20");
        row.put("risk_notes", "position=" + summary.positionClass() + ";cash=" + summary.cashClass()
                + ";fund_notes=" + summary.fundNotes());
        return row;
    }

    private Map<String, String> dryRunRow(AuditFacts facts, ImpactSummary summary) {
        Target target = facts.target();
        P0OverdeliveryAuditRules.DryRunDecision decision =
                P0OverdeliveryAuditRules.dryRunDecision(summary.positionClass(), summary.cashClass());
        Map<String, String> row = new LinkedHashMap<>();
        row.put("audit_no", target.auditNo());
        row.put("proposed_new_records", "账务冲正记录:待人工审批后新增；本次 Dry Run 不写库");
        row.put("proposed_status_changes", "不直接修改补单/交割/差错历史状态");
        row.put("proposed_position_adjustment", summary.remainingShare().toPlainString());
        row.put("proposed_cash_adjustment", "UNKNOWN");
        row.put("proposed_fee_adjustment", "UNKNOWN");
        row.put("recalculation_items", "account_position|wealth_account_asset|income_detail");
        row.put("tables_involved", "account_position|wealth_account|transaction_flow|fee_detail|wealth_account_asset|income_detail");
        row.put("auto_execution_allowed", String.valueOf(decision.autoExecutable()));
        row.put("risk_notes", decision.reason());
        return row;
    }

    private Map<String, String> timeline(String auditNo, String eventTime, String eventType, String entityId,
                                         String businessNo, String status, String direction, String fundId,
                                         String requestedAmount, String requestedQuantity, String confirmedAmount,
                                         String confirmedQuantity, String feeAmount, String positionDelta,
                                         String cashDelta, String flowId, String sourceEntity, String evidence) {
        Map<String, String> row = new LinkedHashMap<>();
        row.put("audit_no", auditNo);
        row.put("event_time", eventTime == null ? "" : eventTime);
        row.put("event_type", eventType);
        row.put("entity_id", entityId == null ? "" : entityId);
        row.put("business_no", businessNo == null ? "" : businessNo);
        row.put("status", status == null ? "" : status);
        row.put("trade_direction", direction == null ? "" : direction);
        row.put("fund_id", fundId == null ? "" : fundId);
        row.put("requested_amount", requestedAmount == null ? "" : requestedAmount);
        row.put("requested_quantity", requestedQuantity == null ? "" : requestedQuantity);
        row.put("confirmed_amount", confirmedAmount == null ? "" : confirmedAmount);
        row.put("confirmed_quantity", confirmedQuantity == null ? "" : confirmedQuantity);
        row.put("fee_amount", feeAmount == null ? "" : feeAmount);
        row.put("position_delta", positionDelta == null ? "" : positionDelta);
        row.put("cash_delta", cashDelta == null ? "" : cashDelta);
        row.put("flow_id", flowId == null ? "" : flowId);
        row.put("source_entity", sourceEntity);
        row.put("evidence", evidence == null ? "" : evidence);
        return row;
    }

    private List<Map<String, String>> query(String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            connection.setReadOnly(true);
            statement.setFetchSize(500);
            try (ResultSet rs = statement.executeQuery(sql)) {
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

    private BigDecimal failedAmount(Map<String, String> original) {
        return scale(decimal(original, "original_amount").subtract(decimal(original, "original_confirmed_amount"))
                .max(BigDecimal.ZERO));
    }

    private BigDecimal failedShare(Map<String, String> original) {
        return scale(decimal(original, "original_share").subtract(decimal(original, "original_confirmed_share"))
                .max(BigDecimal.ZERO));
    }

    private String mergePosition(String current, String next) {
        List<String> priority = List.of("POSITION-E", "POSITION-D", "POSITION-B", "POSITION-C", "POSITION-A");
        return priority.indexOf(next) < priority.indexOf(current) ? next : current;
    }

    private boolean hasRefundOrReversal(List<Map<String, String>> rows) {
        return rows.stream().anyMatch(row -> {
            String type = row.getOrDefault("flow_type", "").toUpperCase();
            String remark = row.getOrDefault("remark", "");
            return type.contains("REFUND") || type.contains("REVERSAL")
                    || remark.contains("退款") || remark.contains("冲正");
        });
    }

    private String allocationEvidence(List<OverdeliveryAllocation> allocations, Long fundId) {
        return allocations.stream()
                .filter(allocation -> Objects.equals(fundId, allocation.fundId()))
                .map(allocation -> allocation.deliveryId() + ":overAmount=" + allocation.overAmount()
                        + ":overShare=" + allocation.overShare())
                .collect(Collectors.joining("|"));
    }

    private String deliveryIds(List<Map<String, String>> rows, Long fundId) {
        return rows.stream()
                .filter(row -> Objects.equals(fundId, longValue(row, "fund_id")))
                .map(row -> row.get("delivery_id"))
                .collect(Collectors.joining("|"));
    }

    private String idList(Iterable<Long> ids) {
        List<String> values = new ArrayList<>();
        for (Long id : ids) {
            values.add(String.valueOf(id));
        }
        return values.isEmpty() ? "0" : String.join(",", values);
    }

    private Map<String, String> first(List<Map<String, String>> rows) {
        if (rows.isEmpty()) {
            return Map.of();
        }
        return rows.get(0);
    }

    private BigDecimal decimal(Map<String, String> row, String key) {
        String value = row.get(key);
        if (value == null || value.isBlank()) {
            return BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        }
        return new BigDecimal(value).setScale(6, RoundingMode.HALF_UP);
    }

    private Long longValue(Map<String, String> row, String key) {
        String value = row.get(key);
        if (value == null || value.isBlank()) {
            return null;
        }
        return Long.valueOf(value);
    }

    private BigDecimal scale(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(6, RoundingMode.HALF_UP);
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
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

    private List<Target> targets() {
        return List.of(
                new Target("ERR-062", 78L, 39L, 674L, List.of(365L, 369L),
                        "2026-06-13 21:20:00", "2026-06-09 00:00:00"),
                new Target("ERR-063", 80L, 41L, 674L, List.of(363L),
                        "2026-06-07 15:20:00", "2026-06-07 00:00:00"));
    }

    public record P0AuditRunResult(Path outputDir, int timelineCount, int positionCount, int cashCount,
                                   int repairPlanCount, int dryRunCount) {
    }

    private record Target(String auditNo, Long accountId, Long productId, Long originalDeliveryId,
                          List<Long> retryOrderIds, String firstSuccessTime, String flowStartTime) {
    }

    private record AuditFacts(Target target, Map<String, String> original, List<Map<String, String>> retryRows,
                              List<Map<String, String>> feeRows, List<Map<String, String>> flowRows,
                              List<Map<String, String>> positionRows, List<Map<String, String>> subsequentSellRows,
                              List<Map<String, String>> accountRows, List<Map<String, String>> assetRows,
                              List<Map<String, String>> incomeRows) {
    }

    private record ImpactSummary(String positionClass, String cashClass, String scene,
                                 BigDecimal overAmount, BigDecimal overShare, BigDecimal remainingShare,
                                 String fundNotes) {
    }
}
