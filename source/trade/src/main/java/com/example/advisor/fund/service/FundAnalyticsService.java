package com.example.advisor.fund.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.fund.dto.FundAnalyticsResponse;
import com.example.advisor.fund.dto.FundChartsResponse;
import com.example.advisor.fund.dto.FundNavDTO;
import com.example.advisor.fund.entity.FundHolding;
import com.example.advisor.fund.entity.FundIndustryAllocation;
import com.example.advisor.fund.entity.FundReturn;
import com.example.advisor.fund.entity.FundRiskMetric;

import java.time.LocalDate;
import java.util.List;

public interface FundAnalyticsService {

    List<FundNavDTO> listNavs(Long fundId, LocalDate startDate, LocalDate endDate, Integer days);

    FundAnalyticsResponse getFundAnalytics(Long fundId, Integer days);

    FundChartsResponse getFundCharts(Long fundId, Integer days);

    PageResult<FundReturn> searchReturns(Long fundId, Integer pageNo, Integer pageSize);

    PageResult<FundRiskMetric> searchRiskMetrics(Long fundId, Integer pageNo, Integer pageSize);

    PageResult<FundHolding> searchHoldings(Long fundId, Integer pageNo, Integer pageSize);

    PageResult<FundIndustryAllocation> searchIndustryAllocations(Long fundId, Integer pageNo, Integer pageSize);
}
