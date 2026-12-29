package com.example.advisor.fund.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.dto.FundListResponse;
import com.example.advisor.fund.dto.FundProfileResponse;
import com.example.advisor.fund.dto.FundQueryRequest;
import com.example.advisor.fund.mapper.FundManagerMapper;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.mapper.FundNavMapper;
import com.example.advisor.fund.mapper.FundTagMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FundResearchServiceImplTest {

    @Mock
    private FundMapper fundMapper;
    @Mock
    private FundManagerMapper fundManagerMapper;
    @Mock
    private FundTagMapper fundTagMapper;
    @Mock
    private FundNavMapper fundNavMapper;

    @InjectMocks
    private FundResearchServiceImpl fundResearchService;

    @Test
    void searchFundsSuccess() {
        FundQueryRequest request = new FundQueryRequest();
        request.setPageNo(1);
        request.setPageSize(10);

        FundListResponse response = new FundListResponse();
        response.setFundId(1L);
        response.setFundCode("510300A");
        response.setFundName("沪深300增强基金");

        Page<FundListResponse> page = new Page<>(1, 10);
        page.setRecords(List.of(response));
        page.setTotal(1);
        when(fundMapper.selectFundPage(any(Page.class), any(FundQueryRequest.class))).thenReturn(page);

        PageResult<FundListResponse> result = fundResearchService.searchFunds(request);

        assertEquals(1, result.getTotal());
        assertEquals("510300A", result.getRecords().get(0).getFundCode());
    }

    @Test
    void searchFundsNormalizesKeywordAndTagCodes() {
        FundQueryRequest request = new FundQueryRequest();
        request.setKeyword("沪深300");
        request.setTagCodes(List.of("CSI300", " ", "CSI300", "INDEX_ENHANCED"));

        Page<FundListResponse> page = new Page<>(1, 10);
        page.setRecords(List.of());
        page.setTotal(0);
        when(fundMapper.selectFundPage(any(Page.class), any(FundQueryRequest.class))).thenReturn(page);

        fundResearchService.searchFunds(request);

        ArgumentCaptor<FundQueryRequest> captor = ArgumentCaptor.forClass(FundQueryRequest.class);
        verify(fundMapper).selectFundPage(any(Page.class), captor.capture());
        assertEquals(2, captor.getValue().getTagCodes().size());
        assertEquals(2, captor.getValue().getTagCodeCount());
    }

    @Test
    void getFundProfileSuccess() {
        FundProfileResponse profile = new FundProfileResponse();
        profile.setFundId(1L);
        profile.setFundCode("510300A");
        profile.setFundName("沪深300增强基金");

        when(fundMapper.selectFundProfile(1L)).thenReturn(profile);
        when(fundManagerMapper.selectManagerNamesByFundId(1L)).thenReturn(null);
        when(fundTagMapper.selectTagsByFundId(1L)).thenReturn(null);
        when(fundNavMapper.selectLatestNavsByFundId(1L)).thenReturn(null);

        FundProfileResponse result = fundResearchService.getFundProfile(1L);

        assertEquals("510300A", result.getFundCode());
        assertNotNull(result.getManagers());
        assertNotNull(result.getTags());
        assertNotNull(result.getNavList());
        assertEquals(0, result.getManagers().size());
    }

    @Test
    void getFundProfileForMissingFundThrowsBusinessException() {
        when(fundMapper.selectFundProfile(999L)).thenReturn(null);

        BusinessException exception = assertThrows(BusinessException.class, () -> fundResearchService.getFundProfile(999L));

        assertEquals(404, exception.getCode());
    }
}
