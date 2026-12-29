package com.example.advisor.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.trade.dto.TradeOrderItemResponse;
import com.example.advisor.trade.entity.TradeOrderItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface TradeOrderItemMapper extends BaseMapper<TradeOrderItem> {

    int batchInsert(@Param("records") List<TradeOrderItem> records);

    List<TradeOrderItemResponse> selectOrderItemList(@Param("orderId") Long orderId);
    @org.apache.ibatis.annotations.Select("SELECT COALESCE(SUM(amount),0) FROM trade_order_item WHERE order_id=#{orderId}")
    java.math.BigDecimal sumOrderAmount(@org.apache.ibatis.annotations.Param("orderId") Long orderId);
}
