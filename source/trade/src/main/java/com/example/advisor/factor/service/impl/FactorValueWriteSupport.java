package com.example.advisor.factor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.factor.entity.Factor;
import com.example.advisor.factor.entity.FactorValue;
import com.example.advisor.factor.mapper.FactorMapper;
import com.example.advisor.factor.mapper.FactorValueMapper;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.entity.FundCompany;
import com.example.advisor.fund.entity.FundManager;
import com.example.advisor.fund.mapper.FundCompanyMapper;
import com.example.advisor.fund.mapper.FundManagerMapper;
import com.example.advisor.fund.mapper.FundMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

@Component
@RequiredArgsConstructor
class FactorValueWriteSupport {

    private final FactorMapper factorMapper;
    private final FactorValueMapper factorValueMapper;
    private final FundMapper fundMapper;
    private final FundManagerMapper fundManagerMapper;
    private final FundCompanyMapper fundCompanyMapper;

    Factor getFactorByCode(String factorCode) {
        Factor factor = factorMapper.selectOne(new LambdaQueryWrapper<Factor>()
                .eq(Factor::getFactorCode, factorCode)
                .last("LIMIT 1"));
        if (factor == null) {
            throw new BusinessException(400, "因子编码不存在: " + factorCode);
        }
        return factor;
    }

    Long resolveTargetId(String targetType, String targetCode) {
        String normalizedType = normalizeTargetType(targetType);
        return switch (normalizedType) {
            case "FUND" -> resolveFundId(targetCode);
            case "MANAGER" -> resolveManagerId(targetCode);
            case "COMPANY" -> resolveCompanyId(targetCode);
            default -> throw new BusinessException(400, "暂不支持的目标类型: " + targetType);
        };
    }

    FactorValue upsert(Long factorId, String targetType, Long targetId, LocalDate valueDate, BigDecimal value) {
        return upsert(factorId, targetType, targetId, valueDate, value, null);
    }

    FactorValue upsert(Long factorId, String targetType, Long targetId, LocalDate valueDate, BigDecimal value, String sourceBatch) {
        String normalizedType = normalizeTargetType(targetType);
        FactorValue existing = factorValueMapper.selectOne(new LambdaQueryWrapper<FactorValue>()
                .eq(FactorValue::getFactorId, factorId)
                .eq(FactorValue::getTargetType, normalizedType)
                .eq(FactorValue::getTargetId, targetId)
                .eq(FactorValue::getValueDate, valueDate)
                .last("LIMIT 1"));
        if (existing == null) {
            FactorValue factorValue = new FactorValue();
            factorValue.setFactorId(factorId);
            factorValue.setTargetType(normalizedType);
            factorValue.setTargetId(targetId);
            factorValue.setValueDate(valueDate);
            factorValue.setFactorValue(value);
            factorValue.setSourceBatch(sourceBatch);
            factorValueMapper.insert(factorValue);
            return factorValue;
        }
        existing.setFactorValue(value);
        if (sourceBatch != null) {
            existing.setSourceBatch(sourceBatch);
        }
        factorValueMapper.updateById(existing);
        return existing;
    }

    FactorValue latestValueOnOrBefore(Long factorId, String targetType, Long targetId, LocalDate valueDate) {
        return factorValueMapper.selectOne(new LambdaQueryWrapper<FactorValue>()
                .eq(FactorValue::getFactorId, factorId)
                .eq(FactorValue::getTargetType, normalizeTargetType(targetType))
                .eq(FactorValue::getTargetId, targetId)
                .le(FactorValue::getValueDate, valueDate)
                .orderByDesc(FactorValue::getValueDate)
                .last("LIMIT 1"));
    }

    String normalizeTargetType(String targetType) {
        if (targetType == null) {
            throw new BusinessException(400, "targetType cannot be blank");
        }
        return targetType.trim().toUpperCase(Locale.ROOT);
    }

    private Long resolveFundId(String targetCode) {
        Fund fund = fundMapper.selectOne(new LambdaQueryWrapper<Fund>()
                .eq(Fund::getFundCode, targetCode)
                .last("LIMIT 1"));
        if (fund == null) {
            throw new BusinessException(400, "基金编码不存在: " + targetCode);
        }
        return fund.getId();
    }

    private Long resolveManagerId(String targetCode) {
        FundManager manager = fundManagerMapper.selectOne(new LambdaQueryWrapper<FundManager>()
                .eq(FundManager::getManagerCode, targetCode)
                .last("LIMIT 1"));
        if (manager == null) {
            throw new BusinessException(400, "基金经理编码不存在: " + targetCode);
        }
        return manager.getId();
    }

    private Long resolveCompanyId(String targetCode) {
        FundCompany company = fundCompanyMapper.selectOne(new LambdaQueryWrapper<FundCompany>()
                .eq(FundCompany::getCompanyCode, targetCode)
                .last("LIMIT 1"));
        if (company == null) {
            throw new BusinessException(400, "基金公司编码不存在: " + targetCode);
        }
        return company.getId();
    }
}
