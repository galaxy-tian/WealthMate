package com.example.advisor.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.trade.dto.WealthAccountListMetric;
import com.example.advisor.trade.dto.WealthAccountQueryRequest;
import com.example.advisor.trade.dto.PurchasePosting;
import com.example.advisor.trade.dto.WealthAccountResponse;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.entity.AccountPosition;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface WealthAccountMapper extends BaseMapper<WealthAccount> {
    @Select("SELECT * FROM wealth_account WHERE id=#{id} FOR UPDATE")
    WealthAccount lockById(@Param("id") Long id);


    @Select("""
        SELECT p.fund_id AS fundId, SUM(p.share_amount) AS shareAmount,
               SUM(p.market_value) AS marketValue, MAX(p.updated_at) AS updatedAt
        FROM account_position p JOIN wealth_account a ON a.id = p.wealth_account_id
        WHERE a.product_id = #{productId} AND a.status IN ('ACTIVE','OPEN') AND a.is_test_data=0
        GROUP BY p.fund_id ORDER BY p.fund_id
        """)
    List<AccountPosition> aggregateProductPositions(@Param("productId") Long productId);

    Page<WealthAccountResponse> selectAccountPage(Page<WealthAccountResponse> page,
                                                  @Param("query") WealthAccountQueryRequest query);

    List<PurchasePosting> selectPurchasePostings(@Param("accountId") Long accountId, @Param("productId") Long productId);

    List<WealthAccountListMetric> selectAccountListMetrics(@Param("accountIds") List<Long> accountIds);
}
