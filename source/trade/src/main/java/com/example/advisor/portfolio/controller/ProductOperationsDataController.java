package com.example.advisor.portfolio.controller;

import com.example.advisor.common.api.ApiResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/operation/product-data")
@ConditionalOnProperty(name="advisor.unified", havingValue="true")
public class ProductOperationsDataController {
    private final JdbcTemplate db;
    public ProductOperationsDataController(JdbcTemplate db){this.db=db;}

    @GetMapping("/customers")
    public ApiResponse<?> customers(){
        return ApiResponse.ok(db.queryForList("""
              SELECT id, customer_name name,customer_no code FROM customer
              WHERE status='ACTIVE' ORDER BY customer_no
              """));
    }

    // Actual fund weights are aggregated from non-test accounts only and exclude cash.
    // Return no artificial zero when there is no eligible position.
    @GetMapping("/{id}/positions")
    @Transactional(readOnly=true)
    public ApiResponse<?> positions(@PathVariable("id") long id){
        return ApiResponse.ok(db.queryForList("""
              WITH holding AS (
                SELECT p.fund_id, f.fund_name, SUM(p.market_value) mv, MAX(p.updated_at) last_change
                FROM account_position p JOIN wealth_account w ON w.id=p.wealth_account_id
                JOIN ua_fund f ON p.fund_id=f.id
                WHERE w.product_id=? AND w.status IN ('ACTIVE','OPEN') AND w.is_test_data=0 AND p.share_amount>0
                GROUP BY p.fund_id,f.fund_name
              )
              SELECT fund_id fundId,fund_name name,mv,100*mv/NULLIF(SUM(mv) OVER(),0) weight,
                DATE_FORMAT(MAX(last_change) OVER(),'%Y-%m-%d %H:%i') lastChange FROM holding
              """,id));
    }
}
