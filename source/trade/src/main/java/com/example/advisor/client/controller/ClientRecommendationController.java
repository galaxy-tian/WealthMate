package com.example.advisor.client.controller;

import com.example.advisor.ai.service.AiRiskContextService;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.portfolio.dto.PortfolioProductQueryRequest;
import com.example.advisor.portfolio.service.PortfolioProductService;
import com.example.advisor.suitability.support.RiskLevelComparator;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class ClientRecommendationController {
    private final ClientIdentityResolver identity;
    private final AiRiskContextService risks;
    private final RiskLevelComparator levels;
    private final PortfolioProductService products;

    private final org.springframework.jdbc.core.JdbcTemplate db;

    public record Summary(BigDecimal returnSinceInception) {}
    public record Candidate(Long productId,String productCode,String productName,String riskLevel,String status,Summary summary) {}
    public record Matches(String riskLevel,long listedCount,List<Candidate> records) {}

    @GetMapping("/api/client/recommendations")
    public ApiResponse<Matches> recommendations(@RequestHeader("Authorization") String auth) {
        var client=identity.requireClient(auth);
        var level=risks.latestFormalValid(client.getCustomerId()).filter(r->r.isValid()).map(r->r.getRiskLevel()).orElse(null);
        var q=new PortfolioProductQueryRequest();
        q.setStatus("LISTED");
        q.setPageSize(100);
        var items=new ArrayList<Candidate>();
        // Filter before ranking. Existing holders retain the detail and redemption paths.
        var purchasable=new java.util.HashSet<>(db.queryForList("""
              SELECT DISTINCT p.id FROM portfolio_product p
              JOIN portfolio_product_rule r ON r.product_id=p.id AND r.status='ACTIVE'
              LEFT JOIN wm_product_form m ON m.product_id=p.id
              WHERE p.status='LISTED' AND COALESCE(JSON_UNQUOTE(JSON_EXTRACT(m.payload,'$.supportBuy')),'true')<>'false'
              """,Long.class));
        long count;
        do {
            var page=products.searchProducts(q);
            count=page.getTotal();
            if(!levels.supports(level) || page.getRecords().isEmpty())break;
            for (var product:page.getRecords()){
                if (!purchasable.contains(product.getProductId()) || !"LISTED".equals(product.getStatus()) || !levels.matches(level,product.getRiskLevel()))continue;
                var metrics=product.getSummary();
                items.add(new Candidate(product.getProductId(),product.getProductCode(),product.getProductName(),
                        product.getRiskLevel(),product.getStatus(),new Summary(metrics==null?null:metrics.getReturnSinceInception())));
            }
            q.setPageNo(q.getPageNo()+1);
        } while((q.getPageNo()-1)*q.getPageSize()<count);
        items.sort(Comparator.<Candidate>comparingInt(p->levels.riskValue(p.riskLevel()).orElse(0)).reversed()
                .thenComparing(Candidate::productCode));
        return ApiResponse.ok(new Matches(level,count,items));
    }
}
