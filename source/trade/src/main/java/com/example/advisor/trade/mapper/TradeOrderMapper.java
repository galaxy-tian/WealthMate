package com.example.advisor.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.trade.dto.TradeOrderDetailResponse;
import com.example.advisor.trade.dto.OrderErrorLink;
import com.example.advisor.trade.dto.TradeOrderQueryRequest;
import com.example.advisor.trade.dto.TradeOrderResponse;
import com.example.advisor.client.dto.ClientOrderListResponse;
import com.example.advisor.client.dto.ClientOrderQueryRequest;
import com.example.advisor.trade.entity.TradeOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface TradeOrderMapper extends BaseMapper<TradeOrder> {
    @Select("SELECT COALESCE(MAX(revision),0) FROM wm_rule_version WHERE product_id=#{id} AND status='ACTIVE'")
    Integer activeRule(long id);
    @Select("SELECT id FROM portfolio_product WHERE id=#{id} FOR SHARE")
    Long lockRules(long id);
    @org.apache.ibatis.annotations.Insert("INSERT INTO wm_order_rule(order_id,product_id,revision) VALUES(#{order},#{product},#{version})")
    void captureRule(@Param("order") long order,@Param("product") long product,@Param("version") int version);

    @Select("""
        SELECT COALESCE(SUM(-t.amount),0) FROM transaction_flow t
        WHERE t.trade_order_id=#{orderId} AND t.account_id=#{accountId} AND t.status='SUCCESS'
          AND t.flow_type IN ('FEE_DEDUCT','FEE_REFUND')
        """)
    java.math.BigDecimal collectedPurchaseFee(@Param("orderId") Long orderId, @Param("accountId") Long accountId);

    @Select("""
        SELECT COALESCE(SUM(-amount),0) FROM transaction_flow
        WHERE trade_order_id=#{orderId} AND account_id=#{accountId} AND status='SUCCESS'
          AND flow_type IN ('BUY_FREEZE','BUY_RELEASE')
        """)
    java.math.BigDecimal reservedPrincipal(@Param("orderId") Long orderId, @Param("accountId") Long accountId);

    @Select("""
        SELECT COALESCE(SUM(d.confirmed_amount),0) FROM delivery_order d JOIN trade_order r ON r.id=d.order_id
        WHERE (r.id=#{origin} OR (r.original_order_id=#{origin} AND r.order_type='ERROR_RETRY'))
          AND r.wealth_account_id=#{account} AND d.result IN ('SUCCESS','PARTIAL_SUCCESS')
        """)
    java.math.BigDecimal familyFilled(@Param("origin") Long origin, @Param("account") Long account);

    @Select("""
        SELECT COALESCE(-SUM(f.amount),0) FROM transaction_flow f JOIN trade_order r ON r.id=f.trade_order_id
        WHERE (r.id=#{origin} OR (r.original_order_id=#{origin} AND r.order_type='ERROR_RETRY'))
          AND r.wealth_account_id=#{account} AND f.account_id=#{account} AND f.status='SUCCESS'
          AND f.flow_type IN ('FEE_DEDUCT','FEE_REFUND','FEE')
        """)
    java.math.BigDecimal familyPaid(@Param("origin") Long origin, @Param("account") Long account);

    @Select("SELECT COALESCE(SUM(confirmed_amount),0) FROM delivery_order WHERE order_id=#{id} AND result IN ('SUCCESS','PARTIAL_SUCCESS')")
    java.math.BigDecimal originalFilled(@Param("id") Long id);

    @Select("SELECT SUM(amount) FROM trade_order_item WHERE order_id=#{id}")
    java.math.BigDecimal retryPrincipal(@Param("id") Long id);

    // The customer key serializes two requests with the same id but different accounts.
    @Select("SELECT id FROM customer WHERE id=#{id} FOR UPDATE")
    Long lockClient(@Param("id") Long id);

    @Select("""
        SELECT COALESCE(SUM(COALESCE(o.client_shares,
          (SELECT SUM(i.amount) FROM trade_order_item i WHERE i.order_id=o.id AND i.direction='SELL') / NULLIF(#{nav},0))),0)
        FROM trade_order o WHERE o.wealth_account_id=#{accountId} AND o.order_type='REDEEM'
          AND o.source_type='CLIENT_REDEMPTION' AND o.status IN ('CREATED','PENDING_APPROVAL','SUBMITTED','PROCESSING','EXECUTING')
        """)
    java.math.BigDecimal pendingRedemptionShares(@Param("accountId") Long accountId, @Param("nav") java.math.BigDecimal nav);


    @Select("SELECT * FROM trade_order WHERE id = #{id} FOR UPDATE")
    TradeOrder selectByIdForUpdate(@Param("id") Long id);

    Page<TradeOrderResponse> selectOrderPage(Page<TradeOrderResponse> page,
                                             @Param("query") TradeOrderQueryRequest query);

    Long countClientOrderSummaries(@Param("customerId") Long customerId,
                                   @Param("query") ClientOrderQueryRequest query);

    List<ClientOrderListResponse> selectClientOrderSummaryPage(@Param("customerId") Long customerId,
                                                               @Param("query") ClientOrderQueryRequest query,
                                                               @Param("offset") long offset,
                                                               @Param("size") long size);

    List<TradeOrderResponse> selectOrderListByTaskId(@Param("taskId") Long taskId);

    List<OrderErrorLink> selectOrderErrors(@Param("orderId") Long orderId);

    @Select("""
        SELECT COUNT(*) FROM trade_order_item i WHERE i.order_id=#{id} AND (
            i.status NOT IN ('SUCCESS','CONFIRMED','PARTIAL_CONFIRMED','FAILED') OR
            (i.status IN ('PARTIAL_CONFIRMED','FAILED') AND NOT EXISTS (
                SELECT 1 FROM error_trade_record e WHERE e.order_id=i.order_id AND e.order_detail_id=i.id
                  AND (e.handle_status='RESOLVED' OR (e.handle_status='CLOSED' AND e.resolved_at IS NOT NULL)))))
        """)
    long countUnresolvedItems(@Param("id") Long id);

    TradeOrderDetailResponse selectOrderDetail(@Param("orderId") Long orderId);

    // The task and its orders are locked/created in one transaction. A replay only reads the original orders.
    @org.apache.ibatis.annotations.Insert("""
        INSERT INTO client_message(customer_id,message_key,category,title,summary,content,priority,
          action_text,action_path,related_type,related_id)
        SELECT w.customer_id,CONCAT('REBALANCE-CREATED-',o.id),'REBALANCE',
          IF(o.order_type='ACCOUNT_REBALANCE','账户调仓委托已生成','组合调仓委托已生成'),
          CONCAT('调仓单 ',o.order_no,' 已生成，尚未交割。'),
          '调仓指令已审批并生成委托，成交份额和费用以交割确认结果为准。','MEDIUM',
          '查看委托',CONCAT('/client/orders/',o.id),'ORDER',o.id
        FROM trade_order o JOIN wealth_account w ON w.id=o.wealth_account_id
        WHERE o.id=#{orderId} AND w.customer_id IS NOT NULL AND o.order_type IN ('ACCOUNT_REBALANCE','REBALANCE')
        ON DUPLICATE KEY UPDATE message_key=client_message.message_key
        """)
    void notifyRebalanceOrder(@Param("orderId") long orderId);
}
