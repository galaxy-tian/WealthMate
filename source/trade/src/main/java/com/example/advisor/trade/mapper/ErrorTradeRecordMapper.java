package com.example.advisor.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.trade.entity.ErrorTradeRecord;
import com.example.advisor.trade.dto.RetrySummary;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ErrorTradeRecordMapper extends BaseMapper<ErrorTradeRecord> {

    @Select("SELECT DISTINCT error_record_id FROM trade_order WHERE order_type='ERROR_RETRY' AND error_record_id IS NOT NULL AND INSTR(LOWER(order_no),LOWER(#{key}))>0")
    java.util.Set<Long> matchingRetryIds(@Param("key") String key);

    @Select("SELECT * FROM error_trade_record WHERE id = #{id} FOR UPDATE")
    ErrorTradeRecord selectByIdForUpdate(@Param("id") Long id);

    @Select("""
        SELECT e.id AS errorId,e.error_no AS errorNo,o.id AS orderId,o.order_no AS orderNo,
          d.id AS deliveryId,d.delivery_no AS deliveryNo,d.result AS originalResult,i.direction,
          i.amount AS originalAmount,
          CASE WHEN i.direction IN ('SELL','REDEEM') AND i.share_amount>0
               THEN i.amount-ROUND(i.amount*(i.share_amount-d.confirmed_share)/i.share_amount,6)
               ELSE d.confirmed_amount END AS firstAmount,
          CASE WHEN i.direction IN ('SELL','REDEEM') AND i.share_amount>0
               THEN ROUND(i.amount*(i.share_amount-d.confirmed_share)/i.share_amount,6)
               ELSE i.amount-d.confirmed_amount END AS failedAmount,
          i.direction IN ('SELL','REDEEM') AND i.share_amount>0 AS shareBased,
          i.share_amount-d.confirmed_share AS failedShare
        FROM error_trade_record e JOIN trade_order o ON o.id=e.order_id AND o.product_id=e.product_id
          AND o.wealth_account_id=e.account_id AND o.order_type <> 'ERROR_RETRY'
        JOIN trade_order_item i ON i.id=e.order_detail_id AND i.order_id=o.id AND i.fund_id=e.original_fund_id
        JOIN delivery_order d ON d.id=e.settlement_id AND d.order_item_id=i.id AND d.order_id=o.id
          AND d.wealth_account_id=e.account_id AND d.fund_id=i.fund_id AND d.direction=i.direction
        WHERE e.id=#{id} AND ((d.result='FAILED' AND d.confirmed_amount=0 AND i.status='FAILED') OR
            (d.result='PARTIAL_SUCCESS' AND d.confirmed_amount>0 AND i.status='PARTIAL_CONFIRMED'))
        """)
    RetrySummary originalEvidence(@Param("id") Long id);

    @Select("""
        SELECT r.id AS orderId,r.order_no AS orderNo,r.status,i.fund_id AS fundId,f.fund_name AS fundName,
          f.fund_code AS fundCode,i.amount AS applyAmount,i.share_amount AS applyShare,d.id AS deliveryId,
          d.delivery_no AS deliveryNo,d.result,d.confirmed_amount AS confirmedAmount,
          d.confirmed_share AS confirmedShare,COALESCE(d.error_reason,r.reject_reason) AS errorReason,
          (r.error_record_id=e.id AND r.original_delivery_id=e.settlement_id AND r.original_order_id=e.order_id
           AND r.wealth_account_id=e.account_id AND r.product_id=e.product_id AND i.direction=source.direction
           AND r.original_fund_id=e.original_fund_id AND i.fund_id=COALESCE(r.replacement_fund_id,e.original_fund_id)
           AND (d.id IS NULL OR (d.wealth_account_id=e.account_id AND d.order_item_id=i.id
                AND d.direction=i.direction AND d.fund_id=i.fund_id))) AS linked
        FROM error_trade_record e JOIN trade_order_item source ON source.id=e.order_detail_id
        JOIN trade_order r ON (r.error_record_id=e.id OR r.original_delivery_id=e.settlement_id)
          AND r.order_type='ERROR_RETRY'
        LEFT JOIN trade_order_item i ON i.order_id=r.id LEFT JOIN fund f ON f.id=i.fund_id
        LEFT JOIN delivery_order d ON d.order_id=r.id WHERE e.id=#{id} ORDER BY r.id
        """)
    java.util.List<RetrySummary.Attempt> retryEvidence(@Param("id") Long id);
}
