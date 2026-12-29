package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class TradeChannelTest {
    final LocalDate friday=LocalDate.of(2026,12,11);
    final List<TradeCalendar.Day> dates=friday.datesUntil(friday.plusDays(8))
            .map(d->new TradeCalendar.Day(d,d.getDayOfWeek().getValue()<=5,"周末")).toList();
    final LocalTime cutoff=LocalTime.of(15,0);
    @Test void oneSecondBefore() {
        var p=TradeCalendar.plan(friday.atTime(14,59,59),cutoff,1,dates);
        assertEquals(friday,p.tradeDate());assertEquals(friday.plusDays(3),p.confirmDate());
    }
    @Test void exactCutoffAndWeekend() {
        for(var at:List.of(friday.atTime(cutoff),friday.atTime(18,0),friday.plusDays(1).atTime(10,0))) {
            var p=TradeCalendar.plan(at,cutoff,3,dates.subList(at.getDayOfMonth()-11,dates.size()));
            assertEquals(friday.plusDays(3),p.tradeDate());assertEquals(friday.plusDays(6),p.confirmDate());
        }
    }
    @Test void calendarGapsCannotBeSkipped() {
        var gap=List.of(dates.get(0),dates.get(3));
        assertThrows(BusinessException.class,()->TradeCalendar.plan(friday.atTime(cutoff),cutoff,1,gap));
        assertNull(TradeCalendar.plan(friday.atTime(9,0),cutoff,1,gap).confirmDate());
        assertEquals(friday,TradeCalendar.plan(friday.atTime(9,0),cutoff,0,gap).confirmDate());
    }
    @Test void rolloverChangesHoldingBand() {
        var lots=List.of(new FundCharges.Lot(1L,friday.minusDays(27),BigDecimal.TEN));
        var bands=new TreeMap<>(Map.of(0,new BigDecimal("0.015"),30,BigDecimal.ZERO));
        var day=TradeCalendar.plan(friday.atTime(cutoff),cutoff,1,dates).tradeDate();
        assertEquals(0,FundCharges.split(lots,bands,day,BigDecimal.TEN).get(0).rate().signum());
        assertEquals(1,FundCharges.split(lots,bands,friday,BigDecimal.TEN).get(0).rate().signum());
    }
    final ChannelReport.Target item=new ChannelReport.Target(1,"ST1","000001","SELL",BigDecimal.TEN,BigDecimal.TEN);
    ChannelReport report(String delivery,BigDecimal units,String outcome,String reason) {
        return new ChannelReport("CH-1","TO1","WA1",friday,friday.plusDays(3),List.of(new ChannelReport.Leg(delivery,"000001","SELL",outcome,
                units,units,BigDecimal.ONE,reason))).normalized();
    }
    @Test void sourceAndQuantityMustMatch() {
        assertThrows(BusinessException.class,()->report("ST2",BigDecimal.TEN,"SUCCESS",null).bind(1,List.of(item)));
        assertThrows(BusinessException.class,()->report("ST1",BigDecimal.TEN,"PARTIAL_SUCCESS","限额").bind(1,List.of(item)));
        assertThrows(BusinessException.class,()->report("ST1",BigDecimal.ONE,"FAILED","拒绝"));
        assertThrows(BusinessException.class,()->report("ST1",BigDecimal.ONE,"PARTIAL_SUCCESS",null));
    }
    @Test void confirmationMayDifferFromTradeAndForecast() {
        var original=report("ST1",BigDecimal.TEN,"SUCCESS",null);
        assertThrows(BusinessException.class,()->new ChannelReport("CH-1","TO1","WA1",friday,null,original.items()).normalized());
        assertThrows(BusinessException.class,()->new ChannelReport("CH-1","TO1","WA1",friday,friday.minusDays(1),original.items()).normalized());
        assertEquals(friday.plusDays(3),original.bind(1,List.of(item)).getActualConfirmDate());
    }
    @Test void equivalentAmountsAndOrdering() {
        var a=report("ST1",BigDecimal.TEN,"SUCCESS",null);
        var b=report("ST1",new BigDecimal("10.00"),"SUCCESS","");
        assertEquals(a,b);assertEquals("SUCCESS",a.bind(1,List.of(item)).getResult());
        assertEquals("PARTIAL_SUCCESS",report("ST1",BigDecimal.ONE,"PARTIAL_SUCCESS","限额").bind(1,List.of(item)).getResult());
    }
}
