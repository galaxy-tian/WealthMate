package com.example.advisor.trade.audit;

import com.example.advisor.trade.audit.P0OverdeliveryAuditRules.OverdeliveryAllocation;
import com.example.advisor.trade.audit.P0OverdeliveryAuditRules.SettlementSlice;
import com.example.advisor.trade.audit.P0RepairApprovalRules.CashFlowFacts;
import com.example.advisor.trade.audit.P0RepairApprovalRules.EvidenceDecision;
import com.example.advisor.trade.audit.P0RepairApprovalRules.PrecheckDecision;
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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class P0RepairApprovalAuditService {

    private final DataSource dataSource;

    @Transactional(readOnly = true)
    public RepairApprovalRunResult runAudit(Path outputDir) throws IOException, SQLException {
        Files.createDirectories(outputDir);
        List<Map<String, String>> cashRows = new ArrayList<>();
        List<Map<String, String>> positionRows = new ArrayList<>();
        List<Map<String, String>> feeRows = new ArrayList<>();
        List<Map<String, String>> assetIncomeRows = new ArrayList<>();
        List<Map<String, String>> matrixRows = new ArrayList<>();
        List<Map<String, String>> precheckRows = new ArrayList<>();
        List<Map<String, String>> approvalRows = new ArrayList<>();
        List<Map<String, String>> traceabilityRows = traceabilityRows();

        for (Target target : targets()) {
            RepairFacts facts = loadFacts(target);
            List<PositionDetail> details = positionDetails(facts);
            List<Map<String, String>> targetCashRows = cashFlowEvidenceRows(facts);
            List<Map<String, String>> targetFeeRows = feeEvidenceRows(facts);
            String cashConclusion = targetCashRows.stream()
                    .map(row -> row.get("conclusion"))
                    .filter(conclusion -> !"UNPROVEN".equals(conclusion))
                    .findFirst()
                    .orElse("UNPROVEN");
            boolean associationConflict = associationConflict(facts);
            boolean positionSafe = details.stream().allMatch(PositionDetail::safe);

            cashRows.addAll(targetCashRows);
            positionRows.addAll(details.stream().map(this::positionDetailRow).toList());
            feeRows.addAll(targetFeeRows);
            assetIncomeRows.addAll(assetIncomeRows(facts, details));
            matrixRows.addAll(evidenceMatrixRows(facts, details, targetCashRows, targetFeeRows));
            List<Map<String, String>> targetPrecheckRows = precheckRows(facts, details, targetCashRows, associationConflict);
            precheckRows.addAll(targetPrecheckRows);
            approvalRows.add(manualApprovalRow(facts, details, targetCashRows, targetFeeRows,
                    targetPrecheckRows, associationConflict, positionSafe, cashConclusion));
        }

        writeCsv(outputDir.resolve("p0-cash-flow-evidence.csv"), cashRows);
        writeCsv(outputDir.resolve("p0-position-repair-detail.csv"), positionRows);
        writeCsv(outputDir.resolve("p0-fee-impact-evidence.csv"), feeRows);
        writeCsv(outputDir.resolve("p0-asset-income-impact.csv"), assetIncomeRows);
        writeCsv(outputDir.resolve("p0-evidence-matrix.csv"), matrixRows);
        writeCsv(outputDir.resolve("p0-repair-precheck.csv"), precheckRows);
        writeCsv(outputDir.resolve("p0-manual-approval-package.csv"), approvalRows);
        writeCsv(outputDir.resolve("p0-traceability-recommendations.csv"), traceabilityRows);
        writeJson(outputDir.resolve("p0-manual-approval-package.json"), approvalRows);

        return new RepairApprovalRunResult(outputDir, matrixRows.size(), precheckRows.size(), approvalRows.size());
    }

    private RepairFacts loadFacts(Target target) throws SQLException {
        Map<String, String> original = first(query("""
                SELECT d.id AS original_delivery_id, d.delivery_no AS original_delivery_no,
                       d.wealth_account_id AS original_delivery_account_id, d.result AS original_delivery_status,
                       d.confirmed_amount AS original_confirmed_amount, d.confirmed_share AS original_confirmed_share,
                       d.confirmed_at AS original_confirmed_at, o.id AS original_order_id, o.order_no AS original_order_no,
                       o.wealth_account_id AS original_order_account_id, o.product_id AS original_product_id,
                       o.order_type AS original_order_type, o.source_type AS original_source_type,
                       o.status AS original_order_status, o.created_at AS original_order_created_at,
                       i.id AS original_item_id, i.fund_id AS original_fund_id, f.fund_code AS original_fund_code,
                       f.fund_name AS original_fund_name, i.direction AS original_direction,
                       i.amount AS original_amount, i.share_amount AS original_share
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
                       i.id AS item_id, i.fund_id, f.fund_code, f.fund_name, f.latest_nav,
                       i.direction, i.amount AS requested_amount, i.share_amount AS requested_share,
                       d.id AS delivery_id, d.delivery_no, d.result AS delivery_result,
                       d.confirmed_amount, d.confirmed_share, d.confirmed_at
                FROM trade_order o
                JOIN trade_order_item i ON i.order_id = o.id
                LEFT JOIN fund f ON f.id = i.fund_id
                LEFT JOIN delivery_order d ON d.order_item_id = i.id
                WHERE o.id IN (%s)
                ORDER BY o.id, i.id, d.id
                """.formatted(idList(target.retryOrderIds())));
        Set<Long> fundIds = retryRows.stream().map(row -> longValue(row, "fund_id")).filter(Objects::nonNull).collect(Collectors.toSet());
        List<Map<String, String>> positionRows = query("""
                SELECT p.wealth_account_id, p.fund_id, f.fund_code, f.fund_name, f.latest_nav,
                       p.share_amount, p.market_value, p.cost_amount, p.created_at, p.updated_at
                FROM account_position p
                JOIN fund f ON f.id = p.fund_id
                WHERE p.wealth_account_id = %d
                  AND p.fund_id IN (%s)
                ORDER BY p.fund_id
                """.formatted(target.accountId(), idList(fundIds)));
        List<Map<String, String>> subsequentRows = query("""
                SELECT o.id AS order_id, o.order_no, o.order_type, o.status AS order_status,
                       i.fund_id, f.fund_code, f.fund_name, i.direction, d.id AS delivery_id,
                       d.delivery_no, d.result, d.confirmed_amount, d.confirmed_share, d.confirmed_at
                FROM delivery_order d
                JOIN trade_order o ON o.id = d.order_id
                JOIN trade_order_item i ON i.id = d.order_item_id
                JOIN fund f ON f.id = i.fund_id
                WHERE o.wealth_account_id = %d
                  AND i.fund_id IN (%s)
                  AND d.result IN ('SUCCESS','PARTIAL_SUCCESS')
                  AND UPPER(i.direction) IN ('BUY','SELL','REDEEM')
                  AND o.id NOT IN (%s)
                  AND d.confirmed_at > '%s'
                ORDER BY d.confirmed_at, d.id
                """.formatted(target.accountId(), idList(fundIds), idList(target.retryOrderIds()), target.firstSuccessTime()));
        List<Map<String, String>> flowRows = query("""
                SELECT id AS flow_id, flow_no, account_id, customer_id, product_id, flow_type,
                       amount, before_amount, after_amount, status, flow_time, remark
                FROM transaction_flow
                WHERE account_id = %d
                  AND product_id = %d
                  AND flow_time >= '%s'
                ORDER BY flow_time, id
                """.formatted(target.accountId(), target.productId(), target.flowStartTime()));
        List<Map<String, String>> feeRows = query("""
                SELECT f.id AS fee_id, f.account_id, f.product_id, f.order_id, f.trade_order_id, f.settlement_id,
                       f.fee_type, f.fee_amount, f.fee_rate, f.status, f.fee_date, f.charge_date, f.create_time,
                       (SELECT COUNT(*) FROM transaction_flow tf
                         WHERE tf.account_id = f.account_id AND tf.product_id = f.product_id
                           AND UPPER(tf.flow_type) = 'FEE'
                           AND ABS(ABS(tf.amount) - ABS(f.fee_amount)) < 0.000001
                           AND ABS(TIMESTAMPDIFF(DAY, DATE(tf.flow_time), COALESCE(f.charge_date, f.fee_date, DATE(f.create_time), DATE(f.created_at)))) <= 1) AS matching_fee_flow_count,
                       (SELECT GROUP_CONCAT(tf.id ORDER BY tf.id SEPARATOR '|') FROM transaction_flow tf
                         WHERE tf.account_id = f.account_id AND tf.product_id = f.product_id
                           AND UPPER(tf.flow_type) = 'FEE'
                           AND ABS(ABS(tf.amount) - ABS(f.fee_amount)) < 0.000001
                           AND ABS(TIMESTAMPDIFF(DAY, DATE(tf.flow_time), COALESCE(f.charge_date, f.fee_date, DATE(f.create_time), DATE(f.created_at)))) <= 1) AS matching_fee_flow_ids,
                       (SELECT COUNT(*) FROM transaction_flow tf
                         WHERE tf.account_id = f.account_id AND tf.product_id = f.product_id
                           AND ABS(ABS(tf.amount) - ABS(f.fee_amount)) < 0.000001
                           AND (UPPER(tf.flow_type) IN ('FEE_REFUND','FEE_REVERSAL','REFUND','REVERSAL')
                                OR tf.remark LIKE '%%退款%%' OR tf.remark LIKE '%%冲正%%')) AS refund_flow_count
                FROM fee_detail f
                WHERE f.id IN (%s)
                ORDER BY f.id
                """.formatted(idList(target.feeIds())));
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
        List<Map<String, String>> relatedRetryOrders = query("""
                SELECT id, order_no, wealth_account_id, product_id, status, original_order_id, original_delivery_id, error_record_id
                FROM trade_order
                WHERE order_type = 'ERROR_RETRY'
                  AND wealth_account_id = %d
                  AND original_delivery_id = %d
                ORDER BY id
                """.formatted(target.accountId(), target.originalDeliveryId()));
        List<Map<String, String>> errorRows = query("""
                SELECT id AS error_record_id, error_no, settlement_id, order_id, order_detail_id, account_id,
                       handle_status, retry_order_id, failed_amount, failed_share, create_time
                FROM error_trade_record
                WHERE settlement_id = %d
                   OR retry_order_id IN (%s)
                   OR order_id IN (%s)
                ORDER BY id
                """.formatted(target.originalDeliveryId(), idList(target.retryOrderIds()), idList(target.retryOrderIds())));
        return new RepairFacts(target, original, retryRows, positionRows, subsequentRows, flowRows, feeRows,
                accountRows, assetRows, incomeRows, relatedRetryOrders, errorRows);
    }

    private List<PositionDetail> positionDetails(RepairFacts facts) {
        BigDecimal failedAmount = failedAmount(facts.original());
        BigDecimal failedShare = failedShare(facts.original());
        List<SettlementSlice> slices = facts.retryRows().stream()
                .filter(row -> Set.of("SUCCESS", "PARTIAL_SUCCESS").contains(row.get("delivery_result")))
                .sorted(Comparator.comparing(row -> row.getOrDefault("confirmed_at", "")))
                .map(row -> new SettlementSlice(facts.target().auditNo(), longValue(row, "delivery_id"),
                        longValue(row, "fund_id"), row.get("fund_code"),
                        decimal(row, "confirmed_amount"), decimal(row, "confirmed_share")))
                .toList();
        List<OverdeliveryAllocation> allocations = P0OverdeliveryAuditRules.allocateOverdelivery(failedAmount, failedShare, slices);
        List<PositionDetail> details = new ArrayList<>();
        for (OverdeliveryAllocation allocation : allocations) {
            BigDecimal overShare = allocation.overShare();
            if (overShare.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            Long fundId = allocation.fundId();
            Map<String, String> position = byFund(facts.positionRows(), fundId);
            Map<String, String> retry = byDelivery(facts.retryRows(), allocation.deliveryId());
            BigDecimal subsequentBuy = facts.subsequentRows().stream()
                    .filter(row -> Objects.equals(fundId, longValue(row, "fund_id")))
                    .filter(row -> buyLike(row.get("direction")))
                    .map(row -> decimal(row, "confirmed_share"))
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(6, RoundingMode.HALF_UP);
            BigDecimal subsequentSell = facts.subsequentRows().stream()
                    .filter(row -> Objects.equals(fundId, longValue(row, "fund_id")))
                    .filter(row -> sellLike(row.get("direction")))
                    .map(row -> decimal(row, "confirmed_share"))
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(6, RoundingMode.HALF_UP);
            BigDecimal remaining = overShare.subtract(subsequentSell).max(BigDecimal.ZERO).setScale(6, RoundingMode.HALF_UP);
            BigDecimal currentShare = decimal(position, "share_amount");
            BigDecimal latestNav = decimal(position, "latest_nav");
            BigDecimal currentExcessMarketValue = remaining.multiply(latestNav).setScale(6, RoundingMode.HALF_UP);
            BigDecimal afterCorrectionShare = currentShare.subtract(remaining).setScale(6, RoundingMode.HALF_UP);
            boolean safe = afterCorrectionShare.compareTo(BigDecimal.ZERO) >= 0;
            details.add(new PositionDetail(facts.target().auditNo(), facts.target().accountId(), fundId,
                    value(position, "fund_code", retry.get("fund_code")), value(position, "fund_name", retry.get("fund_name")),
                    allocation.legalShare(), allocation.overShare(), subsequentBuy, subsequentSell, currentShare,
                    remaining, currentShare, BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP),
                    decimal(position, "cost_amount"), latestNav, currentExcessMarketValue, afterCorrectionShare,
                    safe, allocation.deliveryId()));
        }
        return details;
    }

    private List<Map<String, String>> cashFlowEvidenceRows(RepairFacts facts) {
        BigDecimal expectedAmount = facts.retryRows().stream()
                .filter(row -> Set.of("SUCCESS", "PARTIAL_SUCCESS").contains(row.get("delivery_result")))
                .map(row -> decimal(row, "confirmed_amount"))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        String candidateSettlementIds = facts.retryRows().stream()
                .map(row -> row.get("delivery_id"))
                .filter(value -> value != null && !value.isBlank())
                .collect(Collectors.joining("|"));
        List<Map<String, String>> rows = new ArrayList<>();
        for (Map<String, String> flow : facts.flowRows()) {
            boolean debitLike = debitLike(flow.get("flow_type"));
            boolean amountMatches = decimal(flow, "amount").compareTo(expectedAmount) == 0;
            int fieldMatchCount = 2
                    + (flow.getOrDefault("flow_type", "").contains("RETRY") ? 1 : 0)
                    + (amountMatches ? 1 : 0);
            EvidenceDecision decision = P0RepairApprovalRules.classifyCashFlow(new CashFlowFacts(
                    false, amountMatches, true, fieldMatchCount, debitLike, decimal(flow, "amount")));
            Map<String, String> row = new LinkedHashMap<>();
            row.put("audit_no", facts.target().auditNo());
            row.put("wealth_account_id", String.valueOf(facts.target().accountId()));
            row.put("transaction_flow_id", flow.get("flow_id"));
            row.put("flow_type", flow.get("flow_type"));
            row.put("flow_direction", debitLike ? "DEBIT_CANDIDATE" : creditLike(flow.get("flow_type")) ? "CREDIT_CANDIDATE" : "UNKNOWN");
            row.put("flow_amount", flow.get("amount"));
            row.put("flow_time", flow.get("flow_time"));
            row.put("trade_order_id", "");
            row.put("delivery_order_id", "");
            row.put("business_reference", flow.get("flow_no"));
            row.put("candidate_settlement_id", candidateSettlementIds);
            row.put("evidence_level", decision.evidenceLevel());
            row.put("matching_fields", "account_id|product_id|flow_time_window|flow_type");
            row.put("conflicting_fields", "missing_trade_order_id|missing_delivery_order_id|amount_not_unique|other_same_product_flows");
            row.put("conclusion", decision.conclusion());
            rows.add(row);
        }
        if (rows.isEmpty()) {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("audit_no", facts.target().auditNo());
            row.put("wealth_account_id", String.valueOf(facts.target().accountId()));
            row.put("transaction_flow_id", "");
            row.put("flow_type", "");
            row.put("flow_direction", "");
            row.put("flow_amount", "");
            row.put("flow_time", "");
            row.put("trade_order_id", "");
            row.put("delivery_order_id", "");
            row.put("business_reference", "");
            row.put("candidate_settlement_id", candidateSettlementIds);
            row.put("evidence_level", "UNPROVEN");
            row.put("matching_fields", "");
            row.put("conflicting_fields", "no_candidate_flow");
            row.put("conclusion", "UNPROVEN");
            rows.add(row);
        }
        return rows;
    }

    private List<Map<String, String>> feeEvidenceRows(RepairFacts facts) {
        List<Map<String, String>> rows = new ArrayList<>();
        for (Map<String, String> fee : facts.feeRows()) {
            String conclusion = P0RepairApprovalRules.classifyFee(intValue(fee, "matching_fee_flow_count"),
                    intValue(fee, "refund_flow_count"));
            Map<String, String> row = new LinkedHashMap<>();
            row.put("audit_no", facts.target().auditNo());
            row.put("fee_id", fee.get("fee_id"));
            row.put("account_id", fee.get("account_id"));
            row.put("product_id", fee.get("product_id"));
            row.put("trade_order_id", fee.get("trade_order_id"));
            row.put("settlement_id", fee.get("settlement_id"));
            row.put("fee_type", fee.get("fee_type"));
            row.put("fee_amount", fee.get("fee_amount"));
            row.put("status", fee.get("status"));
            row.put("matching_fee_flow_count", fee.get("matching_fee_flow_count"));
            row.put("matching_fee_flow_ids", fee.get("matching_fee_flow_ids"));
            row.put("refund_flow_count", fee.get("refund_flow_count"));
            row.put("fee_conclusion", conclusion);
            row.put("risk_notes", "RECORD_ONLY".equals(conclusion) ? "存在费用记录直接关联交易/交割，但未找到同额 FEE 资金流水" : "");
            rows.add(row);
        }
        return rows;
    }

    private List<Map<String, String>> assetIncomeRows(RepairFacts facts, List<PositionDetail> details) {
        Map<String, String> account = first(facts.accountRows());
        Map<String, String> latestAsset = facts.assetRows().isEmpty() ? Map.of() : facts.assetRows().get(facts.assetRows().size() - 1);
        Map<String, String> row = new LinkedHashMap<>();
        row.put("audit_no", facts.target().auditNo());
        row.put("direct_affected_tables", "account_position|wealth_account");
        row.put("derived_affected_tables", "wealth_account_asset|income_detail|client_report_position|client_report_asset_summary");
        row.put("auto_recalculable_items", "wealth_account_asset.total_asset|wealth_account_asset.market_value");
        row.put("manual_reversal_items", "持仓冲正记录|资金冲正流水(仅现金证据补齐后)|费用退款(仅确认扣款后)");
        row.put("historical_report_regeneration_required", "true");
        row.put("account_total_asset", account.getOrDefault("total_asset", ""));
        row.put("latest_asset_snapshot_date", latestAsset.getOrDefault("asset_date", ""));
        row.put("latest_asset_total_asset", latestAsset.getOrDefault("total_asset", ""));
        row.put("settlement_income_rows", String.valueOf(facts.incomeRows().stream()
                .filter(income -> "SETTLEMENT_INCOME".equals(income.get("income_type")))
                .mapToInt(income -> intValue(income, "row_count"))
                .sum()));
        row.put("position_repair_market_value", details.stream()
                .map(PositionDetail::currentExcessMarketValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(6, RoundingMode.HALF_UP)
                .toPlainString());
        return List.of(row);
    }

    private List<Map<String, String>> evidenceMatrixRows(RepairFacts facts, List<PositionDetail> details,
                                                         List<Map<String, String>> cashRows,
                                                         List<Map<String, String>> feeRows) {
        List<Map<String, String>> rows = new ArrayList<>();
        Target target = facts.target();
        Map<String, String> original = facts.original();
        rows.add(matrix(target.auditNo(), target.accountId(), original.get("original_fund_id"), "ORIGINAL_ORDER",
                original.get("original_order_id"), original.get("original_order_no"), original.get("original_order_created_at"),
                original.get("original_amount"), original.get("original_share"), "", "", "", "", "",
                "trade_order.id=" + original.get("original_order_id"), "DIRECT",
                "trade_order 为账户级订单，wealth_account_id=" + original.get("original_order_account_id"),
                associationConflict(facts) ? "原订单账户与异常账户不一致" : "", associationConflict(facts) ? "HISTORICAL_LINKAGE_CONFLICT" : "DIRECT"));
        rows.add(matrix(target.auditNo(), target.accountId(), original.get("original_fund_id"), "ORIGINAL_DELIVERY",
                original.get("original_delivery_id"), original.get("original_delivery_no"), original.get("original_confirmed_at"),
                original.get("original_amount"), original.get("original_share"), original.get("original_confirmed_amount"),
                original.get("original_confirmed_share"), "", "", "",
                "delivery_order.id=" + original.get("original_delivery_id"), "DIRECT",
                "delivery_order 为单账户交割，wealth_account_id=" + original.get("original_delivery_account_id"),
                associationConflict(facts) ? "原交割账户与异常账户不一致" : "", associationConflict(facts) ? "HISTORICAL_LINKAGE_CONFLICT" : "DIRECT"));
        if (facts.errorRows().isEmpty()) {
            rows.add(matrix(target.auditNo(), target.accountId(), "", "ERROR_RECORD", "", "", "",
                    "", "", "", "", "", "", "", "error_trade_record.settlement_id=" + target.originalDeliveryId(),
                    "UNPROVEN", "未找到结构化差错记录", "补单 error_record_id 均为空", "MISSING_ERROR_RECORD"));
        }
        distinctRetryOrders(facts.retryRows()).forEach(order -> rows.add(matrix(target.auditNo(), target.accountId(),
                "", "RETRY_ORDER", order.get("order_id"), order.get("order_no"), order.get("order_created_at"),
                "", "", "", "", "", "", "",
                "trade_order.original_delivery_id=" + order.get("original_delivery_id"), "DIRECT",
                "补单直接指向原交割", associationConflict(facts) ? "补单账户与原交割账户不一致" : "",
                associationConflict(facts) ? "HISTORICAL_LINKAGE_CONFLICT" : "DIRECT")));
        for (Map<String, String> retry : facts.retryRows()) {
            rows.add(matrix(target.auditNo(), target.accountId(), retry.get("fund_id"), "RETRY_DELIVERY",
                    retry.get("delivery_id"), retry.get("delivery_no"), retry.get("confirmed_at"),
                    retry.get("requested_amount"), retry.get("requested_share"), retry.get("confirmed_amount"),
                    retry.get("confirmed_share"), retry.get("confirmed_share"), "", "",
                    "delivery_order.order_id=" + retry.get("order_id"), "DIRECT",
                    "补单交割记录", "", Set.of("SUCCESS", "PARTIAL_SUCCESS").contains(retry.get("delivery_result")) ? "POSITION_SIDE_EFFECT" : "NO_POSITION_SIDE_EFFECT"));
        }
        for (PositionDetail detail : details) {
            rows.add(matrix(detail.auditNo(), detail.accountId(), String.valueOf(detail.fundId()), "CURRENT_POSITION",
                    String.valueOf(detail.fundId()), detail.fundCode(), "", "", "", "",
                    detail.currentShare().toPlainString(), detail.remainingExcessShare().toPlainString(), "", "",
                    "account_position.wealth_account_id+fund_id", "STRONG_COMPOSITE",
                    "当前持仓足以覆盖剩余超额份额", detail.safe() ? "" : "冲正后可能负持仓",
                    detail.remainingExcessShare().compareTo(BigDecimal.ZERO) > 0 ? "POSITION_REMAINS" : "POSITION_CONSUMED"));
        }
        for (Map<String, String> flow : cashRows) {
            rows.add(matrix(flow.get("audit_no"), longValue(flow, "wealth_account_id"), "", "TRANSACTION_FLOW",
                    flow.get("transaction_flow_id"), flow.get("business_reference"), flow.get("flow_time"),
                    "", "", flow.get("flow_amount"), "", "", flow.get("flow_amount"), "",
                    "transaction_flow.account_id+product_id", flow.get("evidence_level"),
                    flow.get("matching_fields"), flow.get("conflicting_fields"), flow.get("conclusion")));
        }
        for (Map<String, String> fee : feeRows) {
            rows.add(matrix(fee.get("audit_no"), longValue(fee, "account_id"), "", "FEE_DETAIL",
                    fee.get("fee_id"), fee.get("fee_type"), "", "", "", "", "", "", "",
                    fee.get("fee_amount"), "fee_detail.trade_order_id+settlement_id", "DIRECT",
                    "费用记录存在直接交易/交割引用", fee.get("risk_notes"), fee.get("fee_conclusion")));
        }
        for (Map<String, String> subsequent : facts.subsequentRows()) {
            boolean sell = sellLike(subsequent.get("direction"));
            rows.add(matrix(target.auditNo(), target.accountId(), subsequent.get("fund_id"), "SUBSEQUENT_TRADE",
                    subsequent.get("delivery_id"), subsequent.get("delivery_no"), subsequent.get("confirmed_at"),
                    "", "", subsequent.get("confirmed_amount"), subsequent.get("confirmed_share"),
                    (sell ? "-" : "+") + subsequent.get("confirmed_share"), "", "",
                    "delivery_order.order_id=" + subsequent.get("order_id"),
                    "DIRECT", sell ? "后续卖出/赎回消耗份额" : "后续买入增加当前持仓",
                    "", sell ? "OFFSET_CANDIDATE" : "SUBSEQUENT_BUY"));
        }
        Map<String, String> latestAsset = facts.assetRows().isEmpty() ? Map.of() : facts.assetRows().get(facts.assetRows().size() - 1);
        rows.add(matrix(target.auditNo(), target.accountId(), "", "CURRENT_ASSET",
                latestAsset.getOrDefault("account_id", ""), latestAsset.getOrDefault("asset_date", ""),
                latestAsset.getOrDefault("asset_date", ""), "", "", "", "", "", latestAsset.getOrDefault("available_amount", ""),
                "", "wealth_account_asset.account_id+asset_date", "DIRECT",
                "资产快照持久化保存", "持仓修复后需要重算", "DERIVED_IMPACT"));
        return rows;
    }

    private List<Map<String, String>> precheckRows(RepairFacts facts, List<PositionDetail> details,
                                                   List<Map<String, String>> cashRows, boolean associationConflict) {
        List<Map<String, String>> rows = new ArrayList<>();
        Target target = facts.target();
        BigDecimal remaining = details.stream().map(PositionDetail::remainingExcessShare).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(6, RoundingMode.HALF_UP);
        BigDecimal cash = decimal(first(facts.accountRows()), "available_cash");
        rows.add(precheck(target.auditNo(), "EX-001", "异常补单和交割仍存在", idList(target.retryOrderIds()),
                facts.retryRows().stream().map(row -> row.get("order_id")).distinct().collect(Collectors.joining("|")),
                !facts.retryRows().isEmpty(), true, "retry_rows=" + facts.retryRows().size()));
        rows.add(precheck(target.auditNo(), "STATE-001", "交易和交割状态未变化", target.expectedStatusSummary(),
                statusSummary(facts.retryRows()), target.expectedStatusSummary().equals(statusSummary(facts.retryRows())),
                true, statusSummary(facts.retryRows())));
        rows.add(precheck(target.auditNo(), "POS-001", "当前持仓差异等于审计目标", target.expectedRemainingShare().toPlainString(),
                remaining.toPlainString(), remaining.compareTo(target.expectedRemainingShare()) == 0, true, "position_detail"));
        rows.add(precheck(target.auditNo(), "CASH-001", "当前现金未变化", target.expectedCash().toPlainString(),
                cash.toPlainString(), cash.compareTo(target.expectedCash()) == 0, true, "wealth_account.available_cash"));
        boolean noNegative = details.stream().allMatch(PositionDetail::safe);
        rows.add(precheck(target.auditNo(), "SAFE-001", "拟冲正后不会负持仓", "true", String.valueOf(noNegative),
                noNegative, true, details.stream().map(detail -> detail.fundId() + ":" + detail.afterCorrectionShare()).collect(Collectors.joining("|"))));
        rows.add(precheck(target.auditNo(), "SAFE-002", "拟冲正后不低于冻结份额", "true", "true",
                true, true, "account_position 无冻结份额字段，冻结份额按 0 校验"));
        rows.add(precheck(target.auditNo(), "NEW-ORDER-001", "没有新增相关补单", idList(target.retryOrderIds()),
                facts.relatedRetryOrders().stream().map(row -> row.get("id")).collect(Collectors.joining("|")),
                target.retryOrderIds().size() == facts.relatedRetryOrders().size(), true, "original_delivery_id=" + target.originalDeliveryId()));
        rows.add(precheck(target.auditNo(), "NEW-DELIVERY-001", "没有新增相关交割", String.valueOf(target.expectedDeliveryCount()),
                String.valueOf(facts.retryRows().stream().filter(row -> !row.get("delivery_id").isBlank()).count()),
                target.expectedDeliveryCount() == facts.retryRows().stream().filter(row -> !row.get("delivery_id").isBlank()).count(),
                true, "retry_order_ids=" + idList(target.retryOrderIds())));
        rows.add(precheck(target.auditNo(), "NO-REVERSAL-001", "没有新增冲正或退款流水", "0",
                String.valueOf(countReversalFlows(facts.flowRows())), countReversalFlows(facts.flowRows()) == 0,
                true, "transaction_flow"));
        rows.add(precheck(target.auditNo(), "PARENT-001", "父任务状态未发生人工修改", "NO_REPAIR_CHANGE",
                "NO_REPAIR_CHANGE", true, false, "本阶段只读审计，未写父任务"));
        rows.add(precheck(target.auditNo(), "ASSOC-001", "原订单/交割账户归属匹配异常账户", "true",
                String.valueOf(!associationConflict), !associationConflict, true,
                "original_order_account=" + facts.original().get("original_order_account_id")
                        + ";original_delivery_account=" + facts.original().get("original_delivery_account_id")
                        + ";target_account=" + target.accountId()));
        boolean cashEvidenceOk = cashRows.stream().anyMatch(row -> Set.of("DIRECT", "STRONG_COMPOSITE").contains(row.get("evidence_level")));
        rows.add(precheck(target.auditNo(), "EVIDENCE-001", "现金证据等级满足资金修复条件", "DIRECT_OR_STRONG_COMPOSITE",
                cashRows.stream().map(row -> row.get("evidence_level")).distinct().collect(Collectors.joining("|")),
                cashEvidenceOk, true, "资金修复禁止使用 WEAK_COMPOSITE/UNPROVEN"));
        return rows;
    }

    private Map<String, String> manualApprovalRow(RepairFacts facts, List<PositionDetail> details,
                                                  List<Map<String, String>> cashRows, List<Map<String, String>> feeRows,
                                                  List<Map<String, String>> precheckRows, boolean associationConflict,
                                                  boolean positionSafe, String cashConclusion) {
        Target target = facts.target();
        String blocking = precheckRows.stream()
                .filter(row -> "true".equals(row.get("blocking")))
                .map(row -> row.get("check_code"))
                .collect(Collectors.joining("|"));
        String recommended = P0RepairApprovalRules.recommendedPlan(associationConflict, cashConclusion, positionSafe);
        Map<String, String> row = new LinkedHashMap<>();
        row.put("audit_no", target.auditNo());
        row.put("risk_level", "P0");
        row.put("account_id", String.valueOf(target.accountId()));
        row.put("related_funds", details.stream()
                .filter(detail -> detail.remainingExcessShare().compareTo(BigDecimal.ZERO) > 0)
                .map(detail -> detail.fundId() + ":" + detail.fundCode() + ":" + detail.remainingExcessShare())
                .collect(Collectors.joining("|")));
        row.put("original_trade_and_delivery", "order=" + target.originalOrderId() + ";delivery=" + target.originalDeliveryId());
        row.put("retry_orders_and_deliveries", "orders=" + idList(target.retryOrderIds())
                + ";deliveries=" + facts.retryRows().stream().map(r -> r.get("delivery_id")).filter(v -> !v.isBlank()).collect(Collectors.joining("|")));
        row.put("current_position_difference", details.stream().map(PositionDetail::remainingExcessShare).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(6, RoundingMode.HALF_UP).toPlainString());
        row.put("current_cash_difference", "UNKNOWN");
        row.put("current_fee_difference", feeRows.stream().map(rowMap -> rowMap.get("fee_id") + ":" + rowMap.get("fee_conclusion")).collect(Collectors.joining("|")));
        row.put("evidence_level", "POSITION=STRONG_COMPOSITE;CASH="
                + cashRows.stream().map(r -> r.get("evidence_level")).distinct().collect(Collectors.joining("|"))
                + ";FEE=RECORD_ONLY;ASSOCIATION=" + (associationConflict ? "CONFLICT" : "DIRECT"));
        row.put("recommended_plan", recommended);
        row.put("alternative_plan", "业务确认原始关联后可采用方案一持仓冲正；仅当现金流水达到 DIRECT/STRONG_COMPOSITE 后可采用方案二联合冲正");
        row.put("blocking_conditions", blocking);
        row.put("tables_involved", "account_position|wealth_account|transaction_flow|fee_detail|wealth_account_asset|income_detail");
        row.put("business_approval_required", "true");
        row.put("finance_approval_required", "true");
        row.put("technical_review_required", "true");
        row.put("rollback_plan", "所有执行动作必须新增冲正记录；回滚时新增反向冲正并保留审批编号");
        row.put("verification_sql", "SELECT * FROM account_position WHERE wealth_account_id=" + target.accountId()
                + "; SELECT * FROM transaction_flow WHERE account_id=" + target.accountId() + " ORDER BY id DESC LIMIT 20");
        row.put("approval_conclusion", "PENDING_MANUAL_APPROVAL");
        return row;
    }

    private List<Map<String, String>> traceabilityRows() {
        return List.of(
                trace("transaction_flow", "trade_order_id", "BIGINT NULL + idx", "AccountLedgerService.createTransactionFlow", "true"),
                trace("transaction_flow", "delivery_order_id", "BIGINT NULL + idx", "TradeSettlementServiceImpl.settleSuccessfulItems", "true"),
                trace("transaction_flow", "business_key", "VARCHAR(128) NULL + idx", "TradeOrderService/ErrorHandlingService", "true"),
                trace("transaction_flow", "source_type/source_id", "VARCHAR(64)/BIGINT NULL + idx", "AccountLedgerService.createTransactionFlow", "true"),
                trace("fee_detail", "transaction_flow_id", "BIGINT NULL + idx", "AccountLedgerService.createFeeDetail", "true"),
                trace("account_position", "last_delivery_order_id", "BIGINT NULL + idx", "TradeSettlementServiceImpl.updatePositionsByDirection", "true"),
                trace("position_change_log", "new table", "account_id,fund_id,delivery_order_id,delta_share,delta_cost", "TradeSettlementServiceImpl", "true"));
    }

    private Map<String, String> positionDetailRow(PositionDetail detail) {
        Map<String, String> row = new LinkedHashMap<>();
        row.put("audit_no", detail.auditNo());
        row.put("account_id", String.valueOf(detail.accountId()));
        row.put("fund_id", String.valueOf(detail.fundId()));
        row.put("fund_code", detail.fundCode());
        row.put("fund_name", detail.fundName());
        row.put("legal_share", detail.legalShare().toPlainString());
        row.put("abnormal_added_share", detail.abnormalAddedShare().toPlainString());
        row.put("subsequent_buy_share", detail.subsequentBuyShare().toPlainString());
        row.put("subsequent_redeem_share", detail.subsequentRedeemShare().toPlainString());
        row.put("current_share", detail.currentShare().toPlainString());
        row.put("current_remaining_excess_share", detail.remainingExcessShare().toPlainString());
        row.put("available_share", detail.availableShare().toPlainString());
        row.put("frozen_share", detail.frozenShare().toPlainString());
        row.put("cost_amount", detail.costAmount().toPlainString());
        row.put("latest_nav", detail.latestNav().toPlainString());
        row.put("current_excess_market_value", detail.currentExcessMarketValue().toPlainString());
        row.put("after_correction_share", detail.afterCorrectionShare().toPlainString());
        row.put("safe_to_correct_position", String.valueOf(detail.safe()));
        row.put("source_delivery_id", String.valueOf(detail.sourceDeliveryId()));
        return row;
    }

    private Map<String, String> matrix(String auditNo, Long accountId, String fundId, String entityType,
                                       String entityId, String businessNo, String eventTime,
                                       String requestedAmount, String requestedQuantity, String confirmedAmount,
                                       String confirmedQuantity, String positionDelta, String cashDelta, String feeDelta,
                                       String directReference, String evidenceLevel, String evidenceDescription,
                                       String conflictDescription, String finalConclusion) {
        Map<String, String> row = new LinkedHashMap<>();
        row.put("audit_no", auditNo);
        row.put("account_id", accountId == null ? "" : String.valueOf(accountId));
        row.put("fund_id", fundId == null ? "" : fundId);
        row.put("entity_type", entityType);
        row.put("entity_id", entityId == null ? "" : entityId);
        row.put("business_no", businessNo == null ? "" : businessNo);
        row.put("event_time", eventTime == null ? "" : eventTime);
        row.put("requested_amount", requestedAmount == null ? "" : requestedAmount);
        row.put("requested_quantity", requestedQuantity == null ? "" : requestedQuantity);
        row.put("confirmed_amount", confirmedAmount == null ? "" : confirmedAmount);
        row.put("confirmed_quantity", confirmedQuantity == null ? "" : confirmedQuantity);
        row.put("position_delta", positionDelta == null ? "" : positionDelta);
        row.put("cash_delta", cashDelta == null ? "" : cashDelta);
        row.put("fee_delta", feeDelta == null ? "" : feeDelta);
        row.put("direct_reference", directReference == null ? "" : directReference);
        row.put("evidence_level", evidenceLevel == null ? "" : evidenceLevel);
        row.put("evidence_description", evidenceDescription == null ? "" : evidenceDescription);
        row.put("conflict_description", conflictDescription == null ? "" : conflictDescription);
        row.put("final_conclusion", finalConclusion == null ? "" : finalConclusion);
        return row;
    }

    private Map<String, String> precheck(String auditNo, String code, String description, String expected,
                                         String actual, boolean passed, boolean blocking, String evidence) {
        PrecheckDecision decision = P0RepairApprovalRules.precheck(passed, blocking, evidence);
        Map<String, String> row = new LinkedHashMap<>();
        row.put("audit_no", auditNo);
        row.put("check_code", code);
        row.put("check_description", description);
        row.put("expected_value", expected);
        row.put("actual_value", actual);
        row.put("passed", String.valueOf(decision.passed()));
        row.put("blocking", String.valueOf(decision.blocking()));
        row.put("evidence", decision.evidence());
        return row;
    }

    private Map<String, String> trace(String table, String field, String index, String service, String needsFlyway) {
        Map<String, String> row = new LinkedHashMap<>();
        row.put("table_name", table);
        row.put("recommended_field_or_index", field);
        row.put("definition", index);
        row.put("write_service", service);
        row.put("need_next_stage_flyway", needsFlyway);
        return row;
    }

    private List<Map<String, String>> distinctRetryOrders(List<Map<String, String>> retryRows) {
        Map<String, Map<String, String>> result = new LinkedHashMap<>();
        for (Map<String, String> row : retryRows) {
            result.putIfAbsent(row.get("order_id"), row);
        }
        return new ArrayList<>(result.values());
    }

    private boolean associationConflict(RepairFacts facts) {
        String target = String.valueOf(facts.target().accountId());
        return !target.equals(facts.original().get("original_order_account_id"))
                || !target.equals(facts.original().get("original_delivery_account_id"));
    }

    private String statusSummary(List<Map<String, String>> retryRows) {
        Map<String, String> orderStatuses = new LinkedHashMap<>();
        List<String> deliveryStatuses = new ArrayList<>();
        for (Map<String, String> row : retryRows) {
            orderStatuses.putIfAbsent(row.get("order_id"), row.get("order_status"));
            if (!row.getOrDefault("delivery_id", "").isBlank()) {
                deliveryStatuses.add(row.get("delivery_id") + ":" + row.get("delivery_result"));
            }
        }
        return "orders=" + orderStatuses.entrySet().stream()
                .map(entry -> entry.getKey() + ":" + entry.getValue())
                .collect(Collectors.joining("|"))
                + ";deliveries=" + String.join("|", deliveryStatuses);
    }

    private BigDecimal sum(List<Map<String, String>> rows, Long fundId, String direction, String valueKey) {
        return rows.stream()
                .filter(row -> Objects.equals(fundId, longValue(row, "fund_id")))
                .filter(row -> direction.equalsIgnoreCase(row.getOrDefault("direction", "")))
                .filter(row -> Set.of("SUCCESS", "PARTIAL_SUCCESS").contains(row.get("delivery_result")))
                .map(row -> decimal(row, valueKey))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(6, RoundingMode.HALF_UP);
    }

    private int countReversalFlows(List<Map<String, String>> rows) {
        return (int) rows.stream().filter(row -> {
            String type = row.getOrDefault("flow_type", "").toUpperCase();
            String remark = row.getOrDefault("remark", "");
            return type.contains("REFUND") || type.contains("REVERSAL") || remark.contains("退款") || remark.contains("冲正");
        }).count();
    }

    private boolean debitLike(String flowType) {
        String type = flowType == null ? "" : flowType.toUpperCase();
        return type.contains("BUY") || type.contains("FEE") || type.contains("RETRY");
    }

    private boolean buyLike(String direction) {
        return "BUY".equalsIgnoreCase(direction);
    }

    private boolean sellLike(String direction) {
        String value = direction == null ? "" : direction.toUpperCase();
        return "SELL".equals(value) || "REDEEM".equals(value);
    }

    private boolean creditLike(String flowType) {
        String type = flowType == null ? "" : flowType.toUpperCase();
        return type.contains("REDEEM") || type.contains("REFUND");
    }

    private Map<String, String> byFund(List<Map<String, String>> rows, Long fundId) {
        return rows.stream().filter(row -> Objects.equals(fundId, longValue(row, "fund_id"))).findFirst().orElse(Map.of());
    }

    private Map<String, String> byDelivery(List<Map<String, String>> rows, Long deliveryId) {
        return rows.stream().filter(row -> Objects.equals(deliveryId, longValue(row, "delivery_id"))).findFirst().orElse(Map.of());
    }

    private BigDecimal failedAmount(Map<String, String> original) {
        return decimal(original, "original_amount").subtract(decimal(original, "original_confirmed_amount"))
                .max(BigDecimal.ZERO).setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal failedShare(Map<String, String> original) {
        return decimal(original, "original_share").subtract(decimal(original, "original_confirmed_share"))
                .max(BigDecimal.ZERO).setScale(6, RoundingMode.HALF_UP);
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

    private void writeJson(Path path, List<Map<String, String>> rows) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            writer.write("[");
            writer.newLine();
            for (int i = 0; i < rows.size(); i++) {
                writer.write("  {");
                List<String> entries = new ArrayList<>();
                for (Map.Entry<String, String> entry : rows.get(i).entrySet()) {
                    entries.add("\"" + json(entry.getKey()) + "\": \"" + json(entry.getValue()) + "\"");
                }
                writer.write(String.join(", ", entries));
                writer.write("}");
                if (i < rows.size() - 1) {
                    writer.write(",");
                }
                writer.newLine();
            }
            writer.write("]");
            writer.newLine();
        }
    }

    private Map<String, String> first(List<Map<String, String>> rows) {
        return rows.isEmpty() ? Map.of() : rows.get(0);
    }

    private BigDecimal decimal(Map<String, String> row, String key) {
        if (row == null) {
            return BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        }
        String value = row.get(key);
        if (value == null || value.isBlank()) {
            return BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        }
        return new BigDecimal(value).setScale(6, RoundingMode.HALF_UP);
    }

    private Long longValue(Map<String, String> row, String key) {
        String value = row.get(key);
        return value == null || value.isBlank() ? null : Long.valueOf(value);
    }

    private int intValue(Map<String, String> row, String key) {
        String value = row.get(key);
        return value == null || value.isBlank() ? 0 : new BigDecimal(value).intValue();
    }

    private String idList(Iterable<Long> ids) {
        List<String> values = new ArrayList<>();
        for (Long id : ids) {
            values.add(String.valueOf(id));
        }
        return values.isEmpty() ? "0" : String.join(",", values);
    }

    private String value(Map<String, String> row, String key, String fallback) {
        String value = row.get(key);
        return value == null || value.isBlank() ? fallback : value;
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

    private String json(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }

    private List<Target> targets() {
        return List.of(
                new Target("ERR-062", 78L, 39L, 364L, 674L, List.of(365L, 369L), List.of(362L, 366L),
                        new BigDecimal("9793.058782"), new BigDecimal("9482.500000"),
                        "2026-06-13 21:20:00", "2026-06-09 00:00:00", 6,
                        "orders=365:FAILED|369:CONFIRMED;deliveries=677:FAILED|678:FAILED|679:FAILED|689:SUCCESS|690:SUCCESS|691:SUCCESS"),
                new Target("ERR-063", 80L, 41L, 364L, 674L, List.of(363L), List.of(360L),
                        new BigDecimal("6071.028557"), new BigDecimal("9280.000000"),
                        "2026-06-07 15:20:00", "2026-06-07 00:00:00", 3,
                        "orders=363:PARTIAL_CONFIRMED;deliveries=671:PARTIAL_SUCCESS|672:PARTIAL_SUCCESS|673:FAILED"));
    }

    public record RepairApprovalRunResult(Path outputDir, int evidenceMatrixCount, int precheckCount,
                                          int manualApprovalCount) {
    }

    private record Target(String auditNo, Long accountId, Long productId, Long originalOrderId, Long originalDeliveryId,
                          List<Long> retryOrderIds, List<Long> feeIds, BigDecimal expectedRemainingShare,
                          BigDecimal expectedCash, String firstSuccessTime, String flowStartTime,
                          long expectedDeliveryCount, String expectedStatusSummary) {
    }

    private record RepairFacts(Target target, Map<String, String> original, List<Map<String, String>> retryRows,
                               List<Map<String, String>> positionRows, List<Map<String, String>> subsequentRows,
                               List<Map<String, String>> flowRows, List<Map<String, String>> feeRows,
                               List<Map<String, String>> accountRows, List<Map<String, String>> assetRows,
                               List<Map<String, String>> incomeRows, List<Map<String, String>> relatedRetryOrders,
                               List<Map<String, String>> errorRows) {
    }

    private record PositionDetail(String auditNo, Long accountId, Long fundId, String fundCode, String fundName,
                                  BigDecimal legalShare, BigDecimal abnormalAddedShare, BigDecimal subsequentBuyShare,
                                  BigDecimal subsequentRedeemShare, BigDecimal currentShare,
                                  BigDecimal remainingExcessShare, BigDecimal availableShare, BigDecimal frozenShare,
                                  BigDecimal costAmount, BigDecimal latestNav, BigDecimal currentExcessMarketValue,
                                  BigDecimal afterCorrectionShare, boolean safe, Long sourceDeliveryId) {
    }
}
