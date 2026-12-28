package com.factor.interfaces.rest;

import com.factor.application.factor.FactorApplicationService;
import com.factor.common.api.ApiResponse;
import com.factor.common.model.PageResult;
import com.factor.domain.factor.BaseFactor;
import com.factor.domain.factor.BaseFactorValue;
import com.factor.domain.factor.DerivativeFactor;
import com.factor.domain.factor.DerivativeFactorCreateRequest;
import com.factor.domain.factor.DerivativeFactorValue;
import com.factor.domain.factor.FactorCategoryNode;
import com.factor.domain.factor.FactorQueryCondition;
import com.factor.domain.factor.FundInfo;
import com.factor.domain.factor.StyleFactorCreateRequest;
import com.factor.domain.factor.StyleFactorDefinition;
import com.factor.domain.factor.StyleFactorValue;
import com.factor.interfaces.rest.dto.FactorQueryRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FactorControllerTest {

    @Mock
    private FactorApplicationService factorApplicationService;

    @InjectMocks
    private FactorController factorController;

    private BaseFactor mockBaseFactor;
    private DerivativeFactor mockDerivativeFactor;
    private StyleFactorDefinition mockStyleFactor;
    private FundInfo mockFundInfo;

    @BeforeEach
    void setUp() {
        mockBaseFactor = new BaseFactor("f1", "ROE", "净资产收益率", "c1", "wind", "净资产收益率",
                "15.5", "%", null, true, true, null);
        mockDerivativeFactor = new DerivativeFactor("d1", "derived_roe", "衍生ROE", "admin",
                LocalDateTime.now(), "公式: ROE * 1.2", "ROE * 1.2", true, "cat-5");
        mockStyleFactor = new StyleFactorDefinition("s1", "成长风格", "admin", LocalDateTime.now(),
                "成长风格因子", true, "cat-5");
        mockFundInfo = new FundInfo("000001", "华夏成长", "华夏基金", "股票型", LocalDate.now(), "Y", "主动", "权益");
    }

    // ==================== categories 测试 ====================

    @Test
    void categories_shouldReturnTree() {
        List<FactorCategoryNode> mockTree = List.of(
                new FactorCategoryNode("c1", "收益类", null, 1, 0, null, false, null)
        );
        when(factorApplicationService.categoryTree()).thenReturn(mockTree);

        ApiResponse<List<FactorCategoryNode>> response = factorController.categories();

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals(1, response.data().size());
    }

    // ==================== funds 测试 ====================

    @Test
    void funds_shouldReturnAll_whenNoKeyword() {
        when(factorApplicationService.funds()).thenReturn(List.of(mockFundInfo));

        ApiResponse<List<FundInfo>> response = factorController.funds(null, 100);

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals(1, response.data().size());
        assertEquals("000001", response.data().get(0).fundCode());
    }

    @Test
    void funds_shouldFilterByKeyword() {
        when(factorApplicationService.funds()).thenReturn(List.of(mockFundInfo));

        ApiResponse<List<FundInfo>> response = factorController.funds("华夏", 100);

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals(1, response.data().size());
    }

    @Test
    void funds_shouldReturnEmpty_whenKeywordNoMatch() {
        when(factorApplicationService.funds()).thenReturn(List.of(mockFundInfo));

        ApiResponse<List<FundInfo>> response = factorController.funds("不存在", 100);

        assertNotNull(response);
        assertTrue(response.success());
        assertTrue(response.data().isEmpty());
    }

    @Test
    void funds_shouldLimitResults() {
        List<FundInfo> manyFunds = List.of(
                mockFundInfo,
                new FundInfo("000002", "华夏蓝筹", "华夏基金", "混合型", LocalDate.now(), "Y", "主动", "权益"),
                new FundInfo("000003", "华夏回报", "华夏基金", "混合型", LocalDate.now(), "Y", "主动", "权益")
        );
        when(factorApplicationService.funds()).thenReturn(manyFunds);

        ApiResponse<List<FundInfo>> response = factorController.funds(null, 2);

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals(2, response.data().size());
    }
    // ==================== funds 方法补充测试（提升分支覆盖率） ====================

@Test
void funds_shouldReturnAll_whenKeywordIsNull() {
    when(factorApplicationService.funds()).thenReturn(List.of(mockFundInfo));

    ApiResponse<List<FundInfo>> response = factorController.funds(null, 100);

    assertNotNull(response);
    assertTrue(response.success());
    assertEquals(1, response.data().size());
}

@Test
void funds_shouldReturnAll_whenKeywordIsBlank() {
    when(factorApplicationService.funds()).thenReturn(List.of(mockFundInfo));

    ApiResponse<List<FundInfo>> response = factorController.funds("", 100);

    assertNotNull(response);
    assertTrue(response.success());
    assertEquals(1, response.data().size());
}

@Test
void funds_shouldReturnAll_whenLimitIsZero() {
    when(factorApplicationService.funds()).thenReturn(List.of(mockFundInfo));

    ApiResponse<List<FundInfo>> response = factorController.funds(null, 0);

    assertNotNull(response);
    assertTrue(response.success());
    assertEquals(1, response.data().size());
}

@Test
void funds_shouldReturnAll_whenLimitIsNegative() {
    when(factorApplicationService.funds()).thenReturn(List.of(mockFundInfo));

    ApiResponse<List<FundInfo>> response = factorController.funds(null, -1);

    assertNotNull(response);
    assertTrue(response.success());
    assertEquals(1, response.data().size());
}

    // ==================== baseFactors 测试 ====================

   @Test
void baseFactors_shouldReturnPagedResults() {
    PageResult<BaseFactor> pageResult = new PageResult<>(List.of(mockBaseFactor), 1, 10, 1);
    when(factorApplicationService.listBaseFactors(null, 1L, 10L))
            .thenReturn(pageResult);

    ApiResponse<PageResult<BaseFactor>> response = factorController.baseFactors(null, 1, 10);

    assertNotNull(response);
    assertTrue(response.success());
    assertEquals(1, response.data().total());
    assertEquals(1, response.data().items().size());
}

    // ==================== baseFactorValues 测试 ====================

    @Test
    void baseFactorValues_shouldReturnValues() {
        FactorQueryRequest request = new FactorQueryRequest("000001", "f1", null, null, 0, 0);
        List<BaseFactorValue> mockValues = List.of(
                new BaseFactorValue("000001", "f1", "daily", LocalDate.now(), BigDecimal.valueOf(10.0), LocalDateTime.now())
        );
        when(factorApplicationService.baseFactorValues(any(FactorQueryCondition.class)))
                .thenReturn(mockValues);

        ApiResponse<List<BaseFactorValue>> response = factorController.baseFactorValues(request);

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals(1, response.data().size());
    }

    // ==================== saveBaseFactor 测试 ====================

    @Test
    void saveBaseFactor_shouldSaveAndReturn() {
        when(factorApplicationService.saveBaseFactor(any(BaseFactor.class)))
                .thenReturn(mockBaseFactor);

        ApiResponse<BaseFactor> response = factorController.saveBaseFactor(mockBaseFactor);

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals("ROE", response.data().code());
        verify(factorApplicationService, times(1)).saveBaseFactor(mockBaseFactor);
    }

    // ==================== derivedFactors 测试 ====================

    @Test
    void derivedFactors_shouldReturnAll() {
        when(factorApplicationService.listDerivativeFactors()).thenReturn(List.of(mockDerivativeFactor));

        ApiResponse<List<DerivativeFactor>> response = factorController.derivedFactors();

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals(1, response.data().size());
        assertEquals("衍生ROE", response.data().get(0).name());
    }

    // ==================== createDerived 测试 ====================

    @Test
    void createDerived_shouldCreateAndReturn() {
        DerivativeFactorCreateRequest request = new DerivativeFactorCreateRequest(
                "测试衍生因子",
                List.of(new DerivativeFactorCreateRequest.Item("f1", BigDecimal.valueOf(50))),
                "f1*0.5"
        );
        when(factorApplicationService.createDerivativeFactor(any(), anyString()))
                .thenReturn(mockDerivativeFactor);

        ApiResponse<DerivativeFactor> response = factorController.createDerived(request);

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals("衍生ROE", response.data().name());
    }

    // ==================== derivedFactorValues 测试 ====================

    @Test
    void derivedFactorValues_shouldReturnValues() {
        FactorQueryRequest request = new FactorQueryRequest("000001", "d1", null, null, 0, 0);
        List<DerivativeFactorValue> mockValues = List.of(
                new DerivativeFactorValue("000001", "d1", "daily", LocalDate.now(), BigDecimal.valueOf(12.0), LocalDateTime.now())
        );
        when(factorApplicationService.derivativeFactorValues(any(FactorQueryCondition.class)))
                .thenReturn(mockValues);

        ApiResponse<List<DerivativeFactorValue>> response = factorController.derivedFactorValues(request);

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals(1, response.data().size());
    }

    // ==================== styleFactors 测试 ====================

    @Test
    void styleFactors_shouldReturnAll() {
        when(factorApplicationService.listStyleFactors()).thenReturn(List.of(mockStyleFactor));

        ApiResponse<List<StyleFactorDefinition>> response = factorController.styleFactors();

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals(1, response.data().size());
        assertEquals("成长风格", response.data().get(0).name());
    }

    // ==================== createStyle 测试 ====================

    @Test
    void createStyle_shouldCreateAndReturn() {
        StyleFactorCreateRequest request = new StyleFactorCreateRequest(
                "测试风格因子",
                List.of(new StyleFactorCreateRequest.Item("d1", BigDecimal.valueOf(100)))
        );
        when(factorApplicationService.createStyleFactor(any(), anyString()))
                .thenReturn(mockStyleFactor);

        ApiResponse<StyleFactorDefinition> response = factorController.createStyle(request);

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals("成长风格", response.data().name());
    }

    // ==================== styleFactorValues 测试 ====================

    @Test
    void styleFactorValues_shouldReturnValues() {
        FactorQueryRequest request = new FactorQueryRequest("000001", "s1", null, null, 0, 0);
        List<StyleFactorValue> mockValues = List.of(
                new StyleFactorValue("000001", "s1", "daily", LocalDate.now(), BigDecimal.valueOf(20.0), LocalDateTime.now())
        );
        when(factorApplicationService.styleFactorValues(any(FactorQueryCondition.class)))
                .thenReturn(mockValues);

        ApiResponse<List<StyleFactorValue>> response = factorController.styleFactorValues(request);

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals(1, response.data().size());
    }

    // ==================== updateDerived 测试 ====================

    @Test
    void updateDerived_shouldUpdateAndReturn() {
        DerivativeFactorCreateRequest request = new DerivativeFactorCreateRequest(
                "更新衍生因子",
                List.of(new DerivativeFactorCreateRequest.Item("f1", BigDecimal.valueOf(100))),
                "f1*1.0"
        );
        when(factorApplicationService.updateDerivativeFactor(anyString(), any(), anyString()))
                .thenReturn(mockDerivativeFactor);

        ApiResponse<DerivativeFactor> response = factorController.updateDerived("d1", request);

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals("衍生ROE", response.data().name());
    }

    // ==================== deleteDerived 测试 ====================

    @Test
    void deleteDerived_shouldDelete() {
        doNothing().when(factorApplicationService).deleteDerivativeFactor("d1");

        ApiResponse<Void> response = factorController.deleteDerived("d1");

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals("deleted", response.message());
        verify(factorApplicationService, times(1)).deleteDerivativeFactor("d1");
    }

    // ==================== updateStyle 测试 ====================

    @Test
    void updateStyle_shouldUpdateAndReturn() {
        StyleFactorCreateRequest request = new StyleFactorCreateRequest(
                "更新风格因子",
                List.of(new StyleFactorCreateRequest.Item("d1", BigDecimal.valueOf(100)))
        );
        when(factorApplicationService.updateStyleFactor(anyString(), any(), anyString()))
                .thenReturn(mockStyleFactor);

        ApiResponse<StyleFactorDefinition> response = factorController.updateStyle("s1", request);

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals("成长风格", response.data().name());
    }

    // ==================== deleteStyle 测试 ====================

    @Test
    void deleteStyle_shouldDelete() {
        doNothing().when(factorApplicationService).deleteStyleFactor("s1");

        ApiResponse<Void> response = factorController.deleteStyle("s1");

        assertNotNull(response);
        assertTrue(response.success());
        assertEquals("deleted", response.message());
        verify(factorApplicationService, times(1)).deleteStyleFactor("s1");
    }
    
}