package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.entity.PortfolioHolding;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioHoldingMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.strategy.entity.StrategyHolding;
import com.example.advisor.strategy.mapper.StrategyHoldingMapper;
import com.example.advisor.trade.dto.RebalanceTaskCreateRequest;
import com.example.advisor.trade.dto.RebalanceTaskResponse;
import com.example.advisor.trade.entity.AccountPosition;
import com.example.advisor.trade.entity.RebalanceComparisonSnapshot;
import com.example.advisor.trade.mapper.AccountPositionMapper;
import com.example.advisor.trade.mapper.AccountRebalanceMapper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import com.example.advisor.trade.support.BusinessNoAllocator;
import com.example.advisor.trade.dto.TradeOrderResponse;
import com.example.advisor.trade.entity.RebalanceApprovalLog;
import com.example.advisor.trade.entity.RebalanceTask;
import com.example.advisor.trade.entity.RebalanceTaskDetail;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.RebalanceTaskAccountMapper;
import com.example.advisor.trade.mapper.RebalanceApprovalLogMapper;
import com.example.advisor.trade.mapper.RebalanceComparisonSnapshotMapper;
import com.example.advisor.trade.mapper.RebalanceTaskDetailMapper;
import com.example.advisor.trade.mapper.RebalanceTaskMapper;
import com.example.advisor.trade.mapper.TradeOrderItemMapper;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import com.example.advisor.fund.mapper.FundMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class RebalanceTaskServiceImplTest {
    @org.mockito.Mock private FundCharges charges;

    @Mock
    private RebalanceTaskMapper rebalanceTaskMapper;
    @Mock
    private RebalanceApprovalLogMapper approvalLogMapper;
    @Mock
    private RebalanceTaskAccountMapper rebalanceTaskAccountMapper;
    @Mock
    private RebalanceTaskDetailMapper rebalanceTaskDetailMapper;
    @Mock
    private RebalanceComparisonSnapshotMapper rebalanceComparisonSnapshotMapper;
    @Mock
    private TradeOrderMapper tradeOrderMapper;
    @Mock
    private TradeOrderItemMapper tradeOrderItemMapper;
    @Mock
    private WealthAccountMapper wealthAccountMapper;
    @Mock
    private PortfolioProductMapper portfolioProductMapper;
    @Mock
    private PortfolioHoldingMapper portfolioHoldingMapper;
    @Mock
    private StrategyHoldingMapper strategyHoldingMapper;
    @Mock
    private FundMapper fundMapper;
    @Mock
    private com.example.advisor.portfolio.mapper.PortfolioProductRuleMapper feeRules;

    @Mock
    private AccountPositionMapper accountPositionMapper;
    @Mock
    private BusinessNoAllocator businessNoAllocator;

    @Mock
    private AccountRebalanceMapper accountRebalanceMapper;

    @BeforeAll
    static void registerPositionColumns() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), AccountPosition.class);
    }

    @InjectMocks
    private RebalanceTaskServiceImpl rebalanceTaskService;

    @Test
    void createTaskSuccess() {
        RebalanceTaskCreateRequest request = new RebalanceTaskCreateRequest();
        request.setTaskName("调仓任务");
        request.setProductId(1L);
        request.setTriggerReason("季度调仓");

        PortfolioProduct product = new PortfolioProduct();
        product.setId(1L);
        product.setStatus("LISTED");
        product.setStrategyId(1L);

        PortfolioHolding holding = new PortfolioHolding();
        holding.setProductId(1L);
        holding.setFundId(1L);
        holding.setTargetWeight(BigDecimal.ONE);

        StrategyHolding strategyHolding = new StrategyHolding();
        strategyHolding.setStrategyId(1L);
        strategyHolding.setFundId(1L);
        strategyHolding.setTargetWeight(BigDecimal.ONE);

        when(portfolioProductMapper.selectById(1L)).thenReturn(product);
        when(rebalanceTaskMapper.insert(any(RebalanceTask.class))).thenAnswer(invocation -> {
            RebalanceTask task = invocation.getArgument(0);
            task.setId(1L);
            return 1;
        });
        when(rebalanceTaskDetailMapper.selectList(any())).thenReturn(List.of());
        when(portfolioHoldingMapper.selectList(any())).thenReturn(List.of(holding));
        when(strategyHoldingMapper.selectList(any())).thenReturn(List.of(strategyHolding));
        when(wealthAccountMapper.selectList(any())).thenReturn(List.of());
        when(rebalanceTaskDetailMapper.insert(any(RebalanceTaskDetail.class))).thenReturn(1);

        when(rebalanceTaskMapper.activeStrategy(1L)).thenReturn(1);
        var fund = new com.example.advisor.fund.entity.Fund();
        fund.setStatus(1);
        when(fundMapper.selectBatchIds(any())).thenReturn(List.of(fund));
        var req = new org.springframework.mock.web.MockHttpServletRequest();
        req.setAttribute("operator", new com.example.advisor.auth.service.impl.WorkspaceAccess.Actor(3L, "许承远"));
        org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(new org.springframework.web.context.request.ServletRequestAttributes(req));
        Long taskId;
        try { taskId = rebalanceTaskService.createTask(request); }
        finally { org.springframework.web.context.request.RequestContextHolder.resetRequestAttributes(); }

        assertEquals(1L, taskId);
        ArgumentCaptor<RebalanceTask> captor = ArgumentCaptor.forClass(RebalanceTask.class);
        verify(rebalanceTaskMapper).insert(captor.capture());
        assertEquals("DRAFT", captor.getValue().getStatus());
    }

    @Test
    void generateOrdersSuccess() {
        RebalanceTask task = new RebalanceTask();
        task.setId(1L);
        task.setProductId(1L);
        task.setStatus("APPROVED");

        PortfolioProduct product = new PortfolioProduct();
        product.setId(1L);
        product.setStatus("LISTED");
        product.setStrategyId(1L);

        WealthAccount account = new WealthAccount();
        account.setId(11L);
        account.setProductId(1L);
        account.setStatus("ACTIVE");
        account.setTotalAsset(new BigDecimal("100000"));

        PortfolioHolding holding = new PortfolioHolding();
        holding.setId(21L);
        holding.setProductId(1L);
        holding.setFundId(1L);
        holding.setTargetWeight(BigDecimal.ONE);
        holding.setSortNo(1);

        RebalanceTaskDetail detail = new RebalanceTaskDetail();
        detail.setId(31L);
        detail.setTaskId(1L);
        detail.setFundId(1L);
        detail.setOldWeight(new BigDecimal("0.5"));
        detail.setNewWeight(BigDecimal.ONE);
        detail.setDiffWeight(new BigDecimal("0.5"));
        detail.setTradeDirection("BUY");

        TradeOrderResponse response = new TradeOrderResponse();
        response.setOrderId(101L);

        when(rebalanceTaskMapper.selectByIdForUpdate(1L)).thenReturn(task);
        when(portfolioProductMapper.selectById(1L)).thenReturn(product);
        when(rebalanceTaskDetailMapper.selectList(any())).thenReturn(List.of(detail));
        when(wealthAccountMapper.selectList(any())).thenReturn(List.of(account));
        when(accountPositionMapper.selectList(any())).thenReturn(List.of(position(11, 1, 5)));
        when(rebalanceTaskAccountMapper.batchInsert(any())).thenReturn(1);
        when(tradeOrderMapper.insert(any(TradeOrder.class))).thenAnswer(invocation -> {
            TradeOrder order = invocation.getArgument(0);
            order.setId(101L);
            return 1;
        });
        when(tradeOrderItemMapper.batchInsert(any())).thenReturn(1);
        when(tradeOrderMapper.selectCount(any())).thenReturn(0L);
        when(rebalanceTaskMapper.updateById(any(RebalanceTask.class))).thenReturn(1);
        when(tradeOrderMapper.selectOrderListByTaskId(1L)).thenReturn(List.of(response));

        List<TradeOrderResponse> orders = rebalanceTaskService.generateOrders(1L);

        assertEquals(1, orders.size());
        ArgumentCaptor<RebalanceTask> taskCaptor = ArgumentCaptor.forClass(RebalanceTask.class);
        verify(rebalanceTaskMapper).updateById(taskCaptor.capture());
        assertEquals("ORDER_GENERATED", taskCaptor.getValue().getStatus());
    }

    @Test
    void generateOrdersSecondCallReturnsExistingOrdersWithoutInsert() {
        RebalanceTask task = new RebalanceTask();
        task.setId(1L);
        task.setProductId(1L);
        task.setStatus("APPROVED");

        TradeOrderResponse existing = new TradeOrderResponse();
        existing.setOrderId(101L);

        when(rebalanceTaskMapper.selectByIdForUpdate(1L)).thenReturn(task);
        when(tradeOrderMapper.selectCount(any())).thenReturn(1L);
        when(tradeOrderMapper.selectOrderListByTaskId(1L)).thenReturn(List.of(existing));

        List<TradeOrderResponse> orders = rebalanceTaskService.generateOrders(1L);

        assertEquals(1, orders.size());
        assertEquals(101L, orders.get(0).getOrderId());
        verify(tradeOrderMapper, never()).insert(any(TradeOrder.class));
        verify(tradeOrderItemMapper, never()).batchInsert(any());
    }

    @Test
    void generateOrdersConvertsDuplicateBusinessKeyToConflict() {
        RebalanceTask task = new RebalanceTask();
        task.setId(1L);
        task.setProductId(1L);
        task.setStatus("APPROVED");

        PortfolioProduct product = new PortfolioProduct();
        product.setId(1L);
        product.setStatus("LISTED");
        product.setStrategyId(1L);

        WealthAccount account = new WealthAccount();
        account.setId(11L);
        account.setProductId(1L);
        account.setStatus("ACTIVE");
        account.setTotalAsset(new BigDecimal("100000"));

        RebalanceTaskDetail detail = new RebalanceTaskDetail();
        detail.setId(31L);
        detail.setTaskId(1L);
        detail.setFundId(1L);
        detail.setOldWeight(new BigDecimal("0.5"));
        detail.setNewWeight(BigDecimal.ONE);
        detail.setDiffWeight(new BigDecimal("0.5"));

        when(rebalanceTaskMapper.selectByIdForUpdate(1L)).thenReturn(task);
        when(tradeOrderMapper.selectCount(any())).thenReturn(0L);
        when(portfolioProductMapper.selectById(1L)).thenReturn(product);
        when(rebalanceTaskDetailMapper.selectList(any())).thenReturn(List.of(detail));
        when(wealthAccountMapper.selectList(any())).thenReturn(List.of(account));
        when(accountPositionMapper.selectList(any())).thenReturn(List.of(position(11, 1, 5)));
        when(rebalanceTaskAccountMapper.batchInsert(any())).thenReturn(1);
        when(tradeOrderMapper.insert(any(TradeOrder.class))).thenThrow(new DuplicateKeyException("dup"));

        BusinessException exception = assertThrows(BusinessException.class,
                () -> rebalanceTaskService.generateOrders(1L));

        assertEquals(409, exception.getCode());
    }

    @Test
    void generateOrdersWithInvalidTaskStatusThrowsBusinessException() {
        RebalanceTask task = new RebalanceTask();
        task.setId(2L);
        task.setStatus("SUBMITTED");
        when(rebalanceTaskMapper.selectByIdForUpdate(2L)).thenReturn(task);
        when(tradeOrderMapper.selectCount(any())).thenReturn(0L);

        BusinessException exception = assertThrows(BusinessException.class, () -> rebalanceTaskService.generateOrders(2L));

        assertEquals(400, exception.getCode());
    }

    @Test
    void approveTaskWithCreatedStatusThrowsBusinessException() {
        RebalanceTask task = new RebalanceTask();
        task.setId(3L);
        task.setStatus("CREATED");
        when(rebalanceTaskMapper.selectByIdForUpdate(3L)).thenReturn(task);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> rebalanceTaskService.approveTask(3L, null));

        assertEquals(400, exception.getCode());
        verify(rebalanceTaskMapper, never()).updateById(any(RebalanceTask.class));
        verify(approvalLogMapper, never()).insert(any(RebalanceApprovalLog.class));
    }

    @Test
    void previewChecksPositiveFundSetIncludingUnchangedHoldingsAndRechecksAtGeneration() {
        RebalanceTask task = new RebalanceTask();
        task.setId(1L);
        task.setStatus("APPROVED");
        task.setProductId(1L);
        RebalanceTaskResponse response = new RebalanceTaskResponse();
        response.setTaskId(1L);
        response.setStatus("APPROVED");
        response.setProductId(1L);
        when(rebalanceTaskMapper.selectTaskDetail(1L)).thenReturn(response);
        when(rebalanceTaskMapper.selectById(1L)).thenReturn(task);
        when(rebalanceTaskMapper.selectByIdForUpdate(1L)).thenReturn(task);
        PortfolioProduct listed = new PortfolioProduct();
        listed.setStatus("LISTED");
        when(portfolioProductMapper.selectById(1L)).thenReturn(listed);
        RebalanceTaskDetail buy = new RebalanceTaskDetail();
        buy.setFundId(3L);
        buy.setOldWeight(BigDecimal.ZERO);
        buy.setDiffWeight(new BigDecimal("0.1"));
        when(rebalanceTaskDetailMapper.selectList(any())).thenReturn(List.of(buy));
        when(rebalanceComparisonSnapshotMapper.selectList(any())).thenReturn(List.of(before(1, "0.6"),
                before(2, "0.4"), before(3, "0")));
        when(wealthAccountMapper.selectList(any())).thenReturn(List.of(account(11, "ACTIVE"), account(12, "ACTIVE"),
                account(13, "ACTIVE"), account(14, "SUSPENDED")));
        when(accountPositionMapper.selectList(any())).thenReturn(List.of(
                position(11, 1, 5), position(11, 1, 7), position(11, 2, 88), position(11, 3, 0),
                position(12, 1, 2), position(13, 1, 1), position(13, 2, 3), position(13, 3, 5),
                position(14, 1, 4), position(14, 2, 6))).thenReturn(List.of(position(11, 1, 5)));
        var screening = rebalanceTaskService.getTaskDetail(1L).getAccountScreening();
        assertEquals(1, screening.getMatched().size());
        assertEquals(11L, screening.getMatched().get(0).getWealthAccountId());
        assertEquals(3, screening.getExcluded().size());
        assertEquals("缺少 基金 #2", screening.getExcluded().get(0).getExclusionReason());
        assertEquals("多持 基金 #3", screening.getExcluded().get(1).getExclusionReason());
        assertEquals("账户非有效状态", screening.getExcluded().get(2).getExclusionReason());
        BusinessException failure = assertThrows(BusinessException.class, () -> rebalanceTaskService.generateOrders(1L));
        assertEquals(400, failure.getCode());
        verify(tradeOrderMapper, never()).insert(any(TradeOrder.class));
        verify(rebalanceTaskAccountMapper, never()).batchInsert(any());
        verify(rebalanceTaskMapper, never()).updateById(any(RebalanceTask.class));
    }

    private static WealthAccount account(long id, String status) {
        WealthAccount account = new WealthAccount();
        account.setId(id);
        account.setProductId(1L);
        account.setStatus(status);
        return account;
    }

    private static RebalanceComparisonSnapshot before(long fundId, String weight) {
        RebalanceComparisonSnapshot item = new RebalanceComparisonSnapshot();
        item.setFundId(fundId);
        item.setBeforeWeight(new BigDecimal(weight));
        return item;
    }

    private static AccountPosition position(long account, long fund, long shares) {
        AccountPosition position = new AccountPosition();
        position.setWealthAccountId(account);
        position.setFundId(fund);
        position.setShareAmount(BigDecimal.valueOf(shares));
        return position;
    }
}
