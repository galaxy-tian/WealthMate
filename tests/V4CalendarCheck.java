package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import java.time.*;
import java.util.*;

public final class V4CalendarCheck {
    public static void main(String[] args) {
        var days = new ArrayList<TradeCalendar.Day>();
        var date = LocalDate.of(2026,12,17);
        // 测试日历，周一设置为额外休市日。
        for(int i=0;i<10;i++) {
            var day=date.plusDays(i);
            days.add(new TradeCalendar.Day(day,day.getDayOfWeek().getValue()<=5 && i!=4,"验收"));
        }
        var cutoff=LocalTime.of(15,0);
        var a=TradeCalendar.plan(date.atTime(14,59),cutoff,1,days);
        assert date.equals(a.tradeDate()) && date.plusDays(1).equals(a.confirmDate());
        var b=TradeCalendar.plan(date.atTime(15,0),cutoff,1,days);
        assert date.plusDays(1).equals(b.tradeDate()) && date.plusDays(5).equals(b.confirmDate());
        var c=TradeCalendar.plan(date.plusDays(2).atTime(10,0),cutoff,0,days.subList(2,10));
        assert date.plusDays(5).equals(c.tradeDate()) && c.tradeDate().equals(c.confirmDate());
        try {
            TradeCalendar.plan(date.atTime(11,0),cutoff,1,days.subList(1,10));
            throw new AssertionError("缺日期应报错");
        }catch(BusinessException expected) { assert expected.getMessage().contains("日历"); }
        System.setProperty("wealthmate.trade.date","2026-12-18");
        assert date.plusDays(1).atTime(10,0).equals(TradeCalendar.startupTime());
        System.setProperty("wealthmate.trade.date","system");
        assert Duration.between(TradeCalendar.now(),TradeCalendar.startupTime()).abs().getSeconds()<2;
        System.out.println("PASS calendar 6/6");
    }
}
