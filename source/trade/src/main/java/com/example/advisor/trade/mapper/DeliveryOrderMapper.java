package com.example.advisor.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.trade.dto.DeliveryOrderQueryRequest;
import com.example.advisor.trade.dto.DeliveryOrderResponse;
import com.example.advisor.trade.entity.DeliveryOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface DeliveryOrderMapper extends BaseMapper<DeliveryOrder> {

    int batchInsert(@Param("records") List<DeliveryOrder> records);

    Page<DeliveryOrderResponse> selectDeliveryPage(Page<DeliveryOrderResponse> page,
                                                   @Param("query") DeliveryOrderQueryRequest query);

    DeliveryOrderResponse selectDeliveryDetail(@Param("deliveryId") Long deliveryId);

    List<DeliveryOrderResponse> selectOrderDeliveryList(@Param("orderId") Long orderId);
    @org.apache.ibatis.annotations.Select("SELECT COALESCE(SUM(confirmed_amount),0) FROM delivery_order WHERE order_id=#{orderId}")
    java.math.BigDecimal sumConfirmedAmount(@org.apache.ibatis.annotations.Param("orderId") Long orderId);
}
