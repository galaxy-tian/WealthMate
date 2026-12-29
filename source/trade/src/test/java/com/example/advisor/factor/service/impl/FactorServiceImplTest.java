package com.example.advisor.factor.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.factor.dto.DerivedFactorCreateRequest;
import com.example.advisor.factor.dto.FactorCreateRequest;
import com.example.advisor.factor.dto.FactorQueryRequest;
import com.example.advisor.factor.dto.FactorResponse;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.factor.entity.Factor;
import com.example.advisor.factor.mapper.DerivedFactorItemMapper;
import com.example.advisor.factor.mapper.FactorMapper;
import com.example.advisor.factor.mapper.FactorValueMapper;
import com.example.advisor.factor.service.DerivedFactorService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FactorServiceImplTest {

    @Mock
    private FactorMapper factorMapper;

    @Mock
    private DerivedFactorItemMapper derivedFactorItemMapper;

    @Mock
    private FactorValueMapper factorValueMapper;

    @Mock
    private FactorValueWriteSupport factorValueWriteSupport;
    @Mock
    private DerivedFactorService derivedFactorService;

    @InjectMocks
    private FactorServiceImpl factorService;

    @Test
    void createFactorSuccess() {
        FactorCreateRequest request = new FactorCreateRequest();
        request.setFactorCode("FACTOR_001");
        request.setFactorName("基础因子");
        request.setFactorType("BASIC");
        request.setTargetType("FUND");
        request.setSourceType("MANUAL");
        request.setDescription("描述");

        when(factorMapper.selectCount(any())).thenReturn(0L);
        when(factorMapper.insert(any(Factor.class))).thenAnswer(invocation -> {
            Factor factor = invocation.getArgument(0);
            factor.setId(1L);
            return 1;
        });

        Long factorId = factorService.createFactor(request);

        assertEquals(1L, factorId);
        ArgumentCaptor<Factor> captor = ArgumentCaptor.forClass(Factor.class);
        verify(factorMapper).insert(captor.capture());
        assertEquals("ACTIVE", captor.getValue().getStatus());
    }

    @Test
    void createFactorDuplicateCodeThrowsBusinessException() {
        FactorCreateRequest request = new FactorCreateRequest();
        request.setFactorCode("FACTOR_DUP");
        request.setFactorName("重复因子");
        request.setFactorType("BASIC");
        request.setTargetType("FUND");
        request.setSourceType("MANUAL");

        when(factorMapper.selectCount(any())).thenReturn(1L);

        BusinessException exception = assertThrows(BusinessException.class, () -> factorService.createFactor(request));

        assertEquals(400, exception.getCode());
    }

    @Test
    void searchFactorsSuccess() {
        FactorQueryRequest request = new FactorQueryRequest();
        request.setPageNo(1);
        request.setPageSize(10);

        FactorResponse response = new FactorResponse();
        response.setFactorId(1L);
        response.setFactorCode("RET_1Y");

        Page<FactorResponse> page = new Page<>(1, 10);
        page.setTotal(1);
        page.setRecords(List.of(response));

        when(factorMapper.selectFactorPage(any(Page.class), any(FactorQueryRequest.class))).thenReturn(page);

        assertEquals(1, factorService.searchFactors(request).getTotal());
    }

    @Test
    void createDerivedFactorSuccess() {
        DerivedFactorCreateRequest request = new DerivedFactorCreateRequest();
        request.setFactorCode("DERIVED_001");
        request.setFactorName("衍生因子");
        request.setTargetType("FUND");
        request.setFormula("(1+2)/2");
        request.setDescription("衍生描述");
        request.setComponentFactorIds(List.of(1L, 2L));

        when(derivedFactorService.create(request)).thenReturn(10L);

        Long factorId = factorService.createDerivedFactor(request);

        assertEquals(10L, factorId);
    }

    @Test
    void createDerivedFactorWithEmptyComponentFactorIdsThrowsBusinessException() {
        DerivedFactorCreateRequest request = new DerivedFactorCreateRequest();
        request.setFactorCode("DERIVED_002");
        request.setFactorName("衍生因子");
        request.setTargetType("FUND");
        request.setFormula("(1+2)/2");
        request.setComponentFactorIds(List.of());

        when(derivedFactorService.create(request)).thenThrow(new BusinessException(400, "component factors cannot be empty"));

        BusinessException exception = assertThrows(BusinessException.class, () -> factorService.createDerivedFactor(request));

        assertEquals(400, exception.getCode());
    }

    @Test
    void createDerivedFactorWithMissingComponentFactorThrowsBusinessException() {
        DerivedFactorCreateRequest request = new DerivedFactorCreateRequest();
        request.setFactorCode("DERIVED_003");
        request.setFactorName("衍生因子");
        request.setTargetType("FUND");
        request.setFormula("(1+2)/2");
        request.setComponentFactorIds(List.of(1L, 2L));

        when(derivedFactorService.create(request)).thenThrow(new BusinessException(400, "component factor missing"));

        BusinessException exception = assertThrows(BusinessException.class, () -> factorService.createDerivedFactor(request));

        assertEquals(400, exception.getCode());
    }

    @Test
    void createFactorWithUniqueKeyConflictThrowsBusinessException() {
        FactorCreateRequest request = new FactorCreateRequest();
        request.setFactorCode("FACTOR_002");
        request.setFactorName("基础因子");
        request.setFactorType("BASIC");
        request.setTargetType("FUND");
        request.setSourceType("MANUAL");

        when(factorMapper.selectCount(any())).thenReturn(0L);
        when(factorMapper.insert(any(Factor.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        BusinessException exception = assertThrows(BusinessException.class, () -> factorService.createFactor(request));

        assertEquals(400, exception.getCode());
        assertTrue(exception.getMessage().length() > 0);
    }

    @Test
    void getFactorDetailSuccess() {
        FactorResponse response = new FactorResponse();
        response.setFactorId(1L);
        response.setFactorCode("FACTOR_001");

        when(factorMapper.selectFactorDetail(1L)).thenReturn(response);

        FactorResponse result = factorService.getFactorDetail(1L);

        assertEquals("FACTOR_001", result.getFactorCode());
    }

    @Test
    void getFactorDetailForMissingFactorThrowsBusinessException() {
        when(factorMapper.selectFactorDetail(999L)).thenReturn(null);

        BusinessException exception = assertThrows(BusinessException.class, () -> factorService.getFactorDetail(999L));

        assertEquals(404, exception.getCode());
    }
}
