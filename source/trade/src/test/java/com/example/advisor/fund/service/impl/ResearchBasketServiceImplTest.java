package com.example.advisor.fund.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.dto.FundListResponse;
import com.example.advisor.fund.dto.ResearchBasketCreateRequest;
import com.example.advisor.fund.dto.ResearchBasketCreateResponse;
import com.example.advisor.fund.dto.ResearchBasketDetailResponse;
import com.example.advisor.fund.dto.ResearchBasketListResponse;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.entity.ResearchBasket;
import com.example.advisor.fund.entity.ResearchBasketFund;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.mapper.ResearchBasketFundMapper;
import com.example.advisor.fund.mapper.ResearchBasketMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResearchBasketServiceImplTest {

    @Mock
    private ResearchBasketMapper researchBasketMapper;
    @Mock
    private ResearchBasketFundMapper researchBasketFundMapper;
    @Mock
    private FundMapper fundMapper;

    @Mock
    private com.example.advisor.auth.service.AuthService auth;
    @Mock
    private jakarta.servlet.http.HttpServletRequest http;

    private void asResearcher() {
        when(http.getHeader("Authorization")).thenReturn("research-context");
        when(auth.getUserInfo("research-context", null)).thenReturn(
                com.example.advisor.auth.dto.UserInfoResponse.builder().userId(7L).build());
    }

    @InjectMocks
    private ResearchBasketServiceImpl researchBasketService;

    @Test
    void createBasketSuccess() {
        asResearcher();
        ResearchBasketCreateRequest request = new ResearchBasketCreateRequest();
        request.setBasketName("沪深300观察池");
        request.setDescription("指数基金跟踪");
        request.setFundIds(List.of(1L));

        Fund fund = new Fund();
        fund.setId(1L);

        when(fundMapper.selectBatchIds(List.of(1L))).thenReturn(List.of(fund));
        when(researchBasketMapper.insert(any(ResearchBasket.class))).thenAnswer(invocation -> {
            ResearchBasket basket = invocation.getArgument(0);
            basket.setId(11L);
            return 1;
        });
        when(researchBasketFundMapper.batchInsert(any())).thenReturn(1);

        ResearchBasketCreateResponse response = researchBasketService.createBasket(request);

        assertEquals(11L, response.getBasketId());
        ArgumentCaptor<List<ResearchBasketFund>> captor = ArgumentCaptor.forClass(List.class);
        verify(researchBasketFundMapper).batchInsert(captor.capture());
        assertEquals(1, captor.getValue().size());
        assertEquals(1, captor.getValue().get(0).getSortNo());
    }

    @Test
    void createBasketWithEmptyFundIdsThrowsBusinessException() {
        ResearchBasketCreateRequest request = new ResearchBasketCreateRequest();
        request.setBasketName("空组合");
        request.setFundIds(List.of());

        BusinessException exception = assertThrows(BusinessException.class, () -> researchBasketService.createBasket(request));

        assertEquals(400, exception.getCode());
    }

    @Test
    void createBasketWithMissingFundThrowsBusinessException() {
        ResearchBasketCreateRequest request = new ResearchBasketCreateRequest();
        request.setBasketName("异常组合");
        request.setFundIds(List.of(999L));

        when(fundMapper.selectBatchIds(List.of(999L))).thenReturn(List.of());

        BusinessException exception = assertThrows(BusinessException.class, () -> researchBasketService.createBasket(request));

        assertEquals(400, exception.getCode());
    }

    @Test
    void getBasketDetailSuccess() {
        asResearcher();
        ResearchBasket basket = new ResearchBasket();
        basket.setId(1L);
        basket.setCreatedBy(7L);
        basket.setBasketName("沪深300观察池");

        FundListResponse fund = new FundListResponse();
        fund.setFundId(1L);
        fund.setFundCode("510300");

        when(researchBasketMapper.selectById(1L)).thenReturn(basket);
        when(researchBasketFundMapper.selectFundsByBasketId(1L)).thenReturn(List.of(fund));

        ResearchBasketDetailResponse result = researchBasketService.getBasketDetail(1L);

        assertEquals("沪深300观察池", result.getBasketName());
        assertEquals(1, result.getFunds().size());
    }

    @Test
    void searchBasketsSuccess() {
        asResearcher();
        ResearchBasketListResponse response = new ResearchBasketListResponse();
        response.setBasketId(1L);
        response.setBasketName("沪深300观察池");

        Page<ResearchBasketListResponse> page = new Page<>(1, 10);
        page.setTotal(1);
        page.setRecords(List.of(response));

        when(researchBasketMapper.selectBasketPage(any(Page.class), any(), any())).thenReturn(page);

        PageResult<ResearchBasketListResponse> result = researchBasketService.searchBaskets("沪深300", 1, 10);

        assertEquals(1, result.getTotal());
        assertEquals("沪深300观察池", result.getRecords().get(0).getBasketName());
    }
}
