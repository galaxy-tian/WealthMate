package com.example.advisor.portfolio.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.dto.PortfolioHoldingItemRequest;
import com.example.advisor.portfolio.dto.PortfolioHoldingResponse;
import com.example.advisor.portfolio.dto.PortfolioProductUpdateRequest;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.unified.flow.FlowBook;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * One signal, one strategy, one successful backtest and one product. A different
 * investment must go through a new signal so the old decision remains traceable.
 */
@Component
@RequiredArgsConstructor
public class HandoffProductIntegrity {
    private static final String NEW_SIGNAL = "研究交接产品的策略、风险和投资配置已锁定，请提交新版配权并重新回测";
    private final JdbcTemplate db;

    private static void require(boolean ok) {
        if (!ok) throw new BusinessException(409, NEW_SIGNAL);
    }

    /** Only amend descriptive fields. Never refresh investment terms from another strategy. */
    public void amendCopy(PortfolioProduct product, PortfolioProductUpdateRequest request) {
        require(Objects.equals(product.getStrategyId(), request.getStrategyId())
                && product.getProductCode().equals(request.getProductCode().trim())
                && product.getRiskLevel().equalsIgnoreCase(request.getRiskLevel().trim())
                && (request.getProductType() == null || Objects.equals(product.getProductType(), request.getProductType()))
                && (request.getInvestPeriod() == null || Objects.equals(product.getInvestPeriod(), request.getInvestPeriod()))
                && (request.getInvestmentHorizon() == null || Objects.equals(product.getInvestmentHorizon(), request.getInvestmentHorizon()))
                && (request.getMinHoldingDays() == null || Objects.equals(product.getMinHoldingDays(), request.getMinHoldingDays()))
                && (request.getTargetReturn() == null || equal(product.getTargetReturn(), request.getTargetReturn())));
        if (request.getFormMetadata()!=null && request.getFormMetadata().has("rebalanceFrequency"))
            require("NONE".equals(request.getFormMetadata().path("rebalanceFrequency").asText()));
        product.setProductName(request.getProductName().trim());
        if (request.getProductTags()!=null) product.setProductTags(request.getProductTags().trim());
        if (request.getProductSummary()!=null) product.setProductSummary(request.getProductSummary().trim());
        if (request.getDescription()!=null) product.setDescription(request.getDescription().trim());
    }

    public void checkFormHoldings(List<PortfolioHoldingResponse> current, List<PortfolioHoldingItemRequest> requested) {
        var expected = new HashMap<Long, PortfolioHoldingResponse>();
        current.forEach(h -> expected.put(h.getFundId(), h));
        for (var item : requested) {
            var saved = expected.remove(item.getFundId());
            require(saved != null && equal(saved.getTargetWeight(), item.getTargetWeight())
                    && (item.getMinWeight()==null || equal(saved.getMinWeight(), item.getMinWeight()))
                    && (item.getMaxWeight()==null || equal(saved.getMaxWeight(), item.getMaxWeight())));
        }
        require(expected.isEmpty());
    }

    private static boolean equal(BigDecimal left, BigDecimal right) {
        return left!=null && right!=null && left.compareTo(right)==0;
    }

    private record Link(String digest, long strategy, long backtest) {}

    /** Recheck both persisted targets and the original signal before approval and listing. */
    public void verify(Long productId) {
        var links=db.query("SELECT digest,strategy_id,backtest_id FROM ua_handoff WHERE product_id=?",
                (r,n) -> new Link(r.getString(1), r.getLong(2), r.getLong(3)), productId);
        if (links.isEmpty()) return;
        var link=links.get(0);
        var book=new FlowBook(db);
        FlowBook.Signal signal;
        try {
            var packet=book.verify(book.read(link.digest(), FlowBook.SIGNAL, false), FlowBook.SIGNAL);
            require(link.digest().equals(packet.digest()));
            signal=packet.body().signal();
        } catch (FlowBook.Invalid e) {
            throw new BusinessException(409, "交接配权复核失败，" + e.getMessage());
        }

        var universe=book.universe();
        var funds=new HashMap<String,BigDecimal>();
        var assets=new HashMap<String,BigDecimal>();
        int risk=1;
        for (var grade : signal.grades()) {
            var fund=universe.get(grade.code());
            require(fund!=null);
            risk=Math.max(risk, fund.risk());
            var weight=BigDecimal.valueOf(grade.ppm(), 6);
            funds.put(Long.toString(fund.id()), weight);
            assets.merge(fund.asset(), weight, BigDecimal::add);
        }
        require(risk<=5);
        var riskName=List.of("LOW","MEDIUM_LOW","MEDIUM","MEDIUM_HIGH","HIGH").get(risk-1);
        // Holding/asset writes on either side are also blocked by the handoff link.
        var match=db.queryForList("""
                SELECT p.id FROM portfolio_product p
                JOIN strategy s ON s.id=p.strategy_id AND s.version=p.strategy_version
                JOIN strategy_backtest b ON b.strategy_id=s.id AND b.strategy_version=s.version
                JOIN strategy_backtest_result r ON r.backtest_id=b.id
                WHERE p.id=? AND p.version=1 AND s.id=? AND s.version=1 AND b.id=?
                  AND s.status='ACTIVE' AND b.status='SUCCESS' AND r.nav_count>=30
                  AND p.risk_level=? AND s.risk_level=p.risk_level AND p.product_type='FOF_PRODUCT'
                  AND b.start_date=? AND b.end_date=? FOR UPDATE
                """, Long.class, productId, link.strategy(), link.backtest(), riskName, signal.start(), signal.end());
        if (match.size()!=1) throw new BusinessException(409, "产品、已启用策略与成功回测的版本或区间不匹配，请复核后重新提交");
        checkTargets(funds,"SELECT fund_id,target_weight FROM portfolio_holding WHERE product_id=?",productId);
        checkTargets(funds,"SELECT fund_id,target_weight FROM strategy_holding WHERE strategy_id=?",link.strategy());
        checkTargets(funds,"SELECT fund_id,target_weight FROM strategy_backtest_holding WHERE backtest_id=? AND snapshot_date=?",link.backtest(),signal.end());
        checkTargets(assets,"SELECT asset_type,target_ratio FROM portfolio_product_asset_allocation WHERE product_id=?",productId);
        checkTargets(assets,"SELECT asset_type,target_ratio FROM strategy_asset_allocation WHERE strategy_id=?",link.strategy());
        checkTargets(assets,"SELECT asset_type,target_ratio FROM strategy_backtest_asset_snapshot WHERE backtest_id=? AND snapshot_date=?",link.backtest(),signal.end());
    }

    private void checkTargets(Map<String,BigDecimal> targets, String query, Object... args) {
        var pending=new HashMap<>(targets);
        db.query(query, row -> {
            require(equal(pending.remove(row.getString(1)), row.getBigDecimal(2)));
        }, args);
        require(pending.isEmpty());
    }
}
