package com.example.advisor.fund.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.dto.DistributionItemResponse;
import com.example.advisor.fund.dto.FundCompanyDetailResponse;
import com.example.advisor.fund.dto.FundCompanyQueryRequest;
import com.example.advisor.fund.dto.FundCompanyResponse;
import com.example.advisor.fund.dto.FundListResponse;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.entity.FundCompany;
import com.example.advisor.fund.mapper.FundCompanyMapper;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.service.FundCompanyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FundCompanyServiceImpl implements FundCompanyService {

    private final FundCompanyMapper fundCompanyMapper;
    private final FundMapper fundMapper;

    @Override
    public PageResult<FundCompanyResponse> searchCompanies(FundCompanyQueryRequest request) {
        LambdaQueryWrapper<FundCompany> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(request.getKeyword())) {
            String keyword = request.getKeyword().trim();
            wrapper.and(queryWrapper -> queryWrapper.like(FundCompany::getCompanyCode, SearchText.likeLiteral(keyword))
                    .or()
                    .like(FundCompany::getCompanyName, SearchText.likeLiteral(keyword))
                    .or()
                    .like(FundCompany::getDescription, SearchText.likeLiteral(keyword)));
        }
        wrapper.orderByDesc(FundCompany::getId);

        Page<FundCompany> page = fundCompanyMapper.selectPage(new Page<>(request.getPageNo(), request.getPageSize()), wrapper);
        List<FundCompanyResponse> records = page.getRecords().stream()
                .map(this::toResponse)
                .toList();

        return PageResult.<FundCompanyResponse>builder()
                .records(records)
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    public FundCompanyDetailResponse getCompanyDetail(Long companyId) {
        FundCompany company = fundCompanyMapper.selectById(companyId);
        if (company == null) {
            throw new BusinessException(404, "基金公司不存在");
        }
        List<Fund> funds = fundMapper.selectList(new LambdaQueryWrapper<Fund>()
                .eq(Fund::getCompanyId, companyId)
                .orderByDesc(Fund::getId));

        FundCompanyDetailResponse response = new FundCompanyDetailResponse();
        response.setCompany(toResponse(company));
        response.setFundCount((long) funds.size());
        response.setFunds(funds.stream().limit(50).map(fund -> toFundListResponse(fund, company.getCompanyName())).toList());
        response.setRiskLevelDistribution(distributionByRiskLevel(funds));
        response.setFundTypeDistribution(distributionByFundType(funds));
        return response;
    }

    private List<DistributionItemResponse> distributionByRiskLevel(List<Fund> funds) {
        Map<String, Long> grouped = funds.stream()
                .collect(Collectors.groupingBy(fund -> fund.getRiskLevel() == null ? "UNKNOWN" : String.valueOf(fund.getRiskLevel()), Collectors.counting()));
        return grouped.entrySet().stream()
                .map(entry -> new DistributionItemResponse(entry.getKey(), entry.getKey(), BigDecimal.valueOf(entry.getValue())))
                .toList();
    }

    private List<DistributionItemResponse> distributionByFundType(List<Fund> funds) {
        Map<String, Long> grouped = funds.stream()
                .collect(Collectors.groupingBy(fund -> StringUtils.hasText(fund.getFundType()) ? fund.getFundType() : "UNKNOWN", Collectors.counting()));
        return grouped.entrySet().stream()
                .map(entry -> new DistributionItemResponse(entry.getKey(), entry.getKey(), BigDecimal.valueOf(entry.getValue())))
                .toList();
    }

    private FundListResponse toFundListResponse(Fund fund, String companyName) {
        FundListResponse response = new FundListResponse();
        response.setFundId(fund.getId());
        response.setFundCode(fund.getFundCode());
        response.setFundName(fund.getFundName());
        response.setFundType(fund.getFundType());
        response.setRiskLevel(fund.getRiskLevel());
        response.setCompanyName(companyName);
        response.setInceptionDate(fund.getInceptionDate());
        return response;
    }

    private FundCompanyResponse toResponse(FundCompany company) {
        FundCompanyResponse response = new FundCompanyResponse();
        response.setCompanyId(company.getId());
        response.setCompanyCode(company.getCompanyCode());
        response.setCompanyName(company.getCompanyName());
        response.setEstablishDate(company.getEstablishDate());
        response.setManageScale(company.getManageScale());
        response.setDescription(company.getDescription());
        return response;
    }
}
