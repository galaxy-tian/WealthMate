package com.example.advisor.fund.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.dto.DistributionItemResponse;
import com.example.advisor.fund.dto.FundAnalyticsResponse;
import com.example.advisor.fund.dto.FundAnnouncementResponse;
import com.example.advisor.fund.dto.FundChartsResponse;
import com.example.advisor.fund.dto.FundCompanyResponse;
import com.example.advisor.fund.dto.FundListResponse;
import com.example.advisor.fund.dto.FundManagerResponse;
import com.example.advisor.fund.dto.FundNavDTO;
import com.example.advisor.fund.dto.ManagerTimelineItemResponse;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.entity.FundAnnouncement;
import com.example.advisor.fund.entity.FundCompany;
import com.example.advisor.fund.entity.FundHolding;
import com.example.advisor.fund.entity.FundIndustryAllocation;
import com.example.advisor.fund.entity.FundManager;
import com.example.advisor.fund.entity.FundManagerRel;
import com.example.advisor.fund.entity.FundNav;
import com.example.advisor.fund.entity.FundReturn;
import com.example.advisor.fund.entity.FundRiskMetric;
import com.example.advisor.fund.mapper.FundAnnouncementMapper;
import com.example.advisor.fund.mapper.FundCompanyMapper;
import com.example.advisor.fund.mapper.FundHoldingMapper;
import com.example.advisor.fund.mapper.FundIndustryAllocationMapper;
import com.example.advisor.fund.mapper.FundManagerMapper;
import com.example.advisor.fund.mapper.FundManagerRelMapper;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.mapper.FundNavMapper;
import com.example.advisor.fund.mapper.FundReturnMapper;
import com.example.advisor.fund.mapper.FundRiskMetricMapper;
import com.example.advisor.fund.mapper.FundTagMapper;
import com.example.advisor.fund.service.FundAnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FundAnalyticsServiceImpl implements FundAnalyticsService {

    private static final int DEFAULT_NAV_DAYS = 180;

    private final FundMapper fundMapper;
    private final FundCompanyMapper fundCompanyMapper;
    private final FundManagerMapper fundManagerMapper;
    private final FundManagerRelMapper fundManagerRelMapper;
    private final FundTagMapper fundTagMapper;
    private final FundNavMapper fundNavMapper;
    private final FundReturnMapper fundReturnMapper;
    private final FundRiskMetricMapper fundRiskMetricMapper;
    private final FundHoldingMapper fundHoldingMapper;
    private final FundIndustryAllocationMapper fundIndustryAllocationMapper;
    private final FundAnnouncementMapper fundAnnouncementMapper;

    @Override
    public List<FundNavDTO> listNavs(Long fundId, LocalDate startDate, LocalDate endDate, Integer days) {
        ensureFundExists(fundId);
        if (startDate != null && endDate != null) {
            if (endDate.isBefore(startDate)) {
                throw new BusinessException(400, "结束日期不能早于开始日期");
            }
            LocalDateTime startTime = startDate.atStartOfDay();
            LocalDateTime endTime = endDate.atTime(LocalTime.MAX);
            return fundNavMapper.selectList(new LambdaQueryWrapper<FundNav>()
                            .eq(FundNav::getFundId, fundId)
                            .ge(FundNav::getNavDate, startTime)
                            .le(FundNav::getNavDate, endTime)
                            .orderByAsc(FundNav::getNavDate))
                    .stream()
                    .map(this::toNavDTO)
                    .toList();
        }
        int normalizedDays = normalizeDays(days);
        List<FundNavDTO> records = new ArrayList<>(fundNavMapper.selectList(new LambdaQueryWrapper<FundNav>()
                        .eq(FundNav::getFundId, fundId)
                        .orderByDesc(FundNav::getNavDate)
                        .last("LIMIT " + normalizedDays))
                .stream()
                .map(this::toNavDTO)
                .toList());
        Collections.reverse(records);
        return records;
    }

    @Override
    public FundAnalyticsResponse getFundAnalytics(Long fundId, Integer days) {
        Fund fund = ensureFundExists(fundId);
        FundAnalyticsResponse response = new FundAnalyticsResponse();
        response.setFund(toFundListResponse(fund, companyName(fund.getCompanyId())));
        response.setCompany(toCompanyResponse(fund.getCompanyId() == null ? null : fundCompanyMapper.selectById(fund.getCompanyId())));
        response.setManagers(listManagers(fundId));
        response.setTags(defaultList(fundTagMapper.selectTagsByFundId(fundId)));
        response.setNavSeries(listNavs(fundId, null, null, days));
        response.setLatestNav(response.getNavSeries().isEmpty() ? null : response.getNavSeries().get(response.getNavSeries().size() - 1));
        response.setReturnMetrics(latestReturn(fundId));
        response.setRiskMetrics(latestRiskMetric(fundId));
        response.setHoldings(latestHoldings(fundId));
        response.setIndustryAllocation(latestIndustryAllocations(fundId));
        response.setAnnouncements(latestAnnouncements(fundId, 5));
        response.setDataSource(dataSourceMap());
        return response;
    }

    @Override
    public FundChartsResponse getFundCharts(Long fundId, Integer days) {
        ensureFundExists(fundId);
        FundChartsResponse response = new FundChartsResponse();
        response.setNavChart(listNavs(fundId, null, null, days));
        response.setReturnMetrics(latestReturn(fundId));
        response.setRiskMetrics(latestRiskMetric(fundId));
        response.setHoldingPie(latestHoldings(fundId).stream()
                .map(item -> new DistributionItemResponse(item.getHoldingName(), item.getHoldingCode(), nullToZero(item.getRatio())))
                .toList());
        response.setIndustryPie(latestIndustryAllocations(fundId).stream()
                .map(item -> new DistributionItemResponse(item.getIndustryName(), item.getIndustryName(), nullToZero(item.getRatio())))
                .toList());
        response.setManagerTimeline(managerTimeline(fundId));
        response.setDataSource(dataSourceMap());
        return response;
    }

    @Override
    public PageResult<FundReturn> searchReturns(Long fundId, Integer pageNo, Integer pageSize) {
        LambdaQueryWrapper<FundReturn> wrapper = new LambdaQueryWrapper<>();
        if (fundId != null) {
            wrapper.eq(FundReturn::getFundId, fundId);
        }
        wrapper.orderByDesc(FundReturn::getReturnDate).orderByDesc(FundReturn::getId);
        Page<FundReturn> page = fundReturnMapper.selectPage(new Page<>(normalizePageNo(pageNo), normalizePageSize(pageSize)), wrapper);
        return toPageResult(page);
    }

    @Override
    public PageResult<FundRiskMetric> searchRiskMetrics(Long fundId, Integer pageNo, Integer pageSize) {
        LambdaQueryWrapper<FundRiskMetric> wrapper = new LambdaQueryWrapper<>();
        if (fundId != null) {
            wrapper.eq(FundRiskMetric::getFundId, fundId);
        }
        wrapper.orderByDesc(FundRiskMetric::getMetricDate).orderByDesc(FundRiskMetric::getId);
        Page<FundRiskMetric> page = fundRiskMetricMapper.selectPage(new Page<>(normalizePageNo(pageNo), normalizePageSize(pageSize)), wrapper);
        return toPageResult(page);
    }

    @Override
    public PageResult<FundHolding> searchHoldings(Long fundId, Integer pageNo, Integer pageSize) {
        LambdaQueryWrapper<FundHolding> wrapper = new LambdaQueryWrapper<>();
        if (fundId != null) {
            wrapper.eq(FundHolding::getFundId, fundId);
        }
        wrapper.orderByDesc(FundHolding::getReportDate).orderByDesc(FundHolding::getRatio).orderByDesc(FundHolding::getId);
        Page<FundHolding> page = fundHoldingMapper.selectPage(new Page<>(normalizePageNo(pageNo), normalizePageSize(pageSize)), wrapper);
        return toPageResult(page);
    }

    @Override
    public PageResult<FundIndustryAllocation> searchIndustryAllocations(Long fundId, Integer pageNo, Integer pageSize) {
        LambdaQueryWrapper<FundIndustryAllocation> wrapper = new LambdaQueryWrapper<>();
        if (fundId != null) {
            wrapper.eq(FundIndustryAllocation::getFundId, fundId);
        }
        wrapper.orderByDesc(FundIndustryAllocation::getReportDate)
                .orderByDesc(FundIndustryAllocation::getRatio)
                .orderByDesc(FundIndustryAllocation::getId);
        Page<FundIndustryAllocation> page = fundIndustryAllocationMapper.selectPage(new Page<>(normalizePageNo(pageNo), normalizePageSize(pageSize)), wrapper);
        return toPageResult(page);
    }

    private Fund ensureFundExists(Long fundId) {
        Fund fund = fundMapper.selectById(fundId);
        if (fund == null) {
            throw new BusinessException(404, "基金不存在");
        }
        return fund;
    }

    private List<FundManagerResponse> listManagers(Long fundId) {
        List<Long> managerIds = fundManagerRelMapper.selectList(new LambdaQueryWrapper<FundManagerRel>()
                        .eq(FundManagerRel::getFundId, fundId)
                        .orderByDesc(FundManagerRel::getCurrentFlag)
                        .orderByDesc(FundManagerRel::getStartDate))
                .stream()
                .map(FundManagerRel::getManagerId)
                .distinct()
                .toList();
        if (managerIds.isEmpty()) {
            return Collections.emptyList();
        }
        return fundManagerMapper.selectBatchIds(managerIds).stream().map(this::toManagerResponse).toList();
    }

    private List<ManagerTimelineItemResponse> managerTimeline(Long fundId) {
        return fundManagerRelMapper.selectList(new LambdaQueryWrapper<FundManagerRel>()
                        .eq(FundManagerRel::getFundId, fundId)
                        .orderByAsc(FundManagerRel::getStartDate))
                .stream()
                .map(rel -> {
                    FundManager manager = fundManagerMapper.selectById(rel.getManagerId());
                    ManagerTimelineItemResponse item = new ManagerTimelineItemResponse();
                    item.setManagerId(rel.getManagerId());
                    item.setManagerName(manager == null ? null : manager.getManagerName());
                    item.setStartDate(rel.getStartDate());
                    item.setEndDate(rel.getEndDate());
                    item.setCurrentFlag(rel.getCurrentFlag());
                    return item;
                })
                .toList();
    }

    private FundReturn latestReturn(Long fundId) {
        return fundReturnMapper.selectOne(new LambdaQueryWrapper<FundReturn>()
                .eq(FundReturn::getFundId, fundId)
                .orderByDesc(FundReturn::getReturnDate)
                .last("LIMIT 1"));
    }

    private FundRiskMetric latestRiskMetric(Long fundId) {
        return fundRiskMetricMapper.selectOne(new LambdaQueryWrapper<FundRiskMetric>()
                .eq(FundRiskMetric::getFundId, fundId)
                .orderByDesc(FundRiskMetric::getMetricDate)
                .last("LIMIT 1"));
    }

    private List<FundHolding> latestHoldings(Long fundId) {
        FundHolding latest = fundHoldingMapper.selectOne(new LambdaQueryWrapper<FundHolding>()
                .eq(FundHolding::getFundId, fundId)
                .orderByDesc(FundHolding::getReportDate)
                .last("LIMIT 1"));
        if (latest == null) {
            return Collections.emptyList();
        }
        return fundHoldingMapper.selectList(new LambdaQueryWrapper<FundHolding>()
                .eq(FundHolding::getFundId, fundId)
                .eq(FundHolding::getReportDate, latest.getReportDate())
                .orderByDesc(FundHolding::getRatio)
                .orderByDesc(FundHolding::getId));
    }

    private List<FundIndustryAllocation> latestIndustryAllocations(Long fundId) {
        FundIndustryAllocation latest = fundIndustryAllocationMapper.selectOne(new LambdaQueryWrapper<FundIndustryAllocation>()
                .eq(FundIndustryAllocation::getFundId, fundId)
                .orderByDesc(FundIndustryAllocation::getReportDate)
                .last("LIMIT 1"));
        if (latest == null) {
            return Collections.emptyList();
        }
        return fundIndustryAllocationMapper.selectList(new LambdaQueryWrapper<FundIndustryAllocation>()
                .eq(FundIndustryAllocation::getFundId, fundId)
                .eq(FundIndustryAllocation::getReportDate, latest.getReportDate())
                .orderByDesc(FundIndustryAllocation::getRatio)
                .orderByDesc(FundIndustryAllocation::getId));
    }

    private List<FundAnnouncementResponse> latestAnnouncements(Long fundId, int limit) {
        return fundAnnouncementMapper.selectList(new LambdaQueryWrapper<FundAnnouncement>()
                        .eq(FundAnnouncement::getFundId, fundId)
                        .eq(FundAnnouncement::getStatus, "ACTIVE")
                        .orderByDesc(FundAnnouncement::getPublishDate)
                        .orderByDesc(FundAnnouncement::getId)
                        .last("LIMIT " + limit))
                .stream()
                .map(announcement -> toAnnouncementResponse(announcement, fundMapper.selectById(announcement.getFundId())))
                .toList();
    }

    private Map<String, String> dataSourceMap() {
        Map<String, String> source = new LinkedHashMap<>();
        source.put("nav", "AKSHARE_OR_DB");
        source.put("returnMetrics", "CALCULATED");
        source.put("riskMetrics", "CALCULATED");
        source.put("holdings", "MOCK_OR_PUBLIC");
        source.put("industryAllocation", "MOCK_OR_PUBLIC");
        source.put("announcements", "DB_MAINTAINED");
        return source;
    }

    private FundNavDTO toNavDTO(FundNav nav) {
        FundNavDTO dto = new FundNavDTO();
        dto.setNavDate(nav.getNavDate());
        dto.setNav(nav.getNav());
        dto.setAccumulatedNav(nav.getAccumulatedNav());
        dto.setDailyGrowthRate(nav.getDailyGrowthRate());
        return dto;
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

    private FundCompanyResponse toCompanyResponse(FundCompany company) {
        if (company == null) {
            return null;
        }
        FundCompanyResponse response = new FundCompanyResponse();
        response.setCompanyId(company.getId());
        response.setCompanyCode(company.getCompanyCode());
        response.setCompanyName(company.getCompanyName());
        response.setEstablishDate(company.getEstablishDate());
        response.setManageScale(company.getManageScale());
        response.setDescription(company.getDescription());
        return response;
    }

    private FundManagerResponse toManagerResponse(FundManager manager) {
        FundManagerResponse response = new FundManagerResponse();
        response.setManagerId(manager.getId());
        response.setManagerName(manager.getManagerName());
        response.setEducation(manager.getEducation());
        response.setProfile(manager.getProfile());
        return response;
    }

    private FundAnnouncementResponse toAnnouncementResponse(FundAnnouncement announcement, Fund fund) {
        FundAnnouncementResponse response = new FundAnnouncementResponse();
        response.setAnnouncementId(announcement.getId());
        response.setFundId(announcement.getFundId());
        response.setFundCode(fund == null ? null : fund.getFundCode());
        response.setFundName(fund == null ? null : fund.getFundName());
        response.setTitle(announcement.getTitle());
        response.setAnnouncementType(announcement.getAnnouncementType());
        response.setPublishDate(announcement.getPublishDate());
        response.setContent(announcement.getContent());
        response.setSourceUrl(announcement.getSourceUrl());
        response.setStatus(announcement.getStatus());
        response.setCreatedAt(announcement.getCreatedAt());
        return response;
    }

    private String companyName(Long companyId) {
        if (companyId == null) {
            return null;
        }
        FundCompany company = fundCompanyMapper.selectById(companyId);
        return company == null ? null : company.getCompanyName();
    }

    private <T> List<T> defaultList(List<T> list) {
        return list == null ? Collections.emptyList() : list;
    }

    private BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private int normalizeDays(Integer days) {
        if (days == null || days <= 0) {
            return DEFAULT_NAV_DAYS;
        }
        return Math.min(days, 3650);
    }

    private <T> PageResult<T> toPageResult(Page<T> page) {
        return PageResult.<T>builder()
                .records(page.getRecords())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    private long normalizePageNo(Integer pageNo) {
        return pageNo == null || pageNo < 1 ? 1 : pageNo;
    }

    private long normalizePageSize(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 200);
    }
}
