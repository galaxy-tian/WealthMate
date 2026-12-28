package com.example.advisor.fund.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.dto.FundListResponse;
import com.example.advisor.fund.dto.FundManagerDetailResponse;
import com.example.advisor.fund.dto.FundManagerQueryRequest;
import com.example.advisor.fund.dto.FundManagerResponse;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.entity.FundCompany;
import com.example.advisor.fund.entity.FundManager;
import com.example.advisor.fund.entity.FundManagerRel;
import com.example.advisor.fund.entity.FundReturn;
import com.example.advisor.fund.entity.FundRiskMetric;
import com.example.advisor.fund.mapper.FundCompanyMapper;
import com.example.advisor.fund.mapper.FundManagerMapper;
import com.example.advisor.fund.mapper.FundManagerRelMapper;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.mapper.FundReturnMapper;
import com.example.advisor.fund.mapper.FundRiskMetricMapper;
import com.example.advisor.fund.service.FundManagerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class FundManagerServiceImpl implements FundManagerService {

    private final FundManagerMapper fundManagerMapper;
    private final FundManagerRelMapper fundManagerRelMapper;
    private final FundMapper fundMapper;
    private final FundCompanyMapper fundCompanyMapper;
    private final FundReturnMapper fundReturnMapper;
    private final FundRiskMetricMapper fundRiskMetricMapper;

    @Override
    public PageResult<FundManagerResponse> searchManagers(FundManagerQueryRequest request) {
        LambdaQueryWrapper<FundManager> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(request.getKeyword())) {
            String keyword = request.getKeyword().trim();
            wrapper.and(queryWrapper -> queryWrapper.like(FundManager::getManagerCode, SearchText.likeLiteral(keyword))
                    .or()
                    .like(FundManager::getManagerName, SearchText.likeLiteral(keyword))
                    .or()
                    .like(FundManager::getEducation, SearchText.likeLiteral(keyword))
                    .or()
                    .like(FundManager::getProfile, SearchText.likeLiteral(keyword)));
        }
        wrapper.orderByDesc(FundManager::getId);

        Page<FundManager> page = fundManagerMapper.selectPage(new Page<>(request.getPageNo(), request.getPageSize()), wrapper);
        List<FundManagerResponse> records = page.getRecords().stream()
                .map(this::toResponse)
                .toList();

        return PageResult.<FundManagerResponse>builder()
                .records(records)
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    public FundManagerDetailResponse getManagerDetail(Long managerId) {
        FundManager manager = fundManagerMapper.selectById(managerId);
        if (manager == null) {
            throw new BusinessException(404, "基金经理不存在");
        }
        List<FundManagerRel> relations = fundManagerRelMapper.selectList(new LambdaQueryWrapper<FundManagerRel>()
                .eq(FundManagerRel::getManagerId, managerId)
                .orderByDesc(FundManagerRel::getCurrentFlag)
                .orderByDesc(FundManagerRel::getStartDate));
        List<Long> fundIds = relations.stream().map(FundManagerRel::getFundId).distinct().toList();
        List<Fund> funds = fundIds.isEmpty() ? List.of() : fundMapper.selectBatchIds(fundIds);
        List<Long> currentFundIds = relations.stream()
                .filter(rel -> rel.getCurrentFlag() != null && rel.getCurrentFlag() == 1)
                .map(FundManagerRel::getFundId)
                .distinct()
                .toList();

        FundManagerDetailResponse response = new FundManagerDetailResponse();
        response.setManagerId(manager.getId());
        response.setManagerCode(manager.getManagerCode());
        response.setManagerName(manager.getManagerName());
        response.setEducation(manager.getEducation());
        response.setProfile(manager.getProfile());
        response.setQualificationDate(manager.getQualificationDate());
        response.setIntroduction(manager.getIntroduction());
        response.setManagedFundCount((long) fundIds.size());
        response.setEarliestStartDate(relations.stream().map(FundManagerRel::getStartDate).filter(Objects::nonNull).min(LocalDateTime::compareTo).orElse(null));
        response.setLatestEndDate(relations.stream().map(FundManagerRel::getEndDate).filter(Objects::nonNull).max(LocalDateTime::compareTo).orElse(null));
        response.setCurrentFunds(funds.stream().filter(fund -> currentFundIds.contains(fund.getId())).map(this::toFundListResponse).toList());
        response.setHistoricalFunds(funds.stream().map(this::toFundListResponse).toList());
        response.setAverageReturn1y(averageReturn1y(fundIds));
        response.setAverageMaxDrawdown(averageRiskMetric(fundIds, "MAX_DRAWDOWN"));
        response.setAverageSharpeRatio(averageRiskMetric(fundIds, "SHARPE_RATIO"));
        return response;
    }

    private BigDecimal averageReturn1y(List<Long> fundIds) {
        List<BigDecimal> values = fundIds.stream()
                .map(fundId -> fundReturnMapper.selectOne(new LambdaQueryWrapper<FundReturn>()
                        .eq(FundReturn::getFundId, fundId)
                        .orderByDesc(FundReturn::getReturnDate)
                        .last("LIMIT 1")))
                .filter(Objects::nonNull)
                .map(FundReturn::getReturn1y)
                .filter(Objects::nonNull)
                .toList();
        return average(values);
    }

    private BigDecimal averageRiskMetric(List<Long> fundIds, String metricType) {
        List<BigDecimal> values = fundIds.stream()
                .map(fundId -> fundRiskMetricMapper.selectOne(new LambdaQueryWrapper<FundRiskMetric>()
                        .eq(FundRiskMetric::getFundId, fundId)
                        .orderByDesc(FundRiskMetric::getMetricDate)
                        .last("LIMIT 1")))
                .filter(Objects::nonNull)
                .map(metric -> "MAX_DRAWDOWN".equals(metricType) ? metric.getMaxDrawdown() : metric.getSharpeRatio())
                .filter(Objects::nonNull)
                .toList();
        return average(values);
    }

    private BigDecimal average(List<BigDecimal> values) {
        if (values.isEmpty()) {
            return null;
        }
        BigDecimal total = values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return total.divide(BigDecimal.valueOf(values.size()), 6, RoundingMode.HALF_UP);
    }

    private FundListResponse toFundListResponse(Fund fund) {
        FundCompany company = fund.getCompanyId() == null ? null : fundCompanyMapper.selectById(fund.getCompanyId());
        FundListResponse response = new FundListResponse();
        response.setFundId(fund.getId());
        response.setFundCode(fund.getFundCode());
        response.setFundName(fund.getFundName());
        response.setFundType(fund.getFundType());
        response.setRiskLevel(fund.getRiskLevel());
        response.setCompanyName(company == null ? null : company.getCompanyName());
        response.setInceptionDate(fund.getInceptionDate());
        return response;
    }

    private FundManagerResponse toResponse(FundManager manager) {
        FundManagerResponse response = new FundManagerResponse();
        response.setManagerId(manager.getId());
        response.setManagerName(manager.getManagerName());
        response.setEducation(manager.getEducation());
        response.setProfile(manager.getProfile());
        return response;
    }
}
