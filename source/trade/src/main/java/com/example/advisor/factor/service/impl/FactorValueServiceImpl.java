package com.example.advisor.factor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.factor.dto.FactorBatchResultResponse;
import com.example.advisor.factor.dto.FactorChartResponse;
import com.example.advisor.factor.dto.FactorDistributionResponse;
import com.example.advisor.factor.dto.FactorValueBatchSaveRequest;
import com.example.advisor.factor.dto.FactorValueQueryRequest;
import com.example.advisor.factor.dto.FactorValueResponse;
import com.example.advisor.factor.dto.FundFactorProfileResponse;
import com.example.advisor.factor.entity.Factor;
import com.example.advisor.factor.entity.FactorValue;
import com.example.advisor.factor.mapper.FactorMapper;
import com.example.advisor.factor.mapper.FactorValueMapper;
import com.example.advisor.factor.service.FactorValueService;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.mapper.FundMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FactorValueServiceImpl implements FactorValueService {

    private static final int DEFAULT_DAYS = 180;

    private final FactorValueMapper factorValueMapper;
    private final FactorMapper factorMapper;
    private final FactorValueWriteSupport factorValueWriteSupport;
    private final FundMapper fundMapper;

    @Override
    public PageResult<FactorValueResponse> searchFactorValues(FactorValueQueryRequest request) {
        Page<FactorValueResponse> page = new Page<>(request.getPageNo(), request.getPageSize());
        Page<FactorValueResponse> resultPage = factorValueMapper.selectFactorValuePage(page, request);
        return PageResult.<FactorValueResponse>builder()
                .records(resultPage.getRecords())
                .total(resultPage.getTotal())
                .pageNo(resultPage.getCurrent())
                .pageSize(resultPage.getSize())
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FactorBatchResultResponse batchSave(FactorValueBatchSaveRequest request) {
        Factor factor = factorValueWriteSupport.getFactorByCode(request.getFactorCode());
        String targetType = factorValueWriteSupport.normalizeTargetType(request.getTargetType());
        int successCount = 0;
        List<String> errors = new ArrayList<>();
        for (int i = 0; i < request.getItems().size(); i++) {
            FactorValueBatchSaveRequest.Item item = request.getItems().get(i);
            try {
                Long targetId = factorValueWriteSupport.resolveTargetId(targetType, item.getTargetCode());
                factorValueWriteSupport.upsert(factor.getId(), targetType, targetId, item.getValueDate(), item.getFactorValue());
                successCount++;
            } catch (Exception ex) {
                errors.add("line=" + (i + 1) + ", targetCode=" + item.getTargetCode() + ", reason=" + ex.getMessage());
            }
        }
        return FactorBatchResultResponse.builder()
                .batchNo("BATCH-" + factor.getFactorCode() + "-" + System.currentTimeMillis())
                .totalCount(request.getItems().size())
                .successCount(successCount)
                .failCount(errors.size())
                .errorMessages(errors.stream().limit(20).toList())
                .build();
    }

    @Override
    public FactorChartResponse getFactorChart(Long factorId, String targetType, Long targetId, LocalDate startDate, LocalDate endDate, Integer days) {
        Factor factor = ensureFactorExists(factorId);
        if (!StringUtils.hasText(targetType)) {
            throw new BusinessException(400, "targetType cannot be blank");
        }
        if (targetId == null) {
            throw new BusinessException(400, "targetId cannot be null");
        }
        LambdaQueryWrapper<FactorValue> wrapper = new LambdaQueryWrapper<FactorValue>()
                .eq(FactorValue::getFactorId, factorId)
                .eq(FactorValue::getTargetType, factorValueWriteSupport.normalizeTargetType(targetType))
                .eq(FactorValue::getTargetId, targetId);
        if (startDate != null && endDate != null) {
            if (endDate.isBefore(startDate)) {
                throw new BusinessException(400, "结束日期不能早于开始日期");
            }
            wrapper.ge(FactorValue::getValueDate, startDate).le(FactorValue::getValueDate, endDate).orderByAsc(FactorValue::getValueDate);
        } else {
            wrapper.orderByDesc(FactorValue::getValueDate).last("LIMIT " + normalizeDays(days));
        }
        List<FactorChartResponse.Point> points = new ArrayList<>(factorValueMapper.selectList(wrapper).stream()
                .map(this::toPoint)
                .toList());
        points.sort(Comparator.comparing(FactorChartResponse.Point::getDate));

        FactorChartResponse response = new FactorChartResponse();
        response.setFactorId(factorId);
        response.setFactorName(factor.getFactorName());
        response.setTargetType(factorValueWriteSupport.normalizeTargetType(targetType));
        response.setTargetId(targetId);
        response.setSeries(points);
        return response;
    }

    @Override
    public FactorDistributionResponse getFactorDistribution(Long factorId, String targetType, LocalDate valueDate, Integer bucketCount) {
        Factor factor = ensureFactorExists(factorId);
        int buckets = bucketCount == null || bucketCount < 1 ? 10 : Math.min(bucketCount, 50);
        LocalDate effectiveDate = valueDate == null ? latestValueDate(factorId, targetType) : valueDate;
        List<FactorValue> values = queryDistributionValues(factorId, targetType, effectiveDate);
        FactorDistributionResponse response = new FactorDistributionResponse();
        response.setFactorId(factorId);
        response.setFactorName(factor.getFactorName());
        response.setValueDate(effectiveDate);
        response.setBuckets(buildBuckets(values, buckets));
        return response;
    }

    @Override
    public List<FundFactorProfileResponse> listFundFactors(Long fundId) {
        Fund fund = fundMapper.selectById(fundId);
        if (fund == null) {
            throw new BusinessException(404, "基金不存在");
        }
        List<FactorValue> values = factorValueMapper.selectList(new LambdaQueryWrapper<FactorValue>()
                .eq(FactorValue::getTargetType, "FUND")
                .eq(FactorValue::getTargetId, fundId)
                .orderByDesc(FactorValue::getValueDate)
                .orderByAsc(FactorValue::getFactorId));
        Map<Long, FactorValue> latestByFactor = new LinkedHashMap<>();
        for (FactorValue value : values) {
            latestByFactor.putIfAbsent(value.getFactorId(), value);
        }
        if (latestByFactor.isEmpty()) {
            return List.of();
        }
        List<Factor> factors = factorMapper.selectBatchIds(latestByFactor.keySet());
        Map<Long, Factor> factorMap = new LinkedHashMap<>();
        factors.forEach(factor -> factorMap.put(factor.getId(), factor));
        return latestByFactor.values().stream()
                .map(value -> toFundFactorProfile(value, factorMap.get(value.getFactorId())))
                .filter(item -> item.getFactorId() != null)
                .toList();
    }

    private Factor ensureFactorExists(Long factorId) {
        Factor factor = factorMapper.selectById(factorId);
        if (factor == null) {
            throw new BusinessException(404, "因子不存在");
        }
        return factor;
    }

    private LocalDate latestValueDate(Long factorId, String targetType) {
        LambdaQueryWrapper<FactorValue> wrapper = new LambdaQueryWrapper<FactorValue>()
                .eq(FactorValue::getFactorId, factorId)
                .orderByDesc(FactorValue::getValueDate)
                .last("LIMIT 1");
        if (StringUtils.hasText(targetType)) {
            wrapper.eq(FactorValue::getTargetType, factorValueWriteSupport.normalizeTargetType(targetType));
        }
        FactorValue latest = factorValueMapper.selectOne(wrapper);
        return latest == null ? null : latest.getValueDate();
    }

    private List<FactorValue> queryDistributionValues(Long factorId, String targetType, LocalDate valueDate) {
        if (valueDate == null) {
            return List.of();
        }
        LambdaQueryWrapper<FactorValue> wrapper = new LambdaQueryWrapper<FactorValue>()
                .eq(FactorValue::getFactorId, factorId)
                .eq(FactorValue::getValueDate, valueDate);
        if (StringUtils.hasText(targetType)) {
            wrapper.eq(FactorValue::getTargetType, factorValueWriteSupport.normalizeTargetType(targetType));
        }
        return factorValueMapper.selectList(wrapper);
    }

    private List<FactorDistributionResponse.Bucket> buildBuckets(List<FactorValue> values, int bucketCount) {
        if (values.isEmpty()) {
            return List.of();
        }
        BigDecimal min = values.stream().map(FactorValue::getFactorValue).min(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        BigDecimal max = values.stream().map(FactorValue::getFactorValue).max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        if (min.compareTo(max) == 0) {
            FactorDistributionResponse.Bucket bucket = new FactorDistributionResponse.Bucket();
            bucket.setName(min.toPlainString());
            bucket.setCount((long) values.size());
            return List.of(bucket);
        }
        BigDecimal step = max.subtract(min).divide(BigDecimal.valueOf(bucketCount), 6, RoundingMode.UP);
        List<FactorDistributionResponse.Bucket> buckets = new ArrayList<>();
        long[] counts = new long[bucketCount];
        for (FactorValue value : values) {
            int index = value.getFactorValue().subtract(min).divide(step, 0, RoundingMode.DOWN).intValue();
            if (index >= bucketCount) {
                index = bucketCount - 1;
            }
            counts[index]++;
        }
        for (int i = 0; i < bucketCount; i++) {
            BigDecimal start = min.add(step.multiply(BigDecimal.valueOf(i)));
            BigDecimal end = i == bucketCount - 1 ? max : start.add(step);
            FactorDistributionResponse.Bucket bucket = new FactorDistributionResponse.Bucket();
            bucket.setName(start.setScale(4, RoundingMode.HALF_UP).toPlainString() + "-" + end.setScale(4, RoundingMode.HALF_UP).toPlainString());
            bucket.setCount(counts[i]);
            buckets.add(bucket);
        }
        return buckets;
    }

    private FactorChartResponse.Point toPoint(FactorValue value) {
        FactorChartResponse.Point point = new FactorChartResponse.Point();
        point.setDate(value.getValueDate());
        point.setValue(value.getFactorValue());
        return point;
    }

    private FundFactorProfileResponse toFundFactorProfile(FactorValue value, Factor factor) {
        FundFactorProfileResponse response = new FundFactorProfileResponse();
        if (factor == null) {
            return response;
        }
        response.setFactorId(factor.getId());
        response.setFactorCode(factor.getFactorCode());
        response.setFactorName(factor.getFactorName());
        response.setFactorCategory(factor.getFactorCategory());
        response.setValueUnit(factor.getValueUnit());
        response.setValueDate(value.getValueDate());
        response.setFactorValue(value.getFactorValue());
        return response;
    }

    private int normalizeDays(Integer days) {
        if (days == null || days <= 0) {
            return DEFAULT_DAYS;
        }
        return Math.min(days, 3650);
    }
}
