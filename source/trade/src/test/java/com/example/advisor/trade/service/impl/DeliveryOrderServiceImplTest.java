package com.example.advisor.trade.service.impl;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.dto.DeliveryMockRequest;
import com.example.advisor.trade.dto.DeliveryOrderQueryRequest;
import com.example.advisor.trade.dto.DeliveryOrderResponse;
import com.example.advisor.trade.dto.SettlementConfirmRequest;
import com.example.advisor.trade.mapper.DeliveryOrderMapper;
import com.example.advisor.trade.service.TradeSettlementService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeliveryOrderServiceImplTest {

    @Mock
    private DeliveryOrderMapper deliveryOrderMapper;
    @Mock
    private TradeSettlementService tradeSettlementService;

    @InjectMocks
    private DeliveryOrderServiceImpl deliveryOrderService;

    @Test
    void mockConfirmDelegatesToUnifiedSettlementService() {
        DeliveryMockRequest request = new DeliveryMockRequest();
        request.setOrderId(1L);
        request.setResult("SUCCESS");
        request.setErrorCode("IGNORED");
        request.setErrorReason("manual mock");

        deliveryOrderService.mockConfirm(request);

        ArgumentCaptor<SettlementConfirmRequest> captor = ArgumentCaptor.forClass(SettlementConfirmRequest.class);
        verify(tradeSettlementService).confirmSettlement(captor.capture());
        assertEquals(1L, captor.getValue().getOrderId());
        assertEquals("SUCCESS", captor.getValue().getResult());
        assertEquals("IGNORED", captor.getValue().getErrorCode());
        assertEquals("manual mock", captor.getValue().getErrorReason());
    }

    @Test
    void searchDeliveriesReturnsPageResult() {
        DeliveryOrderQueryRequest request = new DeliveryOrderQueryRequest();
        request.setPageNo(1);
        request.setPageSize(10);

        DeliveryOrderResponse response = new DeliveryOrderResponse();
        response.setDeliveryId(11L);
        Page<DeliveryOrderResponse> page = new Page<>(1, 10);
        page.setRecords(List.of(response));
        page.setTotal(1);

        when(deliveryOrderMapper.selectDeliveryPage(any(), any())).thenReturn(page);

        PageResult<DeliveryOrderResponse> result = deliveryOrderService.searchDeliveries(request);

        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertEquals(11L, result.getRecords().get(0).getDeliveryId());
    }
}
