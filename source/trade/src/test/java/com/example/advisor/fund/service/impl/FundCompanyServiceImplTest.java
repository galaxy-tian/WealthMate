package com.example.advisor.fund.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.fund.dto.FundCompanyQueryRequest;
import com.example.advisor.fund.dto.FundCompanyResponse;
import com.example.advisor.fund.entity.FundCompany;
import com.example.advisor.fund.mapper.FundCompanyMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FundCompanyServiceImplTest {

    @Mock
    private FundCompanyMapper fundCompanyMapper;

    @InjectMocks
    private FundCompanyServiceImpl fundCompanyService;

    @Test
    void searchCompaniesSuccess() {
        FundCompanyQueryRequest request = new FundCompanyQueryRequest();
        request.setKeyword("华夏");
        request.setPageNo(1);
        request.setPageSize(10);

        FundCompany company = new FundCompany();
        company.setId(1L);
        company.setCompanyCode("COMP001");
        company.setCompanyName("华夏基金");
        company.setEstablishDate(LocalDateTime.of(1998, 4, 9, 0, 0));
        company.setManageScale(new BigDecimal("1000.00"));
        company.setDescription("头部基金公司");

        Page<FundCompany> page = new Page<>(1, 10);
        page.setTotal(1);
        page.setRecords(List.of(company));

        when(fundCompanyMapper.selectPage(any(Page.class), any())).thenReturn(page);

        PageResult<FundCompanyResponse> result = fundCompanyService.searchCompanies(request);

        assertEquals(1, result.getTotal());
        assertEquals("华夏基金", result.getRecords().get(0).getCompanyName());
    }
}
