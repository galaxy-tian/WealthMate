package com.example.advisor.factor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.factor.dto.DerivedFactorCalculateRequest;
import com.example.advisor.factor.dto.DerivedFactorCreateRequest;
import com.example.advisor.factor.dto.DerivedFactorItemResponse;
import com.example.advisor.factor.dto.DerivedFactorItemSaveRequest;
import com.example.advisor.factor.dto.DerivedFactorItemsUpdateRequest;
import com.example.advisor.factor.dto.FactorBatchResultResponse;
import com.example.advisor.factor.dto.FactorCreateRequest;
import com.example.advisor.factor.dto.FactorQueryRequest;
import com.example.advisor.factor.dto.FactorResponse;
import com.example.advisor.factor.entity.DerivedFactorItem;
import com.example.advisor.factor.entity.Factor;
import com.example.advisor.factor.entity.FactorValue;
import com.example.advisor.factor.mapper.DerivedFactorItemMapper;
import com.example.advisor.factor.mapper.FactorMapper;
import com.example.advisor.factor.mapper.FactorValueMapper;
import com.example.advisor.factor.service.DerivedFactorService;
import com.example.advisor.factor.service.FactorService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FactorServiceImpl implements FactorService {

    private final FactorMapper factorMapper;
    private final DerivedFactorItemMapper derivedFactorItemMapper;
    private final FactorValueMapper factorValueMapper;
    private final FactorValueWriteSupport factorValueWriteSupport;
    private final DerivedFactorService derivedFactorService;

    @Override
    public PageResult<FactorResponse> searchFactors(FactorQueryRequest request) {
        Page<FactorResponse> page = new Page<>(request.getPageNo(), request.getPageSize());
        Page<FactorResponse> resultPage = factorMapper.selectFactorPage(page, request);
        return PageResult.<FactorResponse>builder()
                .records(resultPage.getRecords())
                .total(resultPage.getTotal())
                .pageNo(resultPage.getCurrent())
                .pageSize(resultPage.getSize())
                .build();
    }

    @Override
    public FactorResponse getFactorDetail(Long factorId) {
        FactorResponse factor = factorMapper.selectFactorDetail(factorId);
        if (factor == null) {
            throw new BusinessException(404, "因子不存在");
        }
        return factor;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createFactor(FactorCreateRequest request) {
        validateCreateFactorRequest(request);
        String factorCode = request.getFactorCode().trim();
        assertFactorCodeNotDuplicated(factorCode);

        Factor factor = new Factor();
        factor.setFactorCode(factorCode);
        factor.setFactorName(request.getFactorName().trim());
        factor.setFactorType(request.getFactorType().trim().toUpperCase(Locale.ROOT));
        factor.setFactorCategory(normalizeOptionalUpper(request.getFactorCategory(), "RETURN"));
        factor.setTargetType(request.getTargetType().trim().toUpperCase(Locale.ROOT));
        factor.setSourceType(request.getSourceType().trim().toUpperCase(Locale.ROOT));
        factor.setDataSource(trimToDefault(request.getDataSource(), "人工维护"));
        factor.setValueUnit(trimToDefault(request.getValueUnit(), "小数"));
        factor.setCalculationFrequency(trimToDefault(request.getCalculationFrequency(), "月频"));
        factor.setFormula(trimToNull(request.getFormula()));
        factor.setDescription(trimToNull(request.getDescription()));
        factor.setApplicableScope(trimToDefault(request.getApplicableScope(), "基金研究与组合构建"));
        factor.setStatus("ACTIVE");

        insertFactorWithDuplicateKeyProtection(factor, "因子创建失败");
        return factor.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createDerivedFactor(DerivedFactorCreateRequest request) {
        return derivedFactorService.create(request);
    }

    @Deprecated
    @Transactional(rollbackFor = Exception.class)
    public Long createDerivedFactorLegacy(DerivedFactorCreateRequest request) {
        validateDerivedFactorRequest(request);
        String factorCode = request.getFactorCode().trim();
        assertFactorCodeNotDuplicated(factorCode);
        List<DerivedFactorItemSaveRequest> items = normalizeDerivedItems(request);
        validateDerivedItems(null, items);

        Factor factor = new Factor();
        factor.setFactorCode(factorCode);
        factor.setFactorName(request.getFactorName().trim());
        factor.setFactorType("DERIVED");
        factor.setFactorCategory("SCORE");
        factor.setTargetType(request.getTargetType().trim().toUpperCase(Locale.ROOT));
        factor.setSourceType("DERIVED");
        factor.setDataSource("内部计算");
        factor.setValueUnit("评分");
        factor.setCalculationFrequency("月频");
        factor.setFormula(request.getFormula().trim());
        factor.setDescription(trimToNull(request.getDescription()));
        factor.setApplicableScope("基金筛选与研究排序");
        factor.setStatus("ACTIVE");

        insertFactorWithDuplicateKeyProtection(factor, "衍生因子创建失败");
        replaceDerivedItems(factor.getId(), items);
        return factor.getId();
    }

    @Override
    public List<DerivedFactorItemResponse> listDerivedItems(Long factorId) {
        ensureDerivedFactor(factorId);
        return derivedFactorItemMapper.selectList(new LambdaQueryWrapper<DerivedFactorItem>()
                        .eq(DerivedFactorItem::getDerivedFactorId, factorId)
                        .orderByAsc(DerivedFactorItem::getSortNo)
                        .orderByAsc(DerivedFactorItem::getId))
                .stream()
                .map(this::toDerivedItemResponse)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateDerivedItems(Long factorId, DerivedFactorItemsUpdateRequest request) {
        ensureDerivedFactor(factorId);
        validateDerivedItems(factorId, request.getItems());
        replaceDerivedItems(factorId, request.getItems());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FactorBatchResultResponse calculateDerivedFactor(Long factorId, DerivedFactorCalculateRequest request) {
        Factor factor = ensureDerivedFactor(factorId);
        List<DerivedFactorItem> items = derivedFactorItemMapper.selectList(new LambdaQueryWrapper<DerivedFactorItem>()
                .eq(DerivedFactorItem::getDerivedFactorId, factorId)
                .orderByAsc(DerivedFactorItem::getSortNo)
                .orderByAsc(DerivedFactorItem::getId));
        if (items.isEmpty()) {
            throw new BusinessException(400, "衍生因子未配置组成项");
        }
        String targetType = factorValueWriteSupport.normalizeTargetType(request.getTargetType());
        List<Long> targetIds = resolveTargetIds(items, targetType, request.getTargetIds());
        if (targetIds.isEmpty()) {
            throw new BusinessException(400, "没有可计算的目标对象");
        }

        int successCount = 0;
        List<String> errors = new ArrayList<>();
        for (Long targetId : targetIds) {
            BigDecimal total = BigDecimal.ZERO;
            boolean missing = false;
            for (DerivedFactorItem item : items) {
                FactorValue baseValue = factorValueWriteSupport.latestValueOnOrBefore(item.getFactorId(), targetType, targetId, request.getValueDate());
                if (baseValue == null) {
                    errors.add("targetId=" + targetId + " 缺少基础因子值 factorId=" + item.getFactorId());
                    missing = true;
                    break;
                }
                total = total.add(baseValue.getFactorValue().multiply(item.getWeight()));
            }
            if (!missing) {
                factorValueWriteSupport.upsert(factor.getId(), targetType, targetId, request.getValueDate(), total.setScale(6, RoundingMode.HALF_UP));
                successCount++;
            }
        }
        return FactorBatchResultResponse.builder()
                .batchNo("CALC-" + factorId + "-" + request.getValueDate())
                .totalCount(targetIds.size())
                .successCount(successCount)
                .failCount(errors.size())
                .errorMessages(errors.stream().limit(20).toList())
                .build();
    }

    private void validateCreateFactorRequest(FactorCreateRequest request) {
        if (!StringUtils.hasText(request.getFactorCode())) {
            throw new BusinessException(400, "factorCode cannot be blank");
        }
        if (!StringUtils.hasText(request.getFactorName())) {
            throw new BusinessException(400, "factorName cannot be blank");
        }
        if (!StringUtils.hasText(request.getFactorType())) {
            throw new BusinessException(400, "factorType cannot be blank");
        }
        if (!StringUtils.hasText(request.getTargetType())) {
            throw new BusinessException(400, "targetType cannot be blank");
        }
        if (!StringUtils.hasText(request.getSourceType())) {
            throw new BusinessException(400, "sourceType cannot be blank");
        }
    }

    private void validateDerivedFactorRequest(DerivedFactorCreateRequest request) {
        if (!StringUtils.hasText(request.getFactorCode())) {
            throw new BusinessException(400, "factorCode cannot be blank");
        }
        if (!StringUtils.hasText(request.getFactorName())) {
            throw new BusinessException(400, "factorName cannot be blank");
        }
        if (!StringUtils.hasText(request.getTargetType())) {
            throw new BusinessException(400, "targetType cannot be blank");
        }
        if (!StringUtils.hasText(request.getFormula())) {
            throw new BusinessException(400, "formula cannot be blank");
        }
        if (CollectionUtils.isEmpty(request.getItems()) && CollectionUtils.isEmpty(request.getComponentFactorIds())) {
            throw new BusinessException(400, "items cannot be empty");
        }
    }

    private List<DerivedFactorItemSaveRequest> normalizeDerivedItems(DerivedFactorCreateRequest request) {
        if (!CollectionUtils.isEmpty(request.getItems())) {
            return request.getItems();
        }
        List<Long> factorIds = request.getComponentFactorIds().stream().distinct().toList();
        BigDecimal average = BigDecimal.ONE.divide(BigDecimal.valueOf(factorIds.size()), 6, RoundingMode.DOWN);
        BigDecimal assigned = BigDecimal.ZERO;
        List<DerivedFactorItemSaveRequest> items = new ArrayList<>();
        for (int i = 0; i < factorIds.size(); i++) {
            DerivedFactorItemSaveRequest item = new DerivedFactorItemSaveRequest();
            item.setFactorId(factorIds.get(i));
            item.setSortNo(i);
            if (i == factorIds.size() - 1) {
                item.setWeight(BigDecimal.ONE.subtract(assigned));
            } else {
                item.setWeight(average);
                assigned = assigned.add(average);
            }
            items.add(item);
        }
        return items;
    }

    private void validateDerivedItems(Long derivedFactorId, List<DerivedFactorItemSaveRequest> items) {
        if (CollectionUtils.isEmpty(items)) {
            throw new BusinessException(400, "items cannot be empty");
        }
        List<Long> factorIds = items.stream().map(DerivedFactorItemSaveRequest::getFactorId).distinct().toList();
        if (derivedFactorId != null && factorIds.contains(derivedFactorId)) {
            throw new BusinessException(400, "衍生因子不能直接引用自身");
        }
        validateFactorIdsExist(factorIds);
        BigDecimal weightSum = items.stream()
                .map(DerivedFactorItemSaveRequest::getWeight)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (weightSum.compareTo(BigDecimal.ONE) != 0) {
            throw new BusinessException(400, "组成因子权重之和必须等于1");
        }
    }

    private void replaceDerivedItems(Long derivedFactorId, List<DerivedFactorItemSaveRequest> items) {
        derivedFactorItemMapper.delete(new LambdaQueryWrapper<DerivedFactorItem>()
                .eq(DerivedFactorItem::getDerivedFactorId, derivedFactorId));
        int index = 0;
        for (DerivedFactorItemSaveRequest request : items) {
            DerivedFactorItem item = new DerivedFactorItem();
            item.setDerivedFactorId(derivedFactorId);
            item.setFactorId(request.getFactorId());
            item.setWeight(request.getWeight());
            item.setSortNo(request.getSortNo() == null ? index : request.getSortNo());
            derivedFactorItemMapper.insert(item);
            index++;
        }
    }

    private Factor ensureDerivedFactor(Long factorId) {
        Factor factor = factorMapper.selectById(factorId);
        if (factor == null) {
            throw new BusinessException(404, "因子不存在");
        }
        if (!"DERIVED".equalsIgnoreCase(factor.getSourceType()) && !"DERIVED".equalsIgnoreCase(factor.getFactorType())) {
            throw new BusinessException(400, "当前因子不是衍生因子");
        }
        return factor;
    }

    private List<Long> resolveTargetIds(List<DerivedFactorItem> items, String targetType, List<Long> requestTargetIds) {
        if (!CollectionUtils.isEmpty(requestTargetIds)) {
            return requestTargetIds.stream().distinct().toList();
        }
        Set<Long> targetIds = new LinkedHashSet<>();
        for (DerivedFactorItem item : items) {
            factorValueMapper.selectList(new LambdaQueryWrapper<FactorValue>()
                            .eq(FactorValue::getFactorId, item.getFactorId())
                            .eq(FactorValue::getTargetType, targetType))
                    .forEach(value -> targetIds.add(value.getTargetId()));
        }
        return new ArrayList<>(targetIds);
    }

    private void assertFactorCodeNotDuplicated(String factorCode) {
        long count = factorMapper.selectCount(new LambdaQueryWrapper<Factor>()
                .eq(Factor::getFactorCode, factorCode));
        if (count > 0) {
            throw new BusinessException(400, "因子编码已存在");
        }
    }

    private void validateFactorIdsExist(List<Long> factorIds) {
        List<Long> distinctIds = factorIds.stream().distinct().toList();
        List<Factor> factors = factorMapper.selectBatchIds(distinctIds);
        Set<Long> existingIds = factors.stream().map(Factor::getId).collect(Collectors.toSet());
        List<Long> missingIds = distinctIds.stream()
                .filter(id -> !existingIds.contains(id))
                .toList();
        if (!missingIds.isEmpty()) {
            throw new BusinessException(400, "componentFactorIds contains non-existent factors: " + missingIds);
        }
    }

    private DerivedFactorItemResponse toDerivedItemResponse(DerivedFactorItem item) {
        Factor factor = factorMapper.selectById(item.getFactorId());
        DerivedFactorItemResponse response = new DerivedFactorItemResponse();
        response.setItemId(item.getId());
        response.setDerivedFactorId(item.getDerivedFactorId());
        response.setFactorId(item.getFactorId());
        response.setFactorCode(factor == null ? null : factor.getFactorCode());
        response.setFactorName(factor == null ? null : factor.getFactorName());
        response.setWeight(item.getWeight());
        response.setSortNo(item.getSortNo());
        response.setCreatedAt(item.getCreatedAt());
        return response;
    }

    private void insertFactorWithDuplicateKeyProtection(Factor factor, String failureMessage) {
        try {
            int insertCount = factorMapper.insert(factor);
            if (insertCount != 1 || factor.getId() == null) {
                throw new BusinessException(500, failureMessage);
            }
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException(400, "因子编码已存在");
        }
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String trimToDefault(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    private String normalizeOptionalUpper(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase(Locale.ROOT) : fallback;
    }
}
