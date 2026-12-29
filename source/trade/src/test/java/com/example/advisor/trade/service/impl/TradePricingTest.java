package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.entity.PortfolioProductRule;
import com.example.advisor.trade.dto.SettlementConfirmItemRequest;
import com.example.advisor.trade.entity.TradeOrderItem;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class TradePricingTest {
    private final LocalDate day=LocalDate.of(2026,12,14);
    private final ExecutionPricing.Price price=new ExecutionPricing.Price(day,new BigDecimal("1.027"));
    private final SettlementConfirmItemRequest row=new SettlementConfirmItemRequest();
    private final TradeOrderItem item=new TradeOrderItem();
    TradePricingTest() {
        row.setResult("SUCCESS"); item.setAmount(new BigDecimal("100"));item.setShareAmount(new BigDecimal("100"));
    }
    @Test void oldestUnitsConsumedFirstAndRemainderIsNotInvented() {
        var lots=java.util.List.of(new FundCharges.Lot(1,day.minusDays(60),new BigDecimal("40")),
                new FundCharges.Lot(2,day.minusDays(2),new BigDecimal("80")));
        var bands=new java.util.TreeMap<Integer,BigDecimal>(); bands.put(0,new BigDecimal("0.015"));bands.put(30,BigDecimal.ZERO);
        var splits=FundCharges.split(lots,bands,day,new BigDecimal("100"));
        assertEquals(BigDecimal.ZERO,splits.get(0).rate());assertEquals(new BigDecimal("60"),splits.get(1).units());
        assertThrows(BusinessException.class,()->FundCharges.split(lots,bands,day,new BigDecimal("121")));
    }
    @Test void annualRateNeverBecomesAnOrderFee() {
        var rule=new PortfolioProductRule();rule.setAdvisoryFeeRate(new BigDecimal("0.003"));rule.setFeeRule("年投顾服务费 0.30%");
        assertEquals(BigDecimal.ZERO,TradeFeeRates.rate(rule,"BUY"));
        assertEquals(BigDecimal.ZERO,TradeFeeRates.rate(rule,"SELL"));
        rule.setFeeRule("申购 0.10%，赎回 0.15%，年投顾服务费 0.30%。");
        assertEquals(0,new BigDecimal("0.001").compareTo(TradeFeeRates.rate(rule,"BUY")));
        assertEquals(0,new BigDecimal("0.0015").compareTo(TradeFeeRates.rate(rule,"SELL")));
        rule.setBuyFeeRate(BigDecimal.ZERO); assertEquals(BigDecimal.ZERO,TradeFeeRates.rate(rule,"BUY"));
        rule.setRedeemFeeRate(BigDecimal.TEN); assertThrows(BusinessException.class,()->TradeFeeRates.rate(rule,"SELL"));
    }
    @Test void bothWeightFormatsAgree() {
        assertEquals(0,ClientTradeServiceImpl.normalizedWeight(new BigDecimal("0.60"))
                .compareTo(ClientTradeServiceImpl.normalizedWeight(new BigDecimal("60"))));
    }
    @Test void leapYearAndPrecision() {
        assertEquals(0,new BigDecimal("0.3").compareTo(AdviceBillingService.amount(new BigDecimal("36600"),new BigDecimal("0.003"),LocalDate.of(2024,2,29))));
        assertEquals(new BigDecimal("0.000008219178"),AdviceBillingService.amount(BigDecimal.ONE,new BigDecimal("0.003"),day));
    }
    @Test void buyFixesMoney() {
        price.calculate(row,item,true,400);assertEquals(new BigDecimal("97.370983"),row.getConfirmedShare());
        row.setConfirmedShare(new BigDecimal("100"));assertThrows(BusinessException.class,()->price.calculate(row,item,true,400));
    }
    @Test void saleFixesUnits() {
        price.calculate(row,item,false,400);assertEquals(new BigDecimal("102.70"),row.getConfirmedAmount());
        row.setResult("PARTIAL_SUCCESS");row.setConfirmedAmount(null);row.setConfirmedShare(new BigDecimal("99"));
        price.calculate(row,item,false,400);assertEquals(new BigDecimal("101.67"),row.getConfirmedAmount());
    }
    @Test void missingAndChangedNavBlockPosting() {
        assertThrows(BusinessException.class,()->new ExecutionPricing.Price(day,null).calculate(row,item,true,400));
        row.setTradeDate(day.minusDays(1));assertThrows(BusinessException.class,()->price.calculate(row,item,true,400));
        row.setTradeDate(day);row.setExecutionNav(BigDecimal.ONE);assertThrows(BusinessException.class,()->price.calculate(row,item,true,400));
    }
}
