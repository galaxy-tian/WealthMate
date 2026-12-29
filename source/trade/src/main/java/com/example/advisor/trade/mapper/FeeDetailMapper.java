package com.example.advisor.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.trade.entity.FeeDetail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface FeeDetailMapper extends BaseMapper<FeeDetail> {

    // A period is rounded once, exactly as in AdviceBillingService, even across accounts.
    @Select("""
            SELECT COALESCE(SUM(b.period_fee), 0) FROM (
              SELECT ROUND(SUM(a.accrued),2) AS period_fee
              FROM trade_advice_accrual a JOIN wealth_account w ON w.id=a.account_id
              WHERE w.customer_id=#{customerId} AND w.is_test_data=0 AND a.charged_at IS NULL
              GROUP BY a.account_id,a.cycle_end
            ) b
            """)
    java.math.BigDecimal pendingAdviceFee(@Param("customerId") Long customerId);

    String MISSING_FEES = """
            <script>
            SELECT COUNT(*)
            FROM fee_detail fd
            WHERE fd.fee_type IN (
                'TRANSACTION_FEE', 'TRADE_FEE', 'BUY_FEE', 'REDEEM_FEE',
                'SUBSCRIPTION_FEE', 'REDEMPTION_FEE', 'ADVISORY_FEE',
                'SERVICE_FEE', 'MANAGEMENT_FEE', 'PERFORMANCE_FEE'
            )
            <if test="!includeTestData">
              AND EXISTS (
                  SELECT 1 FROM wealth_account wa
                  WHERE wa.id = fd.account_id AND wa.is_test_data = 0
              )
            </if>
              AND (
                  fd.transaction_flow_id IS NULL
                  OR (COALESCE(fd.source_type,'') != 'ACCOUNT'
                      AND NOT (COALESCE(fd.source_type,'') = 'ADVISORY_BILL' AND fd.fee_type = 'ADVISORY_FEE')
                      AND (fd.delivery_order_id IS NULL OR fd.trade_order_id IS NULL))
                  OR fd.business_key IS NULL OR fd.business_key = ''
                  OR fd.idempotency_key IS NULL OR fd.idempotency_key = ''
              )
            """;

    @Select(MISSING_FEES + "</script>")
    long countHistoricalMissingTradeFees(@Param("includeTestData") boolean includeTestData);

    @Select(MISSING_FEES + " AND fd.account_id = #{accountId}</script>")
    long countMissingFeesByAccount(@Param("accountId") Long accountId, @Param("includeTestData") boolean includeTestData);
}
