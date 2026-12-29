package com.example.advisor.client.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.dto.ClientReportAllocationResponse;
import com.example.advisor.client.dto.ClientReportAssetSummaryResponse;
import com.example.advisor.client.dto.ClientReportCurveResponse;
import com.example.advisor.client.dto.ClientReportDetailResponse;
import com.example.advisor.client.dto.ClientReportFeeResponse;
import com.example.advisor.client.dto.ClientReportItemResponse;
import com.example.advisor.client.dto.ClientReportPositionResponse;
import com.example.advisor.client.dto.ClientReportQueryRequest;
import com.example.advisor.client.dto.ClientReportRiskMetricResponse;
import com.example.advisor.client.dto.ClientReportStatsResponse;
import com.example.advisor.client.dto.ClientReportTradeResponse;
import com.example.advisor.client.dto.GenerateClientReportRequest;
import com.example.advisor.client.entity.ClientInvestmentReport;
import com.example.advisor.client.entity.ClientMessage;
import com.example.advisor.client.entity.ClientReportAssetAllocation;
import com.example.advisor.client.entity.ClientReportAssetSummary;
import com.example.advisor.client.entity.ClientReportCurve;
import com.example.advisor.client.entity.ClientReportFeeSummary;
import com.example.advisor.client.entity.ClientReportPosition;
import com.example.advisor.client.entity.ClientReportRiskMetric;
import com.example.advisor.client.entity.ClientReportTradeSummary;
import com.example.advisor.client.mapper.ClientInvestmentReportMapper;
import com.example.advisor.client.mapper.ClientMessageMapper;
import com.example.advisor.client.mapper.ClientReportAssetAllocationMapper;
import com.example.advisor.client.mapper.ClientReportAssetSummaryMapper;
import com.example.advisor.client.mapper.ClientReportCurveMapper;
import com.example.advisor.client.mapper.ClientReportFeeSummaryMapper;
import com.example.advisor.client.mapper.ClientReportPositionMapper;
import com.example.advisor.client.mapper.ClientReportRiskMetricMapper;
import com.example.advisor.client.mapper.ClientReportTradeSummaryMapper;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.client.service.ClientReportService;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.trade.entity.FeeDetail;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TransactionFlow;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.entity.WealthAccountAsset;
import com.example.advisor.trade.mapper.FeeDetailMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.TransactionFlowMapper;
import com.example.advisor.trade.mapper.WealthAccountAssetMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ClientReportServiceImpl implements ClientReportService {

    private final org.springframework.jdbc.core.JdbcTemplate db;
    private final ClientIdentityResolver clientIdentityResolver;
    private final ClientInvestmentReportMapper reportMapper;
    private final ClientReportAssetSummaryMapper assetSummaryMapper;
    private final ClientReportPositionMapper positionMapper;
    private final ClientReportAssetAllocationMapper allocationMapper;
    private final ClientReportRiskMetricMapper riskMetricMapper;
    private final ClientReportFeeSummaryMapper feeSummaryMapper;
    private final ClientReportTradeSummaryMapper tradeSummaryMapper;
    private final ClientReportCurveMapper curveMapper;
    private final ClientMessageMapper messageMapper;
    private final WealthAccountMapper wealthAccountMapper;
    private final WealthAccountAssetMapper assetMapper;
    private final FeeDetailMapper feeDetailMapper;
    private final TransactionFlowMapper transactionFlowMapper;
    private final TradeOrderMapper tradeOrderMapper;
    private final PortfolioProductMapper productMapper;

    @Override
    public PageResult<ClientReportItemResponse> list(String authorization, ClientReportQueryRequest request) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        List<ClientInvestmentReport> reports = reportMapper.selectList(new LambdaQueryWrapper<ClientInvestmentReport>()
                        .eq(ClientInvestmentReport::getCustomerId, client.getCustomerId())
                        .eq(ClientInvestmentReport::getStatus, "PUBLISHED")
                        .eq(StringUtils.hasText(request.getReportType()), ClientInvestmentReport::getReportType, ClientLabelSupport.normalize(request.getReportType()))
                        .ge(request.getYear() != null, ClientInvestmentReport::getPeriodStart, request.getYear() == null ? null : LocalDate.of(request.getYear(), 1, 1))
                        .lt(request.getYear() != null, ClientInvestmentReport::getPeriodStart, request.getYear() == null ? null : LocalDate.of(request.getYear() + 1, 1, 1))
                        .orderByDesc(ClientInvestmentReport::getPeriodEnd)
                        .orderByDesc(ClientInvestmentReport::getId))
                .stream()
                .filter(report -> request.getProductId() == null || reportContainsProduct(report.getId(), request.getProductId()))
                .toList();
        List<ClientReportItemResponse> records = reports.stream().map(this::toItem).toList();
        long page = request.resolvedPage();
        long size = request.resolvedSize();
        int from = (int) Math.min(records.size(), Math.max(0, (page - 1) * size));
        int to = (int) Math.min(records.size(), from + size);
        return PageResult.<ClientReportItemResponse>builder()
                .records(records.subList(from, to))
                .total(records.size())
                .pageNo(page)
                .pageSize(size)
                .build();
    }

    @Override
    public ClientReportDetailResponse detail(String authorization, Long reportId) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        ClientInvestmentReport report = reportMapper.selectById(reportId);
        if (report == null || !Objects.equals(report.getCustomerId(), client.getCustomerId()) || !"PUBLISHED".equals(ClientLabelSupport.normalize(report.getStatus()))) {
            throw new BusinessException(404, "报告不存在或无权查看");
        }
        WealthAccount account = wealthAccountMapper.selectById(report.getAccountId());
        ClientReportDetailResponse response = new ClientReportDetailResponse();
        response.setReportId(report.getId());
        response.setReportNo(report.getReportNo());
        response.setReportTitle(report.getReportTitle());
        response.setReportType(report.getReportType());
        response.setReportTypeLabel(ClientLabelSupport.reportTypeLabel(report.getReportType()));
        response.setReportPeriod(report.getReportPeriod());
        response.setReportPeriodLabel(ClientLabelSupport.reportPeriodLabel(report.getReportType(), report.getReportPeriod(), report.getPeriodStart()));
        response.setCustomerName(client.getCustomerName());
        response.setAccountId(report.getAccountId());
        response.setAccountNoMasked(account == null ? "-" : ClientLabelSupport.maskAccountNo(account.getAccountNo()));
        response.setPeriodStart(report.getPeriodStart());
        response.setPeriodEnd(report.getPeriodEnd());
        response.setGeneratedAt(report.getGeneratedAt());
        response.setPublishTime(report.getPublishTime());
        response.setSummary(report.getSummary());
        response.setRiskNotice(report.getRiskNotice());
        response.setAssetSummary(toAsset(assetSummary(report.getId())));
        response.setRiskMetric(toRisk(riskMetric(report.getId())));
        response.setCurves(curveMapper.selectList(new LambdaQueryWrapper<ClientReportCurve>()
                        .eq(ClientReportCurve::getReportId, report.getId())
                        .orderByAsc(ClientReportCurve::getCurveDate))
                .stream().map(this::toCurve).toList());
        response.setPositions(positionMapper.selectList(new LambdaQueryWrapper<ClientReportPosition>()
                        .eq(ClientReportPosition::getReportId, report.getId())
                        .orderByDesc(ClientReportPosition::getClosingMarketValue))
                .stream().map(this::toPosition).toList());
        response.setAllocations(allocationMapper.selectList(new LambdaQueryWrapper<ClientReportAssetAllocation>()
                        .eq(ClientReportAssetAllocation::getReportId, report.getId())
                        .orderByAsc(ClientReportAssetAllocation::getSnapshotType)
                        .orderByAsc(ClientReportAssetAllocation::getId))
                .stream().map(this::toAllocation).toList());
        response.setFees(feeSummaryMapper.selectList(new LambdaQueryWrapper<ClientReportFeeSummary>()
                        .eq(ClientReportFeeSummary::getReportId, report.getId())
                        .orderByAsc(ClientReportFeeSummary::getId))
                .stream().map(this::toFee).toList());
        response.setTrades(tradeSummaryMapper.selectList(new LambdaQueryWrapper<ClientReportTradeSummary>()
                        .eq(ClientReportTradeSummary::getReportId, report.getId())
                        .orderByAsc(ClientReportTradeSummary::getId))
                .stream().map(this::toTrade).toList());
        response.setAdvisorSummary(buildAdvisorSummary(response));
        response.setRebalanceRecords(rebalanceRecords(report));
        reportEvent(reportId,client.getUserId(),"VIEWED");
        response.setDataVersion(report.getDataVersion());
        response.setGeneratedBy(db.queryForObject("""
                SELECT COALESCE((SELECT CASE WHEN user_id=? THEN '本人申请' ELSE '系统生成' END
                    FROM wm_report_event WHERE report_id=? AND event_type='GENERATED' LIMIT 1),'历史导入')
                """,String.class,client.getUserId(),reportId));
        response.setViewCount(db.queryForObject("""
                SELECT COUNT(*) FROM wm_report_event WHERE report_id=? AND event_type='VIEWED'
                """,Long.class,reportId));
        return response;
    }

    @Override
    public ClientReportStatsResponse stats(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        List<ClientInvestmentReport> reports = reportMapper.selectList(new LambdaQueryWrapper<ClientInvestmentReport>()
                .eq(ClientInvestmentReport::getCustomerId, client.getCustomerId())
                .eq(ClientInvestmentReport::getStatus, "PUBLISHED"));
        int year = LocalDate.now().getYear();
        return ClientReportStatsResponse.builder()
                .total(reports.size())
                .currentYear(reports.stream().filter(item -> item.getPeriodStart() != null && item.getPeriodStart().getYear() == year).count())
                .monthly(reports.stream().filter(item -> "MONTHLY".equals(ClientLabelSupport.normalize(item.getReportType()))).count())
                .quarterly(reports.stream().filter(item -> "QUARTERLY".equals(ClientLabelSupport.normalize(item.getReportType()))).count())
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long generate(GenerateClientReportRequest request) {
        WealthAccount account = wealthAccountMapper.lockById(request.getAccountId());
        if (account == null || !Objects.equals(account.getCustomerId(), request.getCustomerId())) {
            throw new BusinessException(400, "客户账户不匹配");
        }
        if (request.getPeriodEnd().isBefore(request.getPeriodStart())) {
            throw new BusinessException(400, "报告周期结束日期不能早于开始日期");
        }
        String reportType = ClientLabelSupport.normalize(request.getReportType());
        if (!Set.of("MONTHLY", "QUARTERLY").contains(reportType)) {
            throw new BusinessException(400, "报告类型不支持");
        }
        String period = periodCode(reportType, request.getPeriodStart());
        if(!period.equals(periodCode(reportType,request.getPeriodEnd())) || request.getPeriodEnd().isAfter(LocalDate.now())){
            throw new BusinessException(400,"报告须在同一月份或季度内，结束时间不能超过今天");
        }
        ClientInvestmentReport existing = reportMapper.selectOne(new LambdaQueryWrapper<ClientInvestmentReport>()
                .eq(ClientInvestmentReport::getCustomerId, request.getCustomerId())
                .eq(ClientInvestmentReport::getAccountId, request.getAccountId())
                .eq(ClientInvestmentReport::getReportType, reportType)
                .eq(ClientInvestmentReport::getReportPeriod, period)
                .orderByDesc(ClientInvestmentReport::getDataVersion)
                .last("LIMIT 1"));
        if(request.getReviseReportId()!=null && (existing==null || !existing.getId().equals(request.getReviseReportId())))
            throw new BusinessException(409,"报告版本已经变化，请重新载入");
        if(existing!=null && "PUBLISHED".equals(existing.getStatus()) && request.getReviseReportId()==null){
            if(!existing.getPeriodStart().equals(request.getPeriodStart()) || !existing.getPeriodEnd().equals(request.getPeriodEnd()))
                throw new BusinessException(409,"该期间已有不同截止日的报告，请从报告详情生成修订版");
            return existing.getId();
        }
        int version=existing==null ? 1 : existing.getDataVersion()+1;
        ClientInvestmentReport report = new ClientInvestmentReport();
        report.setReportNo("WM-"+account.getId()+"-"+period+"-"+version);
        report.setCustomerId(request.getCustomerId());
        report.setAccountId(request.getAccountId());
        report.setReportType(reportType);
        report.setReportPeriod(period);
        report.setPeriodStart(request.getPeriodStart());
        report.setPeriodEnd(request.getPeriodEnd());
        report.setReportTitle(reportTitle(reportType, request.getPeriodStart())+" · "+ClientLabelSupport.maskAccountNo(account.getAccountNo())+" · V"+version);
        report.setStatus(Boolean.FALSE.equals(request.getPublishAfterGenerate()) ? "GENERATED" : "PUBLISHED");
        report.setPublishTime("PUBLISHED".equals(report.getStatus()) ? LocalDateTime.now() : null);
        report.setGeneratedAt(LocalDateTime.now());
        report.setDataVersion(version);
        report.setRiskNotice("本报告基于账户历史数据生成，仅用于展示投资服务情况，不代表未来收益。");
        report.setSummary("报告根据账户资产、持仓、收益、交易和费用数据生成。");
        reportMapper.insert(report);
        fillGeneratedDetail(report, account);
        reportEvent(report.getId(),request.getRequesterUserId(),"GENERATED");
        if ("PUBLISHED".equals(report.getStatus())) {
            reportEvent(report.getId(),request.getRequesterUserId(),"PUBLISHED");
            upsertReportMessage(report);
            reportEvent(report.getId(),request.getRequesterUserId(),"NOTIFIED");
        }
        return report.getId();
    }

    private void reportEvent(long reportId, Long userId, String event) {
        db.update("INSERT INTO wm_report_event(report_id,user_id,event_type) VALUES(?,?,?)",reportId,userId,event);
    }

    private void fillGeneratedDetail(ClientInvestmentReport report, WealthAccount account) {
        Long id=account.getId();
        var start=report.getPeriodStart();
        var end=report.getPeriodEnd();
        var rows=assetMapper.selectList(new LambdaQueryWrapper<WealthAccountAsset>()
                .eq(WealthAccountAsset::getAccountId,id)
                .between(WealthAccountAsset::getAssetDate,start,end)
                .orderByAsc(WealthAccountAsset::getAssetDate));
        if(rows.isEmpty())throw new BusinessException(409,"本期没有账户快照，请先完成估值");
        var previous=nearestAsset(id,start.minusDays(1));
        var close=rows.get(rows.size()-1);
        var transfers=transactionFlowMapper.selectList(new LambdaQueryWrapper<TransactionFlow>()
                .eq(TransactionFlow::getAccountId,id).eq(TransactionFlow::getStatus,"SUCCESS")
                .in(TransactionFlow::getFlowType,"TRANSFER_IN","TRANSFER_OUT","OPEN_ACCOUNT")
                .ge(TransactionFlow::getFlowTime,start.atStartOfDay())
                .lt(TransactionFlow::getFlowTime,end.plusDays(1).atStartOfDay()));
        BigDecimal cashIn=BigDecimal.ZERO,cashOut=BigDecimal.ZERO;
        for(var f:transfers) {
            if ("TRANSFER_OUT".equals(f.getFlowType())) cashOut=cashOut.add(f.getAmount().abs());
            else cashIn=cashIn.add(f.getAmount().abs());
        }
        var income=rows.stream().map(WealthAccountAsset::getDailyIncome).reduce(BigDecimal.ZERO,BigDecimal::add);
        var net=cashIn.subtract(cashOut);
        var opening=previous==null ? close.getTotalAsset().subtract(net).subtract(income) : previous.getTotalAsset();
        var closing=close.getTotalAsset();
        var actualIncome=closing.subtract(opening).subtract(net);
        var invested=closing.subtract(close.getAccumulatedIncome());
        ClientReportAssetSummary summary=new ClientReportAssetSummary();
        summary.setReportId(report.getId());
        summary.setOpeningAsset(opening);
        summary.setClosingAsset(closing);
        summary.setAvailableAmount(close.getAvailableAmount());
        summary.setInvestedAmount(close.getMarketValue());
        summary.setPeriodIncome(actualIncome);
        summary.setCumulativeIncome(close.getAccumulatedIncome());
        if(opening.add(cashIn).signum()>0) summary.setPeriodReturn(ClientLabelSupport.percent(actualIncome,opening.add(cashIn)));
        if(invested.signum()>0) summary.setCumulativeReturn(ClientLabelSupport.percent(close.getAccumulatedIncome(),invested));
        summary.setNetCashFlow(net);
        assetSummaryMapper.insert(summary);
        if(previous!=null) insertAllocations(report,previous,"OPENING");
        insertAllocations(report,close,"CLOSING");
        var product=productMapper.selectById(account.getProductId());
        var confirmed=insertGeneratedTrades(report,id);
        if(product!=null && (close.getMarketValue().signum()!=0 || previous!=null && previous.getMarketValue().signum()!=0
                  || confirmed[0].signum()!=0 || confirmed[1].signum()!=0)) {
            var holding=new ClientReportPosition();
            holding.setReportId(report.getId());
            holding.setProductId(product.getId());
            holding.setProductNameSnapshot(product.getProductName());
            holding.setOpeningMarketValue(previous==null?BigDecimal.ZERO:previous.getMarketValue());
            holding.setClosingMarketValue(close.getMarketValue());
            holding.setHoldingRatio(ClientLabelSupport.percent(close.getMarketValue(),closing));
            holding.setPeriodIncome(actualIncome);
            holding.setBuyAmount(confirmed[0]);
            holding.setRedeemAmount(confirmed[1]);
            // Each wealth account belongs to exactly one portfolio. Do not apportion it across unrelated products.
            if(actualIncome.signum()!=0)holding.setIncomeContribution(BigDecimal.valueOf(100));
            positionMapper.insert(holding);
        }
        insertGeneratedFees(report,id);
        var risk=new ClientReportRiskMetric();
        risk.setReportId(report.getId());
        risk.setRiskLevel(product==null || product.getRiskLevel()==null?"UNKNOWN":product.getRiskLevel());
        risk.setRiskChange("风险等级取自本账户对应产品。无完整收益率序列时不展示历史风险指标。");
        risk.setConcentration(db.queryForObject("""
            SELECT MAX(market_value)*100 / NULLIF(SUM(market_value),0) FROM wm_close_position
            WHERE account_id=? AND run_id=(SELECT MAX(run_id) FROM wm_close_balance WHERE account_id=? AND nav_date=?)
            """,BigDecimal.class,id,id,close.getAssetDate()));
        riskMetricMapper.insert(risk);
        for(var row:rows) {
            var curve=new ClientReportCurve();
            curve.setReportId(report.getId());
            curve.setCurveDate(row.getAssetDate());
            curve.setAssetValue(row.getTotalAsset());
            curve.setCumulativeIncome(row.getAccumulatedIncome());
            curve.setPeriodIncome(row.getDailyIncome());
            curveMapper.insert(curve);
        }
        var pending=db.queryForObject("""
            SELECT SUM(accrued) FROM trade_advice_accrual WHERE account_id=? AND fee_day BETWEEN ? AND ? AND charged_at IS NULL
            """, BigDecimal.class,id,start,end);
        report.setSummary("按本账户 "+rows.size()+" 个估值日汇总，期末快照截至 "+close.getAssetDate()+"。"
                +"净流入 "+net.setScale(2,RoundingMode.HALF_UP)+" 元，本期损益 "+actualIncome.setScale(2,RoundingMode.HALF_UP)+" 元。"
                +(previous==null?"无期初快照，期初资产按本期入出金与已记日收益倒算。":"")
                +"本期收益率以期初资产加本期转入为基数。交易按委托受理日统计。"
                +(pending==null?"":"截至生成时，本期已计提未扣收投顾费 "+pending.setScale(4,RoundingMode.HALF_UP)+" 元，未计入实收费用。"));
        reportMapper.updateById(report);
    }

    private void insertAllocations(ClientInvestmentReport report,WealthAccountAsset row,String step){
        var balances=new LinkedHashMap<String,BigDecimal>();
        balances.put("PORTFOLIO",row.getMarketValue());
        balances.put("CASH",row.getAvailableAmount());
        balances.put("OTHER",row.getTotalAsset().subtract(row.getMarketValue()).subtract(row.getAvailableAmount()));
        balances.forEach((type,value)->{
            if(value.signum()==0)return;
            var allocation=new ClientReportAssetAllocation();
            allocation.setReportId(report.getId());
            allocation.setAllocationDate(row.getAssetDate());
            allocation.setSnapshotType(step);
            allocation.setAssetType(type);
            allocation.setAssetValue(value);
            allocation.setAssetRatio(ClientLabelSupport.percent(value,row.getTotalAsset()));
            allocationMapper.insert(allocation);
        });
    }

    private void insertGeneratedFees(ClientInvestmentReport report, Long accountId) {
        Map<String, BigDecimal> totals = feeDetailMapper.selectList(new LambdaQueryWrapper<FeeDetail>()
                        .eq(FeeDetail::getAccountId, accountId)
                        .in(FeeDetail::getStatus,"DEBITED","REFUNDED","CHARGED","RECORDED_ONLY")
                        .between(FeeDetail::getFeeDate, report.getPeriodStart(), report.getPeriodEnd()))
                .stream().collect(Collectors.groupingBy(item -> switch(item.getFeeType()) {
                    case "BUY_FEE" -> "SUBSCRIPTION_FEE";
                    case "REDEEM_FEE" -> "REDEMPTION_FEE";
                    case "SERVICE_FEE" -> "ADVISORY_FEE";
                    default -> item.getFeeType();
                }, LinkedHashMap::new, Collectors.reducing(BigDecimal.ZERO,
                        item -> ("REFUNDED".equals(item.getStatus()) || "SUBSCRIPTION_REFUND".equals(item.getFeeType())) ? item.getFeeAmount().abs().negate() : item.getFeeAmount(),
                        BigDecimal::add)));
        totals.forEach((type,amount)->{
            ClientReportFeeSummary fee = new ClientReportFeeSummary();
            fee.setReportId(report.getId());
            fee.setFeeType(type);
            fee.setFeeAmount(amount);
            feeSummaryMapper.insert(fee);
        });
    }

    private BigDecimal[] insertGeneratedTrades(ClientInvestmentReport report, Long accountId) {
        var confirmed=new BigDecimal[]{BigDecimal.ZERO,BigDecimal.ZERO};
        db.query("""
            SELECT o.order_type,COUNT(*),SUM(COALESCE(o.client_amount,i.requested,0)),SUM(COALESCE(d.filled,0)),SUM(o.status='FAILED')
            FROM trade_order o
            LEFT JOIN (SELECT order_id,SUM(amount) requested FROM trade_order_item GROUP BY order_id) i ON i.order_id=o.id
            LEFT JOIN (SELECT order_id,SUM(confirmed_amount) filled FROM delivery_order
                 WHERE result IN ('SUCCESS','PARTIAL_SUCCESS') GROUP BY order_id) d ON d.order_id=o.id
            WHERE o.wealth_account_id=? AND o.submitted_at>=? AND o.submitted_at<?
            GROUP BY o.order_type ORDER BY o.order_type
            """,row -> {
                var type=row.getString(1);
                ClientReportTradeSummary trade=new ClientReportTradeSummary();
                trade.setReportId(report.getId());
                trade.setTradeType(type);
                trade.setTradeCount(row.getInt(2));
                trade.setTotalAmount(row.getBigDecimal(3));
                trade.setConfirmedAmount(row.getBigDecimal(4));
                trade.setFailedCount(row.getInt(5));
                if (Set.of("BUY","SUBSCRIBE","AUTO_INVEST").contains(type)) confirmed[0]=confirmed[0].add(row.getBigDecimal(4));
                if (Set.of("REDEEM","SELL").contains(type)) confirmed[1]=confirmed[1].add(row.getBigDecimal(4));
                tradeSummaryMapper.insert(trade);
            },accountId,report.getPeriodStart().atStartOfDay(),report.getPeriodEnd().plusDays(1).atStartOfDay());
        return confirmed;
    }

    private void upsertReportMessage(ClientInvestmentReport report) {
        if (!"PUBLISHED".equals(ClientLabelSupport.normalize(report.getStatus()))) {
            return;
        }
        String key = "REPORT-" + report.getReportNo();
        ClientMessage existing = messageMapper.selectOne(new LambdaQueryWrapper<ClientMessage>()
                .eq(ClientMessage::getMessageKey, key)
                .last("LIMIT 1"));
        ClientMessage message = existing == null ? new ClientMessage() : existing;
        message.setCustomerId(report.getCustomerId());
        message.setMessageKey(key);
        message.setCategory("REPORT");
        message.setTitle(report.getReportTitle() + "已生成");
        message.setSummary("可查看本期收益、持仓变化和费用情况。");
        message.setContent("您的" + report.getReportTitle() + "已生成，可查看本期收益、持仓变化和费用情况。");
        message.setPriority("MEDIUM");
        message.setActionText("查看报告");
        message.setActionPath("/client/reports/" + report.getId());
        message.setRelatedType("REPORT");
        message.setRelatedId(report.getId());
        message.setReadStatus(existing == null ? "UNREAD" : existing.getReadStatus());
        if (existing == null) {
            messageMapper.insert(message);
        } else {
            messageMapper.updateById(message);
        }
    }

    private ClientReportItemResponse toItem(ClientInvestmentReport report) {
        ClientReportItemResponse response = new ClientReportItemResponse();
        response.setReportId(report.getId());
        response.setReportNo(report.getReportNo());
        response.setReportTitle(report.getReportTitle());
        response.setReportType(report.getReportType());
        response.setReportTypeLabel(ClientLabelSupport.reportTypeLabel(report.getReportType()));
        response.setReportPeriod(report.getReportPeriod());
        response.setReportPeriodLabel(ClientLabelSupport.reportPeriodLabel(report.getReportType(), report.getReportPeriod(), report.getPeriodStart()));
        response.setPublishTime(report.getPublishTime());
        ClientReportAssetSummary asset = assetSummary(report.getId());
        ClientReportRiskMetric risk = riskMetric(report.getId());
        response.setClosingAsset(asset == null ? BigDecimal.ZERO : asset.getClosingAsset());
        response.setPeriodIncome(asset == null ? BigDecimal.ZERO : asset.getPeriodIncome());
        response.setPeriodReturn(asset == null ? BigDecimal.ZERO : asset.getPeriodReturn());
        response.setRiskLevel(risk == null ? "UNKNOWN" : risk.getRiskLevel());
        response.setRiskLevelLabel(ClientLabelSupport.riskLevelLabel(response.getRiskLevel()));
        return response;
    }

    private ClientReportAssetSummaryResponse toAsset(ClientReportAssetSummary source) {
        ClientReportAssetSummaryResponse response = new ClientReportAssetSummaryResponse();
        if (source == null) {
            return response;
        }
        response.setOpeningAsset(source.getOpeningAsset());
        response.setClosingAsset(source.getClosingAsset());
        response.setAvailableAmount(source.getAvailableAmount());
        response.setInvestedAmount(source.getInvestedAmount());
        response.setPeriodIncome(source.getPeriodIncome());
        response.setCumulativeIncome(source.getCumulativeIncome());
        response.setPeriodReturn(source.getPeriodReturn());
        response.setCumulativeReturn(source.getCumulativeReturn());
        response.setBenchmarkReturn(source.getBenchmarkReturn());
        response.setNetCashFlow(source.getNetCashFlow());
        return response;
    }

    private ClientReportPositionResponse toPosition(ClientReportPosition source) {
        ClientReportPositionResponse response = new ClientReportPositionResponse();
        response.setProductId(source.getProductId());
        response.setProductName(source.getProductNameSnapshot());
        response.setOpeningMarketValue(source.getOpeningMarketValue());
        response.setClosingMarketValue(source.getClosingMarketValue());
        response.setHoldingRatio(source.getHoldingRatio());
        response.setPeriodIncome(source.getPeriodIncome());
        response.setIncomeContribution(source.getIncomeContribution());
        response.setBuyAmount(source.getBuyAmount());
        response.setRedeemAmount(source.getRedeemAmount());
        return response;
    }

    private ClientReportAllocationResponse toAllocation(ClientReportAssetAllocation source) {
        ClientReportAllocationResponse response = new ClientReportAllocationResponse();
        response.setAllocationDate(source.getAllocationDate());
        response.setSnapshotType(source.getSnapshotType());
        response.setSnapshotTypeLabel(ClientLabelSupport.snapshotTypeLabel(source.getSnapshotType()));
        response.setAssetType(source.getAssetType());
        response.setAssetTypeLabel(ClientLabelSupport.assetTypeLabel(source.getAssetType()));
        response.setAssetRatio(source.getAssetRatio());
        response.setAssetValue(source.getAssetValue());
        return response;
    }

    private ClientReportRiskMetricResponse toRisk(ClientReportRiskMetric source) {
        ClientReportRiskMetricResponse response = new ClientReportRiskMetricResponse();
        if (source == null) {
            response.setRiskLevel("UNKNOWN");
            response.setRiskLevelLabel("未评定");
            response.setRiskChange("没有该期风险快照。");
            return response;
        }
        response.setAnnualVolatility(source.getAnnualVolatility());
        response.setMaxDrawdown(source.getMaxDrawdown());
        response.setSharpeRatio(source.getSharpeRatio());
        response.setConcentration(source.getConcentration());
        response.setRiskLevel(source.getRiskLevel());
        response.setRiskLevelLabel(ClientLabelSupport.riskLevelLabel(source.getRiskLevel()));
        response.setRiskChange(source.getRiskChange());
        return response;
    }

    private ClientReportFeeResponse toFee(ClientReportFeeSummary source) {
        ClientReportFeeResponse response = new ClientReportFeeResponse();
        response.setFeeType(source.getFeeType());
        response.setFeeTypeLabel(ClientLabelSupport.feeTypeLabel(source.getFeeType()));
        response.setFeeAmount(source.getFeeAmount());
        return response;
    }

    private ClientReportTradeResponse toTrade(ClientReportTradeSummary source) {
        ClientReportTradeResponse response = new ClientReportTradeResponse();
        response.setTradeType(source.getTradeType());
        response.setTradeTypeLabel(ClientLabelSupport.tradeTypeLabel(source.getTradeType()));
        response.setTradeCount(source.getTradeCount());
        response.setTotalAmount(source.getTotalAmount());
        response.setConfirmedAmount(source.getConfirmedAmount());
        response.setFailedCount(source.getFailedCount());
        return response;
    }

    private ClientReportCurveResponse toCurve(ClientReportCurve source) {
        ClientReportCurveResponse response = new ClientReportCurveResponse();
        response.setDate(source.getCurveDate());
        response.setAssetValue(source.getAssetValue());
        response.setCumulativeIncome(source.getCumulativeIncome());
        response.setBenchmarkReturn(source.getBenchmarkReturn());
        response.setPeriodIncome(source.getPeriodIncome());
        return response;
    }

    private String buildAdvisorSummary(ClientReportDetailResponse report) {
        return "报告期间 "+report.getPeriodStart()+" 至 "+report.getPeriodEnd()+"，共 "
            +report.getCurves().size()+" 条资产快照，"
            +report.getTrades().stream().mapToInt(ClientReportTradeResponse::getTradeCount).sum()+" 笔委托。"
            +"费用合计 "+report.getFees().stream().map(ClientReportFeeResponse::getFeeAmount)
              .reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2,RoundingMode.HALF_UP)+" 元。";
    }

    private List<String> rebalanceRecords(ClientInvestmentReport report) {
        List<TradeOrder> orders = tradeOrderMapper.selectList(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getWealthAccountId, report.getAccountId())
                .in(TradeOrder::getOrderType, "REBALANCE", "ACCOUNT_REBALANCE", "ERROR_RETRY")
                .ge(TradeOrder::getSubmittedAt,report.getPeriodStart().atStartOfDay()).lt(TradeOrder::getSubmittedAt,report.getPeriodEnd().plusDays(1).atStartOfDay())
                .orderByDesc(TradeOrder::getSubmittedAt));
        if (orders.isEmpty()) {
            return List.of("本期未查到调仓委托记录。");
        }
        return orders.stream()
                .map(item -> ClientLabelSupport.tradeTypeLabel(item.getOrderType()) + "：" + item.getOrderNo() + " 已纳入本期交易摘要。")
                .toList();
    }

    private ClientReportAssetSummary assetSummary(Long reportId) {
        return assetSummaryMapper.selectOne(new LambdaQueryWrapper<ClientReportAssetSummary>()
                .eq(ClientReportAssetSummary::getReportId, reportId)
                .last("LIMIT 1"));
    }

    private ClientReportRiskMetric riskMetric(Long reportId) {
        return riskMetricMapper.selectOne(new LambdaQueryWrapper<ClientReportRiskMetric>()
                .eq(ClientReportRiskMetric::getReportId, reportId)
                .last("LIMIT 1"));
    }

    private boolean reportContainsProduct(Long reportId, Long productId) {
        return positionMapper.selectCount(new LambdaQueryWrapper<ClientReportPosition>()
                .eq(ClientReportPosition::getReportId, reportId)
                .eq(ClientReportPosition::getProductId, productId)) > 0;
    }

    private WealthAccountAsset nearestAsset(Long accountId, LocalDate date) {
        return assetMapper.selectOne(new LambdaQueryWrapper<WealthAccountAsset>()
                .eq(WealthAccountAsset::getAccountId, accountId)
                .le(WealthAccountAsset::getAssetDate, date)
                .orderByDesc(WealthAccountAsset::getAssetDate)
                .last("LIMIT 1"));
    }

    private String periodCode(String reportType, LocalDate periodStart) {
        if ("QUARTERLY".equals(reportType)) {
            return periodStart.getYear() + "Q" + ((periodStart.getMonthValue() - 1) / 3 + 1);
        }
        return periodStart.format(DateTimeFormatter.ofPattern("yyyyMM"));
    }

    private String reportTitle(String reportType, LocalDate periodStart) {
        if ("QUARTERLY".equals(reportType)) {
            return ClientLabelSupport.reportPeriodLabel(reportType, periodCode(reportType, periodStart), periodStart) + "投资报告";
        }
        return periodStart.getYear() + "年" + periodStart.getMonthValue() + "月投资月报";
    }
}
