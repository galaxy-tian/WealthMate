package com.example.advisor.factor.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.factor.dto.FactorValueQueryRequest;
import com.example.advisor.factor.dto.FactorValueResponse;
import com.example.advisor.factor.mapper.FactorValueMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FactorValueServiceImplTest {

    @Mock
    private FactorValueMapper factorValueMapper;

    @InjectMocks
    private FactorValueServiceImpl factorValueService;

    @Test
    void searchFactorValuesSuccess() {
        FactorValueQueryRequest request = new FactorValueQueryRequest();
        request.setFactorId(1L);
        request.setPageNo(1);
        request.setPageSize(10);

        FactorValueResponse response = new FactorValueResponse();
        response.setFactorValueId(1L);
        response.setFactorCode("RET_1Y");
        response.setValueDate(LocalDate.of(2026, 5, 15));
        response.setFactorValue(new BigDecimal("0.123456"));

        Page<FactorValueResponse> page = new Page<>(1, 10);
        page.setTotal(1);
        page.setRecords(List.of(response));

        when(factorValueMapper.selectFactorValuePage(any(Page.class), any(FactorValueQueryRequest.class))).thenReturn(page);

        PageResult<FactorValueResponse> result = factorValueService.searchFactorValues(request);

        assertEquals(1, result.getTotal());
        assertEquals("RET_1Y", result.getRecords().get(0).getFactorCode());
    }
}
