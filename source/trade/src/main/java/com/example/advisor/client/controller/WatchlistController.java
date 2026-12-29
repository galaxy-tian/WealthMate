package com.example.advisor.client.controller;

import com.example.advisor.auth.service.AuthService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.exception.BusinessException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/me/watchlist")
@ConditionalOnProperty(name="advisor.unified", havingValue="true")
@RequiredArgsConstructor
public class WatchlistController {
    private final AuthService identity;
    private final JdbcTemplate db;

    @GetMapping
    public ApiResponse<List<Map<String,Object>>> list(@RequestHeader("Authorization") String auth) {
        long user = identity.getUserInfo(auth, null).getUserId();
        return ApiResponse.ok(db.queryForList("""
            SELECT 'FUND' AS type,fund_id AS id,MAX(created_time) AS addedAt FROM user_favorite
            WHERE user_id=? GROUP BY fund_id UNION ALL
            SELECT 'PORTFOLIO',product_id,added_at FROM ua_product_favorite WHERE user_id=? ORDER BY addedAt DESC
            """,user,user));
    }
    @PutMapping("/{type}/{id}")
    public ApiResponse<Void> follow(@RequestHeader("Authorization") String auth, @PathVariable String type, @PathVariable long id) {
        long user=identity.getUserInfo(auth,null).getUserId();
        switch (type) {
            case "FUND" -> db.update("""
                INSERT INTO user_favorite(user_id,fund_id,favorite_group) SELECT ?,id,'DEFAULT' FROM ua_fund WHERE id=?
                ON DUPLICATE KEY UPDATE favorite_group='DEFAULT'
                """,user,id);
            case "PORTFOLIO" -> db.update("""
                INSERT INTO ua_product_favorite(user_id,product_id) SELECT ?,id FROM portfolio_product WHERE id=? AND status='LISTED'
                ON DUPLICATE KEY UPDATE added_at=added_at
                """,user,id);
            default -> throw new BusinessException(400,"未知关注类型");
        }
        return ApiResponse.ok(null);
    }
    @DeleteMapping("/{type}/{id}")
    public ApiResponse<Void> unfollow(@RequestHeader("Authorization") String auth, @PathVariable String type, @PathVariable long id) {
        long user=identity.getUserInfo(auth,null).getUserId();
        switch (type) {
            case "FUND" -> db.update("DELETE FROM user_favorite WHERE user_id=? AND fund_id=?",user,id);
            case "PORTFOLIO" -> db.update("DELETE FROM ua_product_favorite WHERE user_id=? AND product_id=?",user,id);
            default -> throw new BusinessException(400,"未知关注类型");
        }
        return ApiResponse.ok(null);
    }
}
