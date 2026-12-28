package com.example.advisor.strategy.controller;

import com.example.advisor.auth.service.impl.WorkspaceAccess.Actor;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.portfolio.dto.*;
import com.example.advisor.portfolio.service.PortfolioProductService;
import com.example.advisor.portfolio.service.PortfolioProductRuleService;
import com.example.advisor.portfolio.service.ProductApprovalService;
import com.example.advisor.portfolio.service.ProductDisclosureService;
import com.example.advisor.strategy.dto.*;
import com.example.advisor.strategy.service.StrategyBacktestService;
import com.example.advisor.strategy.service.StrategyService;
import com.unified.flow.FlowBook;
import com.unified.flow.LanLink;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import jakarta.annotation.PreDestroy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static com.unified.flow.FlowBook.*;

/** Operations must accept, test and submit separately; only the existing approval workflow may list a product. */
@RestController
@ConditionalOnProperty(name="advisor.unified", havingValue="true")
@RequestMapping("/api/operation/handoff")
public class StrategyHandoffController {
    private final LanLink lan;
    private final com.example.advisor.trade.service.impl.TradeCalendar calendar;
    @EventListener(ApplicationReadyEvent.class) public void openLink(){lan.start();}
    @PreDestroy public void closeLink(){lan.close();}
    private final JdbcTemplate db;
    private final FlowBook book;
    private final StrategyService strategies;
    private final StrategyBacktestService tests;
    private final PortfolioProductService products;
    private final PortfolioProductRuleService rules;
    private final ProductApprovalService approvals;
    private final ProductDisclosureService disclosures;
    public StrategyHandoffController(com.example.advisor.trade.service.impl.TradeCalendar calendar,PlatformTransactionManager manager, JdbcTemplate db, StrategyService strategies, StrategyBacktestService tests,
            PortfolioProductService products, PortfolioProductRuleService rules, ProductApprovalService approvals, ProductDisclosureService disclosures) {
        this.calendar=calendar;this.disclosures=disclosures;
        this.db=db; this.book=new FlowBook(db); lan=new LanLink("trade",db,manager); this.strategies=strategies; this.tests=tests;
        this.products=products; this.rules=rules; this.approvals=approvals;
    }
    @ExceptionHandler(Invalid.class)
    public ResponseEntity<?> invalid(Invalid e) { return ResponseEntity.badRequest().body(ApiResponse.fail(400,e.getMessage())); }
    @PostMapping("/sync")
    public ApiResponse<?> sync(@RequestAttribute("operator") Actor actor){return ApiResponse.ok(lan.refresh(actor.id()));}
    @GetMapping
    public ApiResponse<?> inbox() {
        return ApiResponse.ok(Map.of("signals",book.inbox(SIGNAL),"funds",book.universe(),
                "lan",lan.status(0L),"feedback",lan.feedback()));
    }
    @PostMapping("/import") @Transactional
    public ApiResponse<?> receive(@RequestBody Upload upload, @RequestAttribute("operator") Actor actor) {
        return ApiResponse.ok(book.receive(upload,SIGNAL,actor.id()));
    }
    public record Product(String name) {}
    private record State(Packet packet, Long strategy, Long test, Long product) {}
    private State lock(String id) {
        var packet=book.read(id,SIGNAL,true);
        return db.queryForObject("SELECT strategy_id,backtest_id,product_id FROM ua_handoff WHERE digest=? FOR UPDATE",
                (r,n)->new State(packet,r.getObject(1,Long.class),r.getObject(2,Long.class),r.getObject(3,Long.class)),id);
    }
    private record Model(List<StrategyHoldingItemRequest> holdings,List<StrategyAssetAllocationRequest> allocations,String risk) {}
    private Model model(Packet packet) {
        var signal=book.verify(packet,SIGNAL).body().signal();
        var funds=book.universe();
        List<StrategyHoldingItemRequest> holdings=new ArrayList<>();
        Map<String,BigDecimal> assets=new TreeMap<>();
        int risk=1;
        for (var grade:signal.grades()) {
            var f=funds.get(grade.code());
            BigDecimal weight=BigDecimal.valueOf(grade.ppm(),6);
            assets.merge(f.asset(),weight,BigDecimal::add);
            risk=Math.max(risk,f.risk());
            var h=new StrategyHoldingItemRequest();
            h.setFundId(f.id()); h.setTargetWeight(weight); h.setSortNo(holdings.size()+1);
            h.setUpperLimit(new BigDecimal("0.30")); h.setLowerLimit(BigDecimal.ZERO);
            h.setFactorScore(BigDecimal.valueOf(grade.score()));
            h.setSelectionReason(signal.factor().name()+" · "+signal.asOf()+" · 原值 "+grade.value()+" · 组内评分 "+grade.score());
            holdings.add(h);
        }
        List<StrategyAssetAllocationRequest> allocations=new ArrayList<>();
        assets.forEach((asset,weight)->{
            var a=new StrategyAssetAllocationRequest(); a.setAssetType(asset); a.setTargetRatio(weight);
            a.setSortNo(allocations.size()+1); a.setLowerLimit(BigDecimal.ZERO); a.setUpperLimit(BigDecimal.ONE);
            allocations.add(a);
        });
        check(risk<=5,"成分基金风险等级异常");
        return new Model(holdings,allocations,List.of("LOW","MEDIUM_LOW","MEDIUM","MEDIUM_HIGH","HIGH").get(risk-1));
    }
    @PostMapping("/{id}/draft") @Transactional
    public ApiResponse<?> draft(@PathVariable("id") String id, @RequestAttribute("operator") Actor actor) {
        var state=lock(id);
        if(state.strategy!=null) return ApiResponse.ok(state.strategy);
        var body=state.packet.body(); var signal=body.signal(); var model=model(state.packet);
        var s=new StrategyCreateRequest();
        s.setStrategyCode("RF-"+id.substring(0,20)); s.setStrategyName(body.basket().name()+" · FOF");
        s.setStrategyType("FOF"); s.setRiskLevel(model.risk); s.setStatus("DRAFT");
        s.setCreatorId(actor.id()); s.setCreatorName(actor.name()); s.setInvestmentHorizon("3年以上");
        s.setApplicableCustomer(switch(model.risk) {
            case "HIGH" -> "进取型（C5）";
            case "MEDIUM_HIGH" -> "成长型（C4）及以上";
            case "MEDIUM" -> "平衡型（C3）及以上";
            case "MEDIUM_LOW" -> "稳健型（C2）及以上";
            default -> "保守型（C1）及以上";
        });
        s.setInvestmentObjective("依据组内因子评分调整研究组合权重，分散单只基金风险。");
        s.setDescription("研究交接 "+id+" · "+signal.factor().name()+" v"+signal.factor().version()+" · "+signal.asOf());
        s.setHoldings(model.holdings);
        if(model.allocations.size()>=2) s.setAssetAllocations(model.allocations);
        long strategy=strategies.createStrategy(s);
        db.update("UPDATE ua_handoff SET strategy_id=?,strategy_by=?,strategy_at=NOW() WHERE digest=?",strategy,actor.id(),id);
        return ApiResponse.ok(strategy);
    }
    // Manual edits cannot silently carry an old signal or an old backtest into approval.
    private Model requireMatchingStrategy(State state) {
        check(state.strategy!=null,"请先生成策略草稿");
        var model=model(state.packet);
        String msg="策略版本、配置或成分已变化，请按当前策略重新回测并走常规产品流程";
        var strategies=db.queryForList("SELECT id FROM strategy WHERE id=? AND version=1 AND status IN ('DRAFT','ACTIVE') AND risk_level=? FOR UPDATE",Long.class,state.strategy,model.risk);
        check(strategies.size()==1,msg);
        var rows=db.queryForList("SELECT fund_id,target_weight,factor_score FROM strategy_holding WHERE strategy_id=? ORDER BY sort_no,id FOR UPDATE",state.strategy);
        check(rows.size()==model.holdings.size(),msg);
        for (int i=0;i<rows.size();i++) {
            var row=rows.get(i); var h=model.holdings.get(i);
            check(h.getFundId().equals(row.get("fund_id")) && h.getTargetWeight().compareTo((BigDecimal)row.get("target_weight"))==0
                    && row.get("factor_score")!=null && h.getFactorScore().compareTo((BigDecimal)row.get("factor_score"))==0,msg);
        }
        if (model.allocations.size()>=2) {
            var allocations=db.queryForList("SELECT asset_type,target_ratio FROM strategy_asset_allocation WHERE strategy_id=? ORDER BY sort_no,id FOR UPDATE",state.strategy);
            check(allocations.size()==model.allocations.size(),msg);
            for(int i=0;i<allocations.size();i++) {
                var a=model.allocations.get(i);var row=allocations.get(i);
                check(a.getAssetType().equals(row.get("asset_type")) && a.getTargetRatio().compareTo((BigDecimal)row.get("target_ratio"))==0,msg);
            }
        }
        return model;
    }
    @PostMapping("/{id}/backtest") @Transactional
    public ApiResponse<?> backtest(@PathVariable("id") String id, @RequestAttribute("operator") Actor actor) {
        var state=lock(id);
        if(state.test!=null) return ApiResponse.ok(state.test);
        var model=requireMatchingStrategy(state);
        var signal=state.packet.body().signal();
        var b=new StrategyBacktestCreateRequest();
        b.setStrategyId(state.strategy); b.setStartDate(LocalDate.parse(signal.start())); b.setEndDate(LocalDate.parse(signal.end()));
        b.setBacktestName(state.packet.body().basket().name()+" · 观察期回测"); b.setInitialAmount(new BigDecimal("1000000"));
        b.setEnableRebalance(false); b.setRebalanceCycle("NONE"); b.setBenchmarkType("NONE"); b.setMissingNavMethod("SKIP_DATE");
        b.setBuyFeeRate(BigDecimal.ZERO); b.setSellFeeRate(BigDecimal.ZERO); b.setSlippageRate(BigDecimal.ZERO); b.setRiskFreeRate(BigDecimal.ZERO);
        b.setDescription("按观测日之后的共同单位净值计算，买入持有，未计费、未复权，不代表实际账户收益。来源 "+id);
        b.setExecuteNow(true); b.setMinFundCount(model.holdings.size());
        var result=tests.createBacktest(state.strategy,b);
        check("SUCCESS".equals(result.getStatus()),"回测未成功，不可提交产品");
        db.update("UPDATE ua_handoff SET backtest_id=?,backtest_by=?,backtest_at=NOW() WHERE digest=?",result.getBacktestId(),actor.id(),id);
        return ApiResponse.ok(result.getBacktestId());
    }
    @PostMapping("/{id}/product") @Transactional
    public ApiResponse<?> product(@PathVariable("id") String id,@RequestBody Product request,@RequestAttribute("operator") Actor actor) {
        var state=lock(id);
        if(state.product!=null) return ApiResponse.ok(state.product);
        checkName(request.name);
        check(state.test!=null,"请先完成本次交接的回测");
        var model=requireMatchingStrategy(state);
        check(model.allocations.size()>=2,"产品风控要求至少两类资产，请调整研究组合并重新提交");
        var signal=state.packet.body().signal();
        var ok=db.queryForList("""
                SELECT b.id FROM strategy_backtest b JOIN strategy_backtest_result r ON r.backtest_id=b.id
                WHERE b.id=? AND b.strategy_id=? AND b.strategy_version=1 AND b.status='SUCCESS'
                AND b.start_date=? AND b.end_date=? AND r.nav_count>=30 FOR UPDATE
                """,Long.class,state.test,state.strategy,signal.start(),signal.end());
        check(!ok.isEmpty(),"未找到匹配的成功回测");
        var status=new StrategyStatusUpdateRequest(); status.setStatus("ACTIVE");
        strategies.updateStatus(state.strategy,status);
        var p=new PortfolioProductCreateRequest(); p.setProductName(request.name); p.setProductCode("PF-"+id.substring(0,20));
        p.setCreatorName(actor.name()); p.setRiskLevel(model.risk); p.setCurrentScale(BigDecimal.ZERO); p.setMinHoldingDays(0);
        p.setProductTags("因子选基,FOF"); p.setProductSummary("按组内因子评分配置多类基金，单只基金目标权重不超过30%。");
        p.setDescription("基于"+signal.factor().name()+"的基金组合，风险等级不低于最高成分风险，不保本。历史回测不代表未来收益。");
        long product=products.createHandoffProduct(state.strategy,p);
        db.update("UPDATE portfolio_product SET creator_id=? WHERE id=?",actor.id(),product);
        var rule=new PortfolioProductRuleRequest();
        rule.setMinBuyAmount(BigDecimal.valueOf(100)); rule.setMinAppendAmount(BigDecimal.valueOf(50));
        rule.setMinRedeemAmount(BigDecimal.TEN); rule.setLockPeriodDays(0); rule.setStatus("ACTIVE");
        rule.setFeeRule("申购 0.10%，赎回 0.15%，年投顾服务费 0.30%。"); rule.setRedeemRule("支持部分及全部赎回，以确认记录为准。");
        rules.createRule(product,rule);
        db.update("""
                UPDATE portfolio_product_rule SET min_additional_amount=50,min_redeem_share=1,buy_fee_rate=0.001,
                redeem_fee_rate=0.0015,advisory_fee_rate=0.003,management_fee_rate=0,settlement_days=2,
                buy_confirm_days=1,redeem_confirm_days=3 WHERE product_id=?
                """,product);
        // A new paper portfolio starts with one simulated unit. Never import backtest performance as client NAV.
        var businessDay=calendar.instructionTime().toLocalDate();
        db.update("INSERT INTO trade_fee_policy(product_id,cycle_months,effective_from,annual_rate) SELECT product_id,1,?,advisory_fee_rate FROM portfolio_product_rule WHERE product_id=?",businessDay,product);
        if (!"system".equals(System.getProperty("wealthmate.trade.date","system"))) {
            db.update("INSERT INTO product_performance(product_id,performance_date,nav) VALUES (?, ?, 1.000000)",product,businessDay);
        }
        // A disclosure is prepared for review, not published by acceptance or listing.
        var notice=new ProductDisclosureRequest();
        notice.setDisclosureType("RISK_NOTICE"); notice.setStatus("DRAFT");
        notice.setTitle(request.name+" · 策略与风险说明");
        notice.setContent(p.getDescription()+" 本组合包含 "+model.holdings.size()+" 只基金，单只目标权重上限 30%。"
                +"因子观测日为 "+signal.asOf()+"，回测按历史单位净值计算，未复权、未扣费，不是产品成立以来业绩。"
                +rule.getFeeRule()+" 组合存在市场、流动性及模型失效风险，实际交易以确认结果为准。");
        long noticeId=disclosures.createDisclosure(product,notice);
        db.update("UPDATE portfolio_product_disclosure SET disclosure_no=?,creator_name=?,risk_level=?,summary=?,publish_time=NULL WHERE id=?",
                "RF-"+id.substring(0,20),actor.name(),model.risk,p.getProductSummary(),noticeId);
        var submit=new ProductApprovalSubmitRequest(); submit.setProductId(product);
        submit.setOpinion("来源 "+id+"，回测 #"+state.test+"。请复核成分集中度、风险等级和交易费率。");
        db.update("UPDATE ua_handoff SET product_id=?,submitted_by=?,submitted_at=NOW() WHERE digest=?",product,actor.id(),id);
        approvals.submitApproval(submit);
        return ApiResponse.ok(product);
    }
}
