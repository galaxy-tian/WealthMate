package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.List;

/** Normal installations never read a replay date. Only the marked, isolated pack owns that table. */
@Service
@RequiredArgsConstructor
public class FundingCalendar {
    private final JdbcTemplate db;
    @Value("${trade.funding.enabled:false}") private boolean enabled;
    @Value("${trade.funding.replay:false}") private boolean replay;
    public boolean enabled() { return enabled; }
    public boolean replay() { return enabled && replay; }
    public LocalDateTime now() {
        if (!replay()) return TradeCalendar.now();
        var day = db.queryForList("""
            SELECT business_day FROM trade_funding_replay WHERE id=1 AND EXISTS
            (SELECT 1 FROM ua_release WHERE release_id='TRADE-STORIES-BATCH9-v1') AND @@port=33627
            """, LocalDate.class);
        if (day.size()!=1) throw new BusinessException(409,"无法核实专项业务日期");
        return day.get(0).atTime(10,0);
    }
    LocalDate after(LocalDate day, int days) {
        var rows = db.query("SELECT market_day,is_open,note FROM trade_market_day WHERE market_day>? ORDER BY market_day LIMIT 100",
            (r,n)->new TradeCalendar.Day(r.getObject(1,LocalDate.class),r.getBoolean(2),r.getString(3)),day);
        return after(day,days,rows);
    }
    static LocalDate after(LocalDate day, int days, List<TradeCalendar.Day> rows) {
        for (var row : rows) {
            day=day.plusDays(1);
            if (!day.equals(row.date())) return null;
            if (row.open() && --days==0) return day;
        }
        return null;
    }
    public record Clock(LocalDate date, boolean replay, LocalDate next) {}
    public Clock clock() {
        LocalDate date=now().toLocalDate();
        return new Clock(date,replay(),replay() && date.isBefore(LocalDate.of(2026,12,16)) ? after(date,1) : null);
    }
    @Transactional
    public Clock advance(LocalDate expected) {
        var clock=clock();
        if (!replay() || clock.next()==null || !clock.date().equals(expected) ||
            db.update("UPDATE trade_funding_replay SET business_day=? WHERE id=1 AND business_day=?",clock.next(),expected)!=1)
            throw new BusinessException(409,"当前业务日不可推进或已变化，请刷新");
        return clock();
    }
}
