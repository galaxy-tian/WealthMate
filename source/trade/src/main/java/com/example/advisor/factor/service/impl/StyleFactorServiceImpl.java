package com.example.advisor.factor.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.factor.dto.FactorBatchResultResponse;
import com.example.advisor.factor.dto.StyleFactorQueryRequest;
import com.example.advisor.factor.dto.StyleFactorItemResponse;
import com.example.advisor.factor.dto.StyleFactorItemSaveRequest;
import com.example.advisor.factor.dto.StyleFactorResponse;
import com.example.advisor.factor.dto.StyleFactorSaveRequest;
import com.example.advisor.factor.entity.DerivedFactor;
import com.example.advisor.factor.entity.Factor;
import com.example.advisor.factor.entity.StyleFactor;
import com.example.advisor.factor.entity.StyleFactorItem;
import com.example.advisor.factor.mapper.DerivedFactorMapper;
import com.example.advisor.factor.mapper.FactorMapper;
import com.example.advisor.factor.mapper.StyleFactorMapper;
import com.example.advisor.factor.mapper.StyleFactorItemMapper;
import com.example.advisor.factor.service.StyleProfileService;
import com.example.advisor.factor.service.StyleFactorService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class StyleFactorServiceImpl implements StyleFactorService {

    private final StyleFactorMapper styleFactorMapper;
    private final StyleFactorItemMapper styleFactorItemMapper;
    private final FactorMapper factorMapper;
    private final DerivedFactorMapper derivedFactorMapper;
    private final StyleProfileService styleProfileService;

    @Override
    public PageResult<StyleFactorResponse> searchStyleFactors(StyleFactorQueryRequest request) {
        Page<StyleFactor> page = styleFactorMapper.selectPage(
                new Page<>(normalizePageNo(request.getPageNo()), normalizePageSize(request.getPageSize())),
                buildQuery(request)
        );
        return PageResult.<StyleFactorResponse>builder()
                .records(page.getRecords().stream().map(this::toResponse).toList())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    public StyleFactorResponse getStyleFactor(Long id) {
        return toResponse(getExisting(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createStyleFactor(StyleFactorSaveRequest request) {
        ensureUnique(request.getStyleCode(), null);
        StyleFactor styleFactor = new StyleFactor();
        fillStyleFactor(styleFactor, request);
        styleFactorMapper.insert(styleFactor);
        replaceItems(styleFactor.getId(), normalizeItems(request));
        return styleFactor.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStyleFactor(Long id, StyleFactorSaveRequest request) {
        StyleFactor styleFactor = getExisting(id);
        ensureUnique(request.getStyleCode(), id);
        fillStyleFactor(styleFactor, request);
        styleFactorMapper.updateById(styleFactor);
        replaceItems(id, normalizeItems(request));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, String status) {
        StyleFactor styleFactor = getExisting(id);
        if (!StringUtils.hasText(status)) {
            throw new BusinessException(400, "状态不能为空");
        }
        styleFactor.setStatus(status.trim().toUpperCase());
        styleFactorMapper.updateById(styleFactor);
    }

    @Override
    public FactorBatchResultResponse calculateStyleFactor(Long id) {
        getExisting(id);
        return styleProfileService.calculateProfiles(LocalDate.now());
    }

    private LambdaQueryWrapper<StyleFactor> buildQuery(StyleFactorQueryRequest request) {
        LambdaQueryWrapper<StyleFactor> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(request.getKeyword())) {
            wrapper.and(q -> q.like(StyleFactor::getStyleName, SearchText.likeLiteral(request.getKeyword()))
                    .or().like(StyleFactor::getStyleCode, SearchText.likeLiteral(request.getKeyword())));
        }
        if (StringUtils.hasText(request.getStyleName())) {
            wrapper.like(StyleFactor::getStyleName, SearchText.likeLiteral(request.getStyleName()));
        }
        if (request.getFactorId() != null) {
            wrapper.eq(StyleFactor::getFactorId, request.getFactorId());
        }
        if (StringUtils.hasText(request.getStatus())) {
            wrapper.eq(StyleFactor::getStatus, request.getStatus());
        }
        wrapper.orderByDesc(StyleFactor::getId);
        return wrapper;
    }

    private StyleFactor getExisting(Long id) {
        StyleFactor styleFactor = styleFactorMapper.selectById(id);
        if (styleFactor == null) {
            throw new BusinessException(404, "风格因子不存在");
        }
        return styleFactor;
    }

    private void ensureUnique(String styleCode, Long excludeId) {
        LambdaQueryWrapper<StyleFactor> wrapper = new LambdaQueryWrapper<StyleFactor>()
                .eq(StyleFactor::getStyleCode, styleCode);
        if (excludeId != null) {
            wrapper.ne(StyleFactor::getId, excludeId);
        }
        if (styleFactorMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(400, "风格因子编码已存在");
        }
    }

    private void fillStyleFactor(StyleFactor styleFactor, StyleFactorSaveRequest request) {
        styleFactor.setStyleCode(request.getStyleCode().trim().toUpperCase(Locale.ROOT));
        styleFactor.setStyleName(request.getStyleName().trim());
        styleFactor.setStyleDesc(request.getStyleDesc());
        styleFactor.setDisplayOrder(request.getDisplayOrder());
        styleFactor.setFactorId(request.getFactorId());
        styleFactor.setWeight(request.getWeight() == null ? BigDecimal.ZERO : request.getWeight());
        styleFactor.setThresholdValue(request.getThresholdValue());
        styleFactor.setStatus(StringUtils.hasText(request.getStatus()) ? request.getStatus().trim().toUpperCase() : "ACTIVE");
    }

    private List<StyleFactorItemSaveRequest> normalizeItems(StyleFactorSaveRequest request) {
        if (!CollectionUtils.isEmpty(request.getItems())) {
            return request.getItems();
        }
        if (request.getFactorId() == null) {
            return List.of();
        }
        StyleFactorItemSaveRequest item = new StyleFactorItemSaveRequest();
        item.setBaseFactorId(request.getFactorId());
        item.setSourceType("BASE");
        item.setDirection("POSITIVE");
        item.setWeight(request.getWeight() == null ? BigDecimal.valueOf(100) : request.getWeight());
        return List.of(item);
    }

    private void replaceItems(Long styleFactorId, List<StyleFactorItemSaveRequest> items) {
        styleFactorItemMapper.delete(new LambdaQueryWrapper<StyleFactorItem>()
                .eq(StyleFactorItem::getStyleFactorId, styleFactorId));
        for (StyleFactorItemSaveRequest request : items) {
            StyleFactorItem item = new StyleFactorItem();
            item.setStyleFactorId(styleFactorId);
            item.setSourceType(StringUtils.hasText(request.getSourceType()) ? request.getSourceType().trim().toUpperCase(Locale.ROOT) : "BASE");
            item.setDirection(StringUtils.hasText(request.getDirection()) ? request.getDirection().trim().toUpperCase(Locale.ROOT) : "POSITIVE");
            item.setWeight(request.getWeight() == null ? BigDecimal.ZERO : request.getWeight());
            if ("DERIVED".equals(item.getSourceType())) {
                if (request.getDerivedFactorId() == null || derivedFactorMapper.selectById(request.getDerivedFactorId()) == null) {
                    throw new BusinessException(400, "衍生因子不存在");
                }
                item.setDerivedFactorId(request.getDerivedFactorId());
            } else {
                if (request.getBaseFactorId() == null || factorMapper.selectById(request.getBaseFactorId()) == null) {
                    throw new BusinessException(400, "基础因子不存在");
                }
                item.setBaseFactorId(request.getBaseFactorId());
            }
            styleFactorItemMapper.insert(item);
        }
    }

    private StyleFactorResponse toResponse(StyleFactor styleFactor) {
        Factor factor = factorMapper.selectById(styleFactor.getFactorId());
        StyleFactorResponse response = new StyleFactorResponse();
        response.setStyleFactorId(styleFactor.getId());
        response.setStyleCode(styleFactor.getStyleCode());
        response.setStyleName(styleFactor.getStyleName());
        response.setStyleDesc(styleFactor.getStyleDesc());
        response.setDisplayOrder(styleFactor.getDisplayOrder());
        response.setFactorId(styleFactor.getFactorId());
        response.setFactorCode(factor == null ? null : factor.getFactorCode());
        response.setFactorName(factor == null ? null : factor.getFactorName());
        response.setWeight(styleFactor.getWeight());
        response.setThresholdValue(styleFactor.getThresholdValue());
        List<StyleFactorItemResponse> items = listItemResponses(styleFactor.getId());
        response.setItems(items);
        response.setFactorCount(items.size());
        response.setFundCount(styleFactorMapper.countFunds(styleFactor.getId()));
        response.setStatus(styleFactor.getStatus());
        response.setCreatedAt(styleFactor.getCreatedAt());
        response.setUpdatedAt(styleFactor.getUpdatedAt());
        return response;
    }

    private List<StyleFactorItemResponse> listItemResponses(Long styleFactorId) {
        List<StyleFactorItemResponse> responses = new ArrayList<>();
        for (StyleFactorItem item : styleFactorItemMapper.selectList(new LambdaQueryWrapper<StyleFactorItem>()
                .eq(StyleFactorItem::getStyleFactorId, styleFactorId)
                .orderByAsc(StyleFactorItem::getId))) {
            StyleFactorItemResponse response = new StyleFactorItemResponse();
            response.setItemId(item.getId());
            response.setBaseFactorId(item.getBaseFactorId());
            response.setDerivedFactorId(item.getDerivedFactorId());
            response.setSourceType(item.getSourceType());
            response.setDirection(item.getDirection());
            response.setWeight(item.getWeight());
            if ("DERIVED".equalsIgnoreCase(item.getSourceType())) {
                DerivedFactor derived = derivedFactorMapper.selectById(item.getDerivedFactorId());
                response.setSourceCode(derived == null ? null : derived.getFactorCode());
                response.setSourceName(derived == null ? null : derived.getFactorName());
            } else {
                Factor base = factorMapper.selectById(item.getBaseFactorId());
                response.setSourceCode(base == null ? null : base.getFactorCode());
                response.setSourceName(base == null ? null : base.getFactorName());
            }
            responses.add(response);
        }
        return responses;
    }

    private long normalizePageNo(Integer pageNo) {
        return pageNo == null || pageNo < 1 ? 1 : pageNo;
    }

    private long normalizePageSize(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 200);
    }
}
