package com.fund.research.module.fund.controller;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.Set;

/** Read-only market data for the joint research workspace. */
@RestController
@ConditionalOnProperty(name = "WM_INTERNAL_KEY")
@RequestMapping("/api/wealthmate")
public class WealthMateMarketController {
    private static final Logger log = LoggerFactory.getLogger(WealthMateMarketController.class);
    private static final int DAYS = 252;
    private final JdbcTemplate db;

    public WealthMateMarketController(JdbcTemplate db) {
        this.db = db;
    }

    // nav and navs use the common comparison calendar. latestNav can be newer.
    public record Fund(long id, String code, String name, String full, String type, int risk,
                       long companyId, String co, String scale, String scaleDate, String start,
                       String bank, String bench, String latestDate, BigDecimal latestNav,
                       List<Long> managerIds, List<String> managers, List<BigDecimal> navs,
                       List<BigDecimal> r) {
        @JsonProperty("nav")
        public String nav() {
            return navs.get(navs.size() - 1).stripTrailingZeros().toPlainString();
        }
    }

    @GetMapping("/health")
    public ResponseEntity<?> health() {
        Integer ready = db.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM ua_fund f JOIN ua_nav n ON n.fund_id = f.id
                              WHERE f.status = 1 AND n.daily_growth_rate IS NOT NULL)
                """, Integer.class);
        return Integer.valueOf(1).equals(ready) ? success(Map.of("status", "UP"))
                : unavailable("基金行情尚未就绪");
    }

    @GetMapping("/market")
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ResponseEntity<?> market() {
        Map<Long, Fund> funds = new LinkedHashMap<>();
        db.query("""
                SELECT f.id, f.fund_code, f.fund_name, f.full_name, f.fund_type, f.risk_level,
                       f.company_id, c.company_name, f.aum_100m, f.aum_date, f.inception_date,
                       f.custodian, f.benchmark, latest.nav_date, latest.nav
                FROM ua_fund f
                JOIN ua_company c ON c.id = f.company_id
                LEFT JOIN ua_nav latest ON latest.fund_id = f.id AND latest.nav_date =
                    (SELECT MAX(h.nav_date) FROM ua_nav h WHERE h.fund_id = f.id)
                WHERE f.status = 1 ORDER BY f.id
                """, rs -> {
            long id = rs.getLong("id");
            BigDecimal scale = rs.getBigDecimal("aum_100m");
            funds.put(id, new Fund(id, rs.getString("fund_code"), rs.getString("fund_name"),
                    rs.getString("full_name"), rs.getString("fund_type"), rs.getInt("risk_level"),
                    rs.getLong("company_id"), rs.getString("company_name"),
                    scale == null ? "" : scale.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                    rs.getString("aum_date"), rs.getString("inception_date"), rs.getString("custodian"),
                    rs.getString("benchmark"), rs.getString("nav_date"), rs.getBigDecimal("nav"),
                    new ArrayList<>(), new ArrayList<>(), new ArrayList<>(DAYS), new ArrayList<>(DAYS)));
        });
        if (funds.isEmpty()) return unavailable("暂时没有可用的基金档案");

        db.query("""
                SELECT l.fund_id, m.id, m.manager_name
                FROM ua_manager_link l JOIN ua_manager m ON m.id = l.manager_id
                WHERE l.current_flag = 1 ORDER BY l.fund_id, l.id
                """, rs -> {
            Fund fund = funds.get(rs.getLong("fund_id"));
            if (fund != null) {
                fund.managerIds().add(rs.getLong("id"));
                fund.managers().add(rs.getString("manager_name"));
            }
        });

        // Keep the common observation calendar. A new or stale fund with insufficient
        // coverage must not prevent all the other funds from being opened.
        Map<Long, Set<String>> coverage = new LinkedHashMap<>();
        db.query("""
                SELECT n.fund_id,n.nav_date FROM ua_nav n JOIN ua_fund f ON f.id=n.fund_id
                WHERE f.status=1 AND n.daily_growth_rate IS NOT NULL ORDER BY n.fund_id,n.nav_date
                """, rs -> {
                    coverage.computeIfAbsent(rs.getLong(1), ignored -> new TreeSet<>()).add(rs.getString(2));
                });
        var common = new TreeSet<String>();
        List<Map<String,Object>> excluded = new ArrayList<>();
        List<Long> ranked = new ArrayList<>(funds.keySet());
        ranked.sort(java.util.Comparator.comparingInt((Long id) -> coverage.getOrDefault(id,Set.of()).size())
                .reversed().thenComparingLong(id -> id));
        for(long id:ranked){
            var available = coverage.getOrDefault(id,Set.of());
            var intersect = new TreeSet<>(available);
            if(!common.isEmpty()) intersect.retainAll(common);
            if(intersect.size()<DAYS){
                Fund fund=funds.remove(id);
                excluded.add(Map.of("id",id,"code",fund.code(),"name",fund.name(),"days",available.size(),
                        "reason",available.size()<DAYS?"历史不足 252 日":"与研究样本的共同日期不足 252 日"));
            } else {
                common=intersect;
            }
        }
        while(common.size()>DAYS) common.pollFirst();
        List<String> dates=List.copyOf(common);
        if(!dates.isEmpty()){
            db.query("""
                    SELECT fund_id,nav_date,nav,daily_growth_rate FROM ua_nav
                    WHERE nav_date BETWEEN ? AND ? AND daily_growth_rate IS NOT NULL
                    ORDER BY nav_date,fund_id
                    """, rs -> {
                Fund fund=funds.get(rs.getLong(1));
                if(fund!=null && java.util.Collections.binarySearch(dates,rs.getString(2))>=0){
                    fund.navs().add(rs.getBigDecimal(3).stripTrailingZeros());
                    fund.r().add(rs.getBigDecimal(4).stripTrailingZeros());
                }
            },dates.get(0),dates.get(dates.size()-1));
        }
        String latest = funds.values().stream().map(Fund::latestDate).max(String::compareTo).orElse("");
        return success(Map.of("asOf", dates.isEmpty()?"":dates.get(dates.size()-1), "latestDate",latest,
                "dates",dates,"funds",funds.values(),"excluded",excluded,"window",DAYS,"activeCount",ranked.size()));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<?> databaseUnavailable(DataAccessException error) {
        log.error("Market data query failed", error);
        return unavailable("暂时无法读取基金行情");
    }

    private static ResponseEntity<?> success(Object data) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Map.of("success", true, "code", 200, "data", data));
    }

    private static ResponseEntity<?> unavailable(String message) {
        return ResponseEntity.status(503).cacheControl(CacheControl.noStore())
                .body(Map.of("success", false, "code", 503, "message", message));
    }
}
