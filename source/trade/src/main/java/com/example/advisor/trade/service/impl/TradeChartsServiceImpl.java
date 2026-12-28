package com.example.advisor.trade.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.trade.dto.TradeChartsResponse;
import com.example.advisor.trade.entity.DeliveryOrder;
import com.example.advisor.trade.entity.ErrorHandlingTask;
import com.example.advisor.trade.entity.RebalanceTask;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TradeOrderItem;
import com.example.advisor.trade.mapper.DeliveryOrderMapper;
import com.example.advisor.trade.mapper.ErrorHandlingTaskMapper;
import com.example.advisor.trade.mapper.RebalanceTaskMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.service.TradeChartsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TradeChartsServiceImpl implements TradeChartsService {

    private final TradeOrderMapper tradeOrderMapper;
    private final TradeOrderItemMapper tradeOrderItemMapper;
    private final DeliveryOrderMapper deliveryOrderMapper;
    private final ErrorHandlingTaskMapper errorHandlingTaskMapper;
    private final RebalanceTaskMapper rebalanceTaskMapper;

    @Override
    public TradeChartsResponse getCharts(Integer days) {
        int safeDays = days == null || days < 1 ? 7 : Math.min(days, 90);
        LocalDate startDate = LocalDate.now().minusDays(safeDays - 1L);
        LocalDateTime startTime = startDate.atStartOfDay();

        List<TradeOrder> orders = tradeOrderMapper.selectList(new LambdaQueryWrapper<TradeOrder>()
                .ge(TradeOrder::getCreatedAt, startTime));
        List<DeliveryOrder> deliveries = deliveryOrderMapper.selectList(new LambdaQueryWrapper<DeliveryOrder>()
                .ge(DeliveryOrder::getCreatedAt, startTime));
        List<ErrorHandlingTask> errorTasks = errorHandlingTaskMapper.selectList(new LambdaQueryWrapper<ErrorHandlingTask>()
                .ge(ErrorHandlingTask::getCreatedAt, startTime));
        List<RebalanceTask> rebalanceTasks = rebalanceTaskMapper.selectList(new LambdaQueryWrapper<RebalanceTask>()
                .ge(RebalanceTask::getCreatedAt, startTime));

        TradeChartsResponse response = new TradeChartsResponse();
        response.setTradeStatusDistribution(toNameValueList(groupCount(orders, TradeOrder::getStatus)));
        response.setOrderTypeDistribution(toNameValueList(groupCount(orders, TradeOrder::getOrderType)));
        response.setSettlementResultDistribution(toNameValueList(groupCount(deliveries, DeliveryOrder::getResult)));
        response.setErrorTaskStatusDistribution(toNameValueList(groupCount(errorTasks, ErrorHandlingTask::getStatus)));
        response.setRebalanceTaskStatusDistribution(toNameValueList(groupCount(rebalanceTasks, RebalanceTask::getStatus)));
        response.setRecentTradeCountTrend(buildCountTrend(orders, startDate, safeDays));
        response.setRecentTradeAmountTrend(buildAmountTrend(orders, startDate, safeDays));
        return response;
    }

    private <T> Map<String, BigDecimal> groupCount(List<T> records, Function<T, String> classifier) {
        if (CollectionUtils.isEmpty(records)) {
            return Map.of();
        }
        return records.stream()
                .collect(Collectors.groupingBy(
                        item -> {
                            String key = classifier.apply(item);
                            return key == null ? "UNKNOWN" : key;
                        },
                        LinkedHashMap::new,
                        Collectors.collectingAndThen(Collectors.counting(), BigDecimal::valueOf)
                ));
    }

    private List<TradeChartsResponse.NameValueItem> toNameValueList(Map<String, BigDecimal> source) {
        List<TradeChartsResponse.NameValueItem> result = new ArrayList<>();
        source.forEach((name, value) -> {
            TradeChartsResponse.NameValueItem item = new TradeChartsResponse.NameValueItem();
            item.setName(name);
            item.setValue(value);
            result.add(item);
        });
        return result;
    }

    private List<TradeChartsResponse.DateValueItem> buildCountTrend(List<TradeOrder> orders, LocalDate startDate, int days) {
        Map<LocalDate, BigDecimal> countMap = new LinkedHashMap<>();
        for (int offset = 0; offset < days; offset++) {
            countMap.put(startDate.plusDays(offset), BigDecimal.ZERO);
        }
        for (TradeOrder order : orders) {
            if (order.getCreatedAt() != null) {
                LocalDate date = order.getCreatedAt().toLocalDate();
                countMap.computeIfPresent(date, (key, value) -> value.add(BigDecimal.ONE));
            }
        }
        return toDateValueList(countMap);
    }

    private List<TradeChartsResponse.DateValueItem> buildAmountTrend(List<TradeOrder> orders, LocalDate startDate, int days) {
        Map<LocalDate, BigDecimal> amountMap = new LinkedHashMap<>();
        for (int offset = 0; offset < days; offset++) {
            amountMap.put(startDate.plusDays(offset), BigDecimal.ZERO);
        }
        if (!CollectionUtils.isEmpty(orders)) {
            Map<Long, TradeOrder> orderMap = orders.stream()
                    .filter(order -> order.getId() != null)
                    .collect(Collectors.toMap(TradeOrder::getId, Function.identity(), (left, right) -> left));
            List<TradeOrderItem> items = tradeOrderItemMapper.selectList(new LambdaQueryWrapper<TradeOrderItem>()
                    .in(TradeOrderItem::getOrderId, orderMap.keySet()));
            for (TradeOrderItem item : items) {
                TradeOrder order = orderMap.get(item.getOrderId());
                if (order != null && order.getCreatedAt() != null) {
                    LocalDate date = order.getCreatedAt().toLocalDate();
                    amountMap.computeIfPresent(date, (key, value) -> value.add(defaultZero(item.getAmount())));
                }
            }
        }
        return toDateValueList(amountMap);
    }

    private List<TradeChartsResponse.DateValueItem> toDateValueList(Map<LocalDate, BigDecimal> source) {
        List<TradeChartsResponse.DateValueItem> result = new ArrayList<>();
        source.forEach((date, value) -> {
            TradeChartsResponse.DateValueItem item = new TradeChartsResponse.DateValueItem();
            item.setDate(date);
            item.setValue(value);
            result.add(item);
        });
        return result;
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
