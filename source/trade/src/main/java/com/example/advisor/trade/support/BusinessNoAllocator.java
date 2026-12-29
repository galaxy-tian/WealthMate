package com.example.advisor.trade.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.entity.BusinessNoCounter;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.mapper.BusinessNoCounterMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Component
@RequiredArgsConstructor
public class BusinessNoAllocator {

    private static final DateTimeFormatter DAY_FORMATTER = DateTimeFormatter.BASIC_ISO_DATE;
    private static final int MAX_ORDER_NO_ATTEMPTS = 50;

    private final BusinessNoCounterMapper businessNoCounterMapper;
    private final TradeOrderMapper tradeOrderMapper;

    @Transactional(rollbackFor = Exception.class)
    public String nextTradeOrderNo() {
        String prefix = "TO";
        LocalDate bizDate = LocalDate.now();
        String dayPrefix = prefix + bizDate.format(DAY_FORMATTER);
        String counterKey = dayPrefix;

        for (int attempt = 0; attempt < MAX_ORDER_NO_ATTEMPTS; attempt++) {
            long nextValue = allocateNextValue(counterKey, prefix, bizDate, latestTradeOrderSequence(dayPrefix));
            String orderNo = dayPrefix + String.format("%04d", nextValue);
            if (!tradeOrderNoExists(orderNo)) {
                return orderNo;
            }
        }
        throw new BusinessException(409, "trade order number generation conflict, please retry");
    }

    // RB is shared by portfolio tasks and account approvals. Historical numbers may have gaps
    // or five-digit suffixes, so neither a row count nor lexical sorting is a safe starting point.
    @Transactional(rollbackFor = Exception.class)
    public String nextRebalanceNo(String prefix) {
        LocalDate date = LocalDate.now();
        String key = prefix + date.format(DAY_FORMATTER);
        long last = switch (prefix) {
            case "RB" -> businessNoCounterMapper.maxTaskSequence(key);
            case "AR" -> businessNoCounterMapper.maxAccountPlanSequence(key);
            case "RA" -> businessNoCounterMapper.maxApprovalSequence(key);
            default -> throw new IllegalArgumentException("Unknown rebalance number type");
        };
        return advance(key, prefix, date, last);
    }

    @Transactional(rollbackFor = Exception.class)
    public String nextSettlementNo() {
        LocalDate date = LocalDate.now();
        String key = "ST" + date.format(DAY_FORMATTER);
        return advance(key, "ST", date, businessNoCounterMapper.maxSettlementSequence(key));
    }

    private String advance(String key, String prefix, LocalDate date, long last) {
        businessNoCounterMapper.advanceRebalanceCounter(key, prefix, date, last);
        BusinessNoCounter counter = businessNoCounterMapper.selectByCounterKeyForUpdate(key);
        if (counter == null || counter.getCurrentValue() == null || counter.getCurrentValue() <= last) {
            throw new BusinessException(500, "业务编号分配失败，请稍后重试");
        }
        return key + String.format(java.util.Locale.ROOT, "%04d", counter.getCurrentValue());
    }

    // Seed from existing receipts, including non-contiguous historical sequences.
    @Transactional(rollbackFor = Exception.class)
    public String nextLedgerNo(String prefix) {
        LocalDate date = LocalDate.now();
        String key = prefix + date.format(DAY_FORMATTER);
        long last = switch (prefix) {
            case "TF" -> businessNoCounterMapper.maxFlowSequence(key);
            case "FEE" -> businessNoCounterMapper.maxFeeSequence(key);
            default -> throw new IllegalArgumentException("Unknown ledger type");
        };
        return key + String.format("%04d", allocateNextValue(key, prefix, date, last));
    }

    private long allocateNextValue(String counterKey, String prefix, LocalDate bizDate, long latestExistingValue) {
        BusinessNoCounter counter = businessNoCounterMapper.selectByCounterKeyForUpdate(counterKey);
        if (counter == null) {
            BusinessNoCounter created = new BusinessNoCounter();
            created.setCounterKey(counterKey);
            created.setPrefix(prefix);
            created.setBizDate(bizDate);
            created.setCurrentValue(Math.max(latestExistingValue, 0));
            created.setCreatedAt(LocalDateTime.now());
            created.setUpdatedAt(LocalDateTime.now());
            try {
                businessNoCounterMapper.insert(created);
            } catch (DuplicateKeyException ignored) {
                // Another transaction created the counter row first; lock and continue with that row.
            }
            counter = businessNoCounterMapper.selectByCounterKeyForUpdate(counterKey);
        }
        if (counter == null) {
            throw new BusinessException(500, "business number counter is unavailable");
        }

        long currentValue = counter.getCurrentValue() == null ? 0 : counter.getCurrentValue();
        long nextValue = Math.max(currentValue, latestExistingValue) + 1;
        counter.setCurrentValue(nextValue);
        counter.setUpdatedAt(LocalDateTime.now());
        businessNoCounterMapper.updateById(counter);
        return nextValue;
    }

    private long latestTradeOrderSequence(String dayPrefix) {
        TradeOrder latest = tradeOrderMapper.selectOne(new LambdaQueryWrapper<TradeOrder>()
                .select(TradeOrder::getOrderNo)
                .likeRight(TradeOrder::getOrderNo, dayPrefix)
                .orderByDesc(TradeOrder::getOrderNo)
                .last("LIMIT 1"));
        if (latest == null || !StringUtils.hasText(latest.getOrderNo()) || !latest.getOrderNo().startsWith(dayPrefix)) {
            return 0;
        }
        try {
            return Long.parseLong(latest.getOrderNo().substring(dayPrefix.length()));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private boolean tradeOrderNoExists(String orderNo) {
        Long count = tradeOrderMapper.selectCount(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getOrderNo, orderNo));
        return count != null && count > 0;
    }
}
