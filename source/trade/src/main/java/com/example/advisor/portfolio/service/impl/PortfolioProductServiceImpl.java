package com.example.advisor.portfolio.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.dto.AvailableStrategyResponse;
import com.example.advisor.portfolio.dto.PortfolioHoldingItemRequest;
import com.example.advisor.portfolio.dto.PortfolioHoldingResponse;
import com.example.advisor.portfolio.dto.PortfolioHoldingSaveRequest;
import com.example.advisor.portfolio.dto.PortfolioPerformanceSummaryResponse;
import com.example.advisor.portfolio.dto.PortfolioProductAssetAllocationRequest;
import com.example.advisor.portfolio.dto.PortfolioProductAssetAllocationResponse;
import com.example.advisor.portfolio.dto.PortfolioProductChartsResponse;
import com.example.advisor.portfolio.dto.PortfolioProductCreateRequest;
import com.example.advisor.portfolio.dto.PortfolioProductFormRequest;
import com.example.advisor.portfolio.dto.PortfolioProductDetailResponse;
import com.example.advisor.portfolio.dto.PortfolioProductQueryRequest;
import com.example.advisor.portfolio.dto.PortfolioProductRiskMetricResponse;
import com.example.advisor.portfolio.dto.PortfolioProductResponse;
import com.example.advisor.portfolio.dto.PortfolioProductRuleResponse;
import com.example.advisor.portfolio.dto.PortfolioProductStatusUpdateRequest;
import com.example.advisor.portfolio.dto.PortfolioProductUpdateRequest;
import com.example.advisor.portfolio.dto.PortfolioProductVersionResponse;
import com.example.advisor.portfolio.dto.ProductApprovalResponse;
import com.example.advisor.portfolio.dto.ProductApprovalSubmitRequest;
import com.example.advisor.portfolio.dto.ProductDisclosureQueryRequest;
import com.example.advisor.portfolio.dto.ProductDisclosureResponse;
import com.example.advisor.portfolio.dto.ProductRiskRuleResponse;
import com.example.advisor.portfolio.dto.ProductPerformanceResponse;
import com.example.advisor.portfolio.dto.ProductRiskCheckResponse;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.entity.PortfolioProductAssetAllocation;
import com.example.advisor.portfolio.entity.PortfolioProductDisclosure;
import com.example.advisor.portfolio.entity.PortfolioProductRule;
import com.example.advisor.portfolio.entity.PortfolioProductRiskMetric;
import com.example.advisor.portfolio.entity.PortfolioProductVersion;
import com.example.advisor.portfolio.entity.ProductPerformance;
import com.example.advisor.portfolio.entity.ProductRiskRule;
import com.example.advisor.portfolio.entity.ProductApproval;
import com.example.advisor.portfolio.mapper.PortfolioProductAssetAllocationMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductDisclosureMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductRiskMetricMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductRuleMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductVersionMapper;
import com.example.advisor.portfolio.mapper.ProductPerformanceMapper;
import com.example.advisor.portfolio.mapper.ProductRiskRuleMapper;
import com.example.advisor.portfolio.mapper.ProductApprovalMapper;
import com.example.advisor.portfolio.service.PortfolioHoldingService;
import com.example.advisor.portfolio.service.PortfolioProductService;
import com.example.advisor.portfolio.service.ProductApprovalService;
import com.example.advisor.portfolio.service.ProductDisclosureService;
import com.example.advisor.portfolio.service.ProductPerformanceService;
import com.example.advisor.portfolio.service.ProductRiskService;
import com.example.advisor.strategy.entity.Strategy;
import com.example.advisor.strategy.entity.StrategyAssetAllocation;
import com.example.advisor.strategy.entity.StrategyHolding;
import com.example.advisor.strategy.mapper.StrategyAssetAllocationMapper;
import com.example.advisor.strategy.mapper.StrategyHoldingMapper;
import com.example.advisor.strategy.mapper.StrategyMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PortfolioProductServiceImpl implements PortfolioProductService {

    private static final BigDecimal RISK_FREE_RATE = new BigDecimal("0.02");
    private static final Set<String> PRODUCT_STATUSES = Set.of(
            "DRAFT", "SUBMITTED", "UNDER_REVIEW", "PENDING_APPROVAL", "APPROVED", "REJECTED",
            "LISTED", "SUSPENDED", "OFFLINE", "TERMINATED"
    );

    private final PortfolioProductMapper portfolioProductMapper;
    private final HandoffProductIntegrity handoff;
    private final com.example.advisor.trade.service.impl.TradeCalendar calendar;
    private final StrategyMapper strategyMapper;
    private final PortfolioHoldingService portfolioHoldingService;
    private final ProductPerformanceService productPerformanceService;
    private final ProductApprovalService productApprovalService;
    private final ProductRiskRuleMapper productRiskRuleMapper;
    private final ProductPerformanceMapper productPerformanceMapper;
    private final ProductApprovalMapper productApprovalMapper;
    private final PortfolioProductRuleMapper portfolioProductRuleMapper;
    private final PortfolioProductDisclosureMapper portfolioProductDisclosureMapper;
    private final PortfolioProductAssetAllocationMapper portfolioProductAssetAllocationMapper;
    private final PortfolioProductRiskMetricMapper portfolioProductRiskMetricMapper;
    private final PortfolioProductVersionMapper portfolioProductVersionMapper;
    private final StrategyHoldingMapper strategyHoldingMapper;
    private final StrategyAssetAllocationMapper strategyAssetAllocationMapper;
    private final ProductRiskService productRiskService;
    private final ProductDisclosureService productDisclosureService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createProduct(PortfolioProductCreateRequest request) {
        return createProduct(request, true, false);
    }

    private Long createProduct(PortfolioProductCreateRequest request, boolean useStrategyDefaults, boolean fromHandoff) {
        validateCreateRequest(request);
        Strategy strategy = null;
        if (request.getStrategyId() != null) {
            var digest=strategyMapper.lockResearchSignal(request.getStrategyId());
            if ((digest != null) != fromHandoff)
                throw new BusinessException(409, "研究交接策略须通过投研交接页面回测并生成对应产品");
            strategy = strategyMapper.selectById(request.getStrategyId());
            if (strategy == null) {
                throw new BusinessException(400, "strategy does not exist");
            }
            if (!"ACTIVE".equalsIgnoreCase(String.valueOf(strategy.getStatus()))) {
                throw new BusinessException(400, "only active strategy can create product");
            }
        }

        String productCode = request.getProductCode().trim();
        assertProductCodeNotDuplicated(productCode, null);

        PortfolioProduct product = new PortfolioProduct();
        product.setProductCode(productCode);
        product.setProductName(request.getProductName().trim());
        product.setStrategyId(strategy == null ? null : strategy.getId());
        product.setStrategyVersion(strategy == null ? null : strategy.getVersion());
        product.setRiskLevel(request.getRiskLevel().trim().toUpperCase(Locale.ROOT));
        product.setTargetReturn(request.getTargetReturn() == null && strategy != null ? strategy.getTargetReturn() : request.getTargetReturn());
        product.setInvestmentHorizon(firstText(request.getInvestmentHorizon(), strategy == null ? null : strategy.getInvestmentHorizon(), request.getInvestPeriod()));
        product.setMinHoldingDays(request.getMinHoldingDays());
        product.setSuitableCustomer(firstText(request.getSuitableCustomer(), strategy == null ? null : strategy.getApplicableCustomer()));
        product.setProductTags(trimToNull(request.getProductTags()));
        product.setProductSummary(firstText(request.getProductSummary(), request.getDescription(), strategy == null ? null : strategy.getInvestmentObjective()));
        product.setInvestPeriod(normalizeUpper(firstText(request.getInvestPeriod(), request.getInvestmentHorizon(), strategy == null ? null : strategy.getInvestmentHorizon())));
        product.setProductType(normalizeUpper(firstText(request.getProductType(), strategy == null ? "CUSTOM_PRODUCT" : deriveProductType(strategy.getStrategyType()))));
        product.setDescription(trimToNull(request.getDescription()));
        product.setVersion(1);
        product.setCurrentScale(request.getCurrentScale());
        product.setScaleLimit(request.getScaleLimit());
        var actor = com.example.advisor.auth.service.impl.WorkspaceAccess.operator();
        if(actor!=null){product.setCreatorId(actor.id());product.setCreatorName(actor.name());}
        else product.setCreatorName(trimToNull(request.getCreatorName()));
        product.setStatus("DRAFT");

        try {
            int insertCount = portfolioProductMapper.insert(product);
            if (insertCount != 1 || product.getId() == null) {
            throw new BusinessException(500, "组合产品创建失败");
            }
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException(400, "productCode already exists");
        }
        saveForm(product.getId(),request.getFormMetadata());
        if(request.getInitialRule()!=null) initializeRule(product.getId(),request.getInitialRule());
        if (useStrategyDefaults) {
            if (strategy != null) syncStrategy(product.getId());
            createVersionSnapshot(product.getId(), "DRAFT");
        }
        return product.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveProductForm(PortfolioProductFormRequest request) {
        Long id=request.productId();
        if (id == null) {
            if (request.product().getInitialRule()==null)
                throw new BusinessException(400, "请填写初始交易规则");
            // An explicit form must not first import a different strategy portfolio.
            id=createProduct(request.product(), false, false);
        } else {
            if (request.product().getInitialRule()!=null)
                throw new BusinessException(400, "已有产品请通过规则管理修改费率和确认周期");
            var update=new PortfolioProductUpdateRequest();
            org.springframework.beans.BeanUtils.copyProperties(request.product(), update);
            updateProduct(id, update);
        }
        if (portfolioProductMapper.isResearchProduct(id)) {
            handoff.checkFormHoldings(portfolioHoldingService.listHoldings(id), request.holdings());
        } else {
            var positions=new PortfolioHoldingSaveRequest();
            positions.setProductId(id);
            positions.setHoldings(request.holdings());
            saveProductHoldings(positions);
        }
        if (request.productId()==null) createVersionSnapshot(id, "DRAFT");
        if (request.submit()) {
            var review=new ProductApprovalSubmitRequest();
            review.setProductId(id);
            review.setOpinion(request.opinion());
            productApprovalService.submitApproval(review);
        }
        return id;
    }

    // Keep both the standalone holdings editor and the full form consistent.
    // Drafts can contain one asset type. Submission still requires at least two.
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveProductHoldings(PortfolioHoldingSaveRequest request) {
        portfolioHoldingService.saveHoldings(request);
        Long productId=request.getProductId();
        var weights=new java.util.TreeMap<String, BigDecimal>();
        for (var holding : portfolioHoldingService.listHoldings(productId)) {
            String type=com.unified.flow.FlowBook.assetClass(holding.getFundType());
            weights.merge(type,holding.getTargetWeight(),BigDecimal::add);
        }
        var allocations=new ArrayList<PortfolioProductAssetAllocationRequest>();
        weights.forEach((asset, weight) -> {
            var row=new PortfolioProductAssetAllocationRequest();
            row.setAssetType(asset);
            row.setTargetRatio(weight);
            row.setLowerLimit(BigDecimal.ZERO);
            row.setUpperLimit(BigDecimal.ONE);
            row.setSortNo(allocations.size()+1);
            allocations.add(row);
        });
        replaceAssetAllocations(productId, allocations);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createProductFromStrategy(Long strategyId, PortfolioProductCreateRequest request) {
        request.setStrategyId(strategyId);
        return createProduct(request);
    }

    // Only called by the transactional handoff workflow after the linked test succeeds.
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createHandoffProduct(Long strategyId, PortfolioProductCreateRequest request) {
        request.setStrategyId(strategyId);
        return createProduct(request, true, true);
    }

    @Override
    public List<AvailableStrategyResponse> listAvailableStrategies() {
        var reserved = new HashSet<>(portfolioProductMapper.researchStrategies());
        return portfolioProductMapper.selectAvailableStrategies().stream()
                .filter(item -> !reserved.contains(item.getStrategyId())).toList();
    }

    @Override
    public PageResult<PortfolioProductResponse> searchProducts(PortfolioProductQueryRequest request) {
        normalizeRiskFilters(request);
        request.setIncludeTestData(shouldIncludeTestData(request));
        Page<PortfolioProductResponse> page = new Page<>(request.getPageNo(), request.getPageSize());
        Page<PortfolioProductResponse> resultPage = portfolioProductMapper.selectProductPage(page, request);
        return PageResult.<PortfolioProductResponse>builder()
                .records(resultPage.getRecords())
                .total(resultPage.getTotal())
                .pageNo(resultPage.getCurrent())
                .pageSize(resultPage.getSize())
                .build();
    }

    private void normalizeRiskFilters(PortfolioProductQueryRequest request) {
        request.setRiskLevel(normalizeUpper(request.getRiskLevel()));
        String riskCategory = normalizeUpper(request.getRiskCategory());
        request.setRiskCategory(riskCategory);
        if (!StringUtils.hasText(riskCategory)) {
            request.setRiskLevels(null);
            return;
        }
        request.setRiskLevels(switch (riskCategory) {
            case "STABLE" -> List.of("LOW", "MEDIUM_LOW");
            case "BALANCED" -> List.of("MEDIUM");
            case "AGGRESSIVE" -> List.of("MEDIUM_HIGH", "HIGH");
            default -> throw new BusinessException(400, "unsupported riskCategory: " + riskCategory);
        });
    }

    private boolean shouldIncludeTestData(PortfolioProductQueryRequest request) {
        return containsTestMarker(request.getProductCode()) || containsTestMarker(request.getKeyword()) || containsTestMarker(request.getProductName());
    }

    private boolean containsTestMarker(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return normalized.contains("e2e_")
                || normalized.contains("portfolio product")
                || normalized.contains("smoke test product");
    }

    @Override
    public PortfolioProductDetailResponse getProductDetail(Long productId) {
        PortfolioProductResponse product = portfolioProductMapper.selectProductDetail(productId);
        if (product == null) {
            throw new BusinessException(404, "组合产品不存在");
        }

        PortfolioProductDetailResponse detail = new PortfolioProductDetailResponse();
        detail.setProductId(product.getProductId());
        detail.setInvestmentLocked(portfolioProductMapper.isResearchProduct(productId));
        detail.setProductCode(product.getProductCode());
        detail.setProductName(product.getProductName());
        detail.setStrategyId(product.getStrategyId());
        detail.setStrategyName(product.getStrategyName());
        detail.setStrategyVersion(product.getStrategyVersion());
        detail.setRiskLevel(product.getRiskLevel());
        detail.setTargetReturn(product.getTargetReturn());
        detail.setInvestmentHorizon(product.getInvestmentHorizon());
        detail.setMinHoldingDays(product.getMinHoldingDays());
        detail.setSuitableCustomer(product.getSuitableCustomer());
        detail.setProductTags(product.getProductTags());
        detail.setProductSummary(product.getProductSummary());
        detail.setInvestPeriod(product.getInvestPeriod());
        detail.setProductType(product.getProductType());
        detail.setDescription(product.getDescription());
        String meta=portfolioProductMapper.productForm(productId);
        if(meta!=null) {
            try {detail.setFormMetadata((com.fasterxml.jackson.databind.node.ObjectNode)new com.fasterxml.jackson.databind.ObjectMapper().readTree(meta));}
            catch(java.io.IOException e){throw new BusinessException(409,"产品说明数据无效");}
        }
        detail.setStatus(product.getStatus());
        detail.setListedTime(product.getListedTime());
        detail.setVersion(product.getVersion());
        detail.setCurrentScale(product.getCurrentScale());
        detail.setScaleLimit(product.getScaleLimit());
        detail.setCreatorName(product.getCreatorName());
        detail.setHoldings(portfolioHoldingService.listHoldings(productId));
        detail.setAssetAllocations(listAssetAllocations(productId));
        detail.setPerformanceList(productPerformanceService.listPerformance(productId));
        detail.setApprovals(productApprovalService.listApprovals(productId));
        detail.setRiskRules(listRiskRules(productId));
        detail.setRule(toRuleResponse(selectProductRule(productId)));
        detail.setDisclosures(productDisclosureService.listDisclosures(productId, new ProductDisclosureQueryRequest()).getRecords());
        detail.setRiskMetrics(listRiskMetrics(productId));
        detail.setVersions(listVersions(productId));
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateProduct(Long productId, PortfolioProductUpdateRequest request) {
        portfolioProductMapper.checkHandoffEditable(productId);
        PortfolioProduct product = getRequiredProduct(productId);
        if ("TERMINATED".equals(product.getStatus())) {
            throw new BusinessException(400, "terminated product cannot be modified");
        }
        if (portfolioProductMapper.isResearchProduct(productId)) {
            handoff.amendCopy(product, request);
            saveForm(productId,request.getFormMetadata());
            if (portfolioProductMapper.updateById(product)!=1)
                throw new BusinessException(500, "组合产品更新失败");
            return;
        }
        Strategy strategy = null;
        if (request.getStrategyId() != null) {
            if (strategyMapper.lockResearchSignal(request.getStrategyId())!=null)
                throw new BusinessException(409, "研究交接策略请通过投研交接页面生成新版本");
            strategy = strategyMapper.selectById(request.getStrategyId());
            if (strategy == null || !"ACTIVE".equals(strategy.getStatus())) {
                throw new BusinessException(400, "请使用已启用的策略");
            }
        }

        String productCode = request.getProductCode().trim();
        assertProductCodeNotDuplicated(productCode, productId);
        if ("LISTED".equals(product.getStatus()) || "SUSPENDED".equals(product.getStatus())) {
            assertListedCoreFieldsNotChanged(product, request, productCode);
        }

        if (strategy == null && product.getStrategyId()!=null && request.getFormMetadata()!=null) {
            // MyBatis skips null fields on updateById. Explicitly clear an unlinked strategy.
            portfolioProductMapper.clearStrategy(productId);
        }
        product.setProductCode(productCode);
        product.setProductName(request.getProductName().trim());
        product.setStrategyId(request.getStrategyId());
        product.setStrategyVersion(strategy == null ? null : strategy.getVersion());
        product.setRiskLevel(request.getRiskLevel().trim().toUpperCase(Locale.ROOT));
        product.setTargetReturn(request.getTargetReturn() == null && strategy != null ? strategy.getTargetReturn() : request.getTargetReturn());
        product.setInvestmentHorizon(firstText(request.getInvestmentHorizon(), strategy == null ? null : strategy.getInvestmentHorizon(), request.getInvestPeriod()));
        product.setMinHoldingDays(request.getMinHoldingDays());
        product.setSuitableCustomer(firstText(request.getSuitableCustomer(), strategy == null ? null : strategy.getApplicableCustomer()));
        product.setProductTags(trimToNull(request.getProductTags()));
        product.setProductSummary(firstText(request.getProductSummary(), request.getDescription(), strategy == null ? null : strategy.getInvestmentObjective()));
        product.setInvestPeriod(normalizeUpper(firstText(request.getInvestPeriod(), request.getInvestmentHorizon(), strategy == null ? null : strategy.getInvestmentHorizon())));
        product.setProductType(normalizeUpper(firstText(request.getProductType(), strategy == null ? "CUSTOM_PRODUCT" : deriveProductType(strategy.getStrategyType()))));
        product.setDescription(trimToNull(request.getDescription()));
        product.setCurrentScale(request.getCurrentScale());
        product.setScaleLimit(request.getScaleLimit());
        if(request.getFormMetadata()!=null){
            if(!Set.of("DRAFT","REJECTED").contains(product.getStatus()))
                throw new BusinessException(409,"请另建草稿，已送审或生效的产品不能直接改变说明和开关");
            saveForm(productId,request.getFormMetadata());
        }
        if (portfolioProductMapper.updateById(product) != 1) {
            throw new BusinessException(500, "组合产品更新失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long productId, PortfolioProductStatusUpdateRequest request) {
        portfolioProductMapper.lockHandoffStatus(productId);
        PortfolioProduct product = getRequiredProduct(productId);
        String targetStatus = normalizeUpper(request.getStatus());
        if (!PRODUCT_STATUSES.contains(targetStatus)) {
            throw new BusinessException(400, "unsupported product status: " + targetStatus);
        }
        if (Set.of("APPROVED","REJECTED").contains(targetStatus)) {
            throw new BusinessException(400,"请通过审核任务处理，不能直接修改审批结果");
        }
        if (com.example.advisor.auth.service.impl.WorkspaceAccess.operator()!=null
                && Set.of("DRAFT","UNDER_REVIEW","SUBMITTED","PENDING_APPROVAL").contains(targetStatus)) {
            throw new BusinessException(400,"请使用提交审核或撤回审核操作");
        }
        validateStatusTransition(product.getStatus(), targetStatus);
        applyStatus(product, targetStatus);
        if (portfolioProductMapper.updateById(product) != 1) {
            throw new BusinessException(500, "组合产品状态更新失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void listProduct(Long productId) {
        portfolioProductMapper.lockHandoffStatus(productId);
        PortfolioProduct product = getRequiredProduct(productId);
        if (!"APPROVED".equals(product.getStatus()) && !"SUSPENDED".equals(product.getStatus())) {
            throw new BusinessException(400, "only APPROVED or SUSPENDED product can be listed");
        }
        applyStatus(product, "LISTED");
        if (portfolioProductMapper.updateById(product) != 1) {
            throw new BusinessException(500, "组合产品上架失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void suspendProduct(Long productId) {
        portfolioProductMapper.lockHandoffStatus(productId);
        PortfolioProduct product = getRequiredProduct(productId);
        if (!"LISTED".equals(product.getStatus())) {
            throw new BusinessException(400, "only LISTED product can be suspended");
        }
        applyStatus(product, "SUSPENDED");
        if (portfolioProductMapper.updateById(product) != 1) {
            throw new BusinessException(500, "组合产品暂停失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resumeProduct(Long productId) {
        portfolioProductMapper.lockHandoffStatus(productId);
        PortfolioProduct product = getRequiredProduct(productId);
        if (!"SUSPENDED".equals(product.getStatus())) {
            throw new BusinessException(400, "only SUSPENDED product can be resumed");
        }
        applyStatus(product, "LISTED");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void offlineProduct(Long productId) {
        portfolioProductMapper.lockHandoffStatus(productId);
        PortfolioProduct product = getRequiredProduct(productId);
        if (!"LISTED".equals(product.getStatus()) && !"SUSPENDED".equals(product.getStatus())) {
            throw new BusinessException(400, "only LISTED or SUSPENDED product can be offline");
        }
        applyStatus(product, "OFFLINE");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void terminateProduct(Long productId) {
        portfolioProductMapper.lockHandoffStatus(productId);
        PortfolioProduct product = getRequiredProduct(productId);
        if ("TERMINATED".equals(product.getStatus())) {
            return;
        }
        if ("DRAFT".equals(product.getStatus())) {
            throw new BusinessException(400, "draft product cannot be terminated directly");
        }
        applyStatus(product, "TERMINATED");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void withdrawAudit(Long productId) {
        portfolioProductMapper.lockHandoffStatus(productId);
        PortfolioProduct product = getRequiredProduct(productId);
        if (!Set.of("SUBMITTED", "UNDER_REVIEW", "PENDING_APPROVAL").contains(product.getStatus())) {
            throw new BusinessException(400, "only submitted product can withdraw audit");
        }
        productApprovalMapperCancelPending(productId);
        applyStatus(product, "DRAFT");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void syncStrategy(Long productId) {
        portfolioProductMapper.checkInvestmentEditable(productId);
        PortfolioProduct product = getRequiredProduct(productId);
        if (!Set.of("DRAFT", "REJECTED").contains(product.getStatus())) {
            throw new BusinessException(400, "only draft or rejected product can sync strategy");
        }
        if (product.getStrategyId() == null) {
            throw new BusinessException(400, "custom product has no strategy to sync");
        }
        Strategy strategy = strategyMapper.selectById(product.getStrategyId());
        if (strategy == null || !"ACTIVE".equalsIgnoreCase(String.valueOf(strategy.getStatus()))) {
            throw new BusinessException(400, "active strategy does not exist");
        }

        List<StrategyHolding> strategyHoldings = strategyHoldingMapper.selectList(new LambdaQueryWrapper<StrategyHolding>()
                .eq(StrategyHolding::getStrategyId, product.getStrategyId())
                .orderByAsc(StrategyHolding::getSortNo)
                .orderByAsc(StrategyHolding::getId));
        if (CollectionUtils.isEmpty(strategyHoldings)) {
            throw new BusinessException(400, "strategy holdings cannot be empty");
        }
        PortfolioHoldingSaveRequest holdingRequest = new PortfolioHoldingSaveRequest();
        holdingRequest.setProductId(productId);
        List<PortfolioHoldingItemRequest> items = new ArrayList<>();
        for (StrategyHolding holding : strategyHoldings) {
            PortfolioHoldingItemRequest item = new PortfolioHoldingItemRequest();
            item.setFundId(holding.getFundId());
            item.setTargetWeight(holding.getTargetWeight());
            item.setMinWeight(holding.getLowerLimit());
            item.setMaxWeight(holding.getUpperLimit());
            item.setSortNo(holding.getSortNo() == null ? 0 : holding.getSortNo());
            items.add(item);
        }
        holdingRequest.setHoldings(items);
        portfolioHoldingService.saveHoldings(holdingRequest);

        List<StrategyAssetAllocation> strategyAllocations = strategyAssetAllocationMapper.selectList(
                new LambdaQueryWrapper<StrategyAssetAllocation>()
                        .eq(StrategyAssetAllocation::getStrategyId, product.getStrategyId())
                        .orderByAsc(StrategyAssetAllocation::getSortNo)
                        .orderByAsc(StrategyAssetAllocation::getId));
        List<PortfolioProductAssetAllocationRequest> allocationRequests = new ArrayList<>();
        for (StrategyAssetAllocation allocation : strategyAllocations) {
            PortfolioProductAssetAllocationRequest request = new PortfolioProductAssetAllocationRequest();
            request.setAssetType(allocation.getAssetType());
            request.setTargetRatio(allocation.getTargetRatio());
            request.setLowerLimit(allocation.getLowerLimit());
            request.setUpperLimit(allocation.getUpperLimit());
            request.setSortNo(allocation.getSortNo());
            allocationRequests.add(request);
        }
        saveAssetAllocations(productId, allocationRequests);

        product.setStrategyVersion(strategy.getVersion());
        product.setTargetReturn(product.getTargetReturn() == null ? strategy.getTargetReturn() : product.getTargetReturn());
        product.setInvestmentHorizon(firstText(product.getInvestmentHorizon(), strategy.getInvestmentHorizon()));
        product.setSuitableCustomer(firstText(product.getSuitableCustomer(), strategy.getApplicableCustomer()));
        product.setProductSummary(firstText(product.getProductSummary(), strategy.getInvestmentObjective(), strategy.getDescription()));
        portfolioProductMapper.updateById(product);
        createVersionSnapshot(productId, "SYNCED");
    }

    @Override
    public List<PortfolioProductAssetAllocationResponse> listAssetAllocations(Long productId) {
        getRequiredProduct(productId);
        return portfolioProductAssetAllocationMapper.selectList(new LambdaQueryWrapper<PortfolioProductAssetAllocation>()
                        .eq(PortfolioProductAssetAllocation::getProductId, productId)
                        .orderByAsc(PortfolioProductAssetAllocation::getSortNo)
                        .orderByAsc(PortfolioProductAssetAllocation::getId))
                .stream()
                .map(this::toAssetAllocationResponse)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveAssetAllocations(Long productId, List<PortfolioProductAssetAllocationRequest> requests) {
        portfolioProductMapper.checkInvestmentEditable(productId);
        getRequiredProduct(productId);
        validateAssetAllocations(requests);
        replaceAssetAllocations(productId, requests);
    }

    private void replaceAssetAllocations(Long productId, List<PortfolioProductAssetAllocationRequest> requests) {
        portfolioProductAssetAllocationMapper.delete(new LambdaQueryWrapper<PortfolioProductAssetAllocation>()
                .eq(PortfolioProductAssetAllocation::getProductId, productId));
        for (PortfolioProductAssetAllocationRequest request : requests) {
            PortfolioProductAssetAllocation allocation = new PortfolioProductAssetAllocation();
            allocation.setProductId(productId);
            allocation.setAssetType(normalizeUpper(request.getAssetType()));
            allocation.setTargetRatio(request.getTargetRatio());
            allocation.setLowerLimit(request.getLowerLimit());
            allocation.setUpperLimit(request.getUpperLimit());
            allocation.setSortNo(request.getSortNo() == null ? 0 : request.getSortNo());
            portfolioProductAssetAllocationMapper.insert(allocation);
        }
    }

    @Override
    public ProductRiskCheckResponse validateProduct(Long productId) {
        return productRiskService.checkProductRisk(productId);
    }

    @Override
    public List<ProductPerformanceResponse> listNav(Long productId) {
        return productPerformanceService.listPerformance(productId);
    }

    @Override
    public List<ProductPerformanceResponse> listPerformance(Long productId) {
        return productPerformanceService.listPerformance(productId);
    }

    @Override
    public List<PortfolioProductRiskMetricResponse> listRiskMetrics(Long productId) {
        getRequiredProduct(productId);
        return portfolioProductRiskMetricMapper.selectList(new LambdaQueryWrapper<PortfolioProductRiskMetric>()
                        .eq(PortfolioProductRiskMetric::getProductId, productId)
                        .orderByDesc(PortfolioProductRiskMetric::getCalculationDate)
                        .orderByDesc(PortfolioProductRiskMetric::getId))
                .stream()
                .map(this::toRiskMetricResponse)
                .toList();
    }

    @Override
    public PortfolioPerformanceSummaryResponse getPerformanceSummary(Long productId) {
        getRequiredProduct(productId);
        List<ProductPerformance> performances = listPerformanceAsc(productId);
        PortfolioPerformanceSummaryResponse response = new PortfolioPerformanceSummaryResponse();
        response.setProductId(productId);
        if (performances.isEmpty()) {
            return response;
        }

        ProductPerformance first = performances.get(0);
        ProductPerformance latest = performances.get(performances.size() - 1);
        response.setLatestDate(latest.getPerformanceDate());
        response.setLatestNav(latest.getNav());
        response.setReturn1w(calculatePeriodReturn(performances, latest, 7));
        response.setReturn1m(calculatePeriodReturn(performances, latest, 30));
        response.setReturn3m(calculatePeriodReturn(performances, latest, 90));
        response.setReturn6m(calculatePeriodReturn(performances, latest, 180));
        response.setReturn1y(calculatePeriodReturn(performances, latest, 365));
        response.setReturnSinceInception(calculateReturn(first.getNav(), latest.getNav()));
        response.setMaxDrawdown(calculateMaxDrawdown(performances));
        response.setVolatility(calculateVolatility(performances));
        response.setSharpeRatio(calculateSharpeRatio(performances, response.getVolatility()));
        return response;
    }

    @Override
    public PortfolioProductChartsResponse getCharts(Long productId) {
        PortfolioProductChartsResponse response = new PortfolioProductChartsResponse();
        PortfolioProductResponse productInfo = portfolioProductMapper.selectProductDetail(productId);
        if (productInfo == null) {
            throw new BusinessException(404, "组合产品不存在");
        }
        response.setProductInfo(productInfo);

        List<ProductPerformance> performances = listPerformanceAsc(productId);
        BigDecimal firstNav = performances.isEmpty() ? null : performances.get(0).getNav();
        for (ProductPerformance performance : performances) {
            PortfolioProductChartsResponse.DateValueItem navPoint = new PortfolioProductChartsResponse.DateValueItem();
            navPoint.setDate(performance.getPerformanceDate());
            navPoint.setValue(performance.getNav());
            response.getNavLine().add(navPoint);

            PortfolioProductChartsResponse.DateValueItem returnPoint = new PortfolioProductChartsResponse.DateValueItem();
            returnPoint.setDate(performance.getPerformanceDate());
            returnPoint.setValue(performance.getCumulativeReturn() != null
                    ? performance.getCumulativeReturn()
                    : calculateReturn(firstNav, performance.getNav()));
            response.getReturnLine().add(returnPoint);
        }

        List<PortfolioHoldingResponse> holdings = portfolioHoldingService.listHoldings(productId);
        for (PortfolioHoldingResponse holding : holdings) {
            PortfolioProductChartsResponse.NameValueItem weightItem = new PortfolioProductChartsResponse.NameValueItem();
            weightItem.setName(StringUtils.hasText(holding.getFundName()) ? holding.getFundName() : String.valueOf(holding.getFundId()));
            weightItem.setValue(defaultZero(holding.getTargetWeight()));
            response.getHoldingWeightPie().add(weightItem);

            // Contributions require a dated valuation period, not an allocation percentage.
        }

        List<PortfolioProductDisclosure> disclosures = portfolioProductDisclosureMapper.selectList(
                new LambdaQueryWrapper<PortfolioProductDisclosure>()
                        .eq(PortfolioProductDisclosure::getProductId, productId)
                        .eq(PortfolioProductDisclosure::getStatus, "PUBLISHED")
                        .eq(PortfolioProductDisclosure::getVisibilityScope, "PUBLIC")
                        .orderByDesc(PortfolioProductDisclosure::getPublishTime)
                        .orderByDesc(PortfolioProductDisclosure::getId)
                        .last("LIMIT 20"));
        for (PortfolioProductDisclosure disclosure : disclosures) {
            if(!"PUBLIC".equals(disclosure.getVisibilityScope()) || !"PUBLISHED".equals(disclosure.getStatus())
                    || (disclosure.getPublishTime()!=null && disclosure.getPublishTime().isAfter(java.time.LocalDateTime.now()))) continue;
            PortfolioProductChartsResponse.TimelineItem item = new PortfolioProductChartsResponse.TimelineItem();
            item.setId(disclosure.getId());
            item.setTitle(disclosure.getTitle());
            item.setType(disclosure.getDisclosureType());
            item.setStatus(disclosure.getStatus());
            item.setTime(disclosure.getPublishTime());
            response.getDisclosureTimeline().add(item);
        }

        PortfolioProductRule rule = selectProductRule(productId);
        response.setTradeRuleSummary(rule == null ? null : toRuleResponse(rule));
        return response;
    }

    public PortfolioProduct getRequiredProduct(Long productId) {
        PortfolioProduct product = portfolioProductMapper.selectById(productId);
        if (product == null) {
            throw new BusinessException(404, "组合产品不存在");
        }
        return product;
    }

    private List<ProductRiskRuleResponse> listRiskRules(Long productId) {
        return productRiskRuleMapper.selectList(new LambdaQueryWrapper<ProductRiskRule>()
                        .eq(ProductRiskRule::getProductId, productId)
                        .orderByAsc(ProductRiskRule::getId))
                .stream()
                .map(rule -> {
                    ProductRiskRuleResponse response = new ProductRiskRuleResponse();
                    response.setRuleId(rule.getId());
                    response.setProductId(rule.getProductId());
                    response.setRuleCode(rule.getRuleCode());
                    response.setRuleName(rule.getRuleName());
                    response.setRuleValue(rule.getRuleValue());
                    response.setEnabled(rule.getEnabled());
                    return response;
                })
                .toList();
    }

    private void validateCreateRequest(PortfolioProductCreateRequest request) {
        if (!StringUtils.hasText(request.getProductCode())) {
            throw new BusinessException(400, "productCode cannot be blank");
        }
        if (!StringUtils.hasText(request.getProductName())) {
            throw new BusinessException(400, "productName cannot be blank");
        }
        if (!StringUtils.hasText(request.getRiskLevel())) {
            throw new BusinessException(400, "riskLevel cannot be blank");
        }
    }

    private void assertProductCodeNotDuplicated(String productCode, Long excludeProductId) {
        LambdaQueryWrapper<PortfolioProduct> wrapper = new LambdaQueryWrapper<PortfolioProduct>()
                .eq(PortfolioProduct::getProductCode, productCode);
        if (excludeProductId != null) {
            wrapper.ne(PortfolioProduct::getId, excludeProductId);
        }
        long count = portfolioProductMapper.selectCount(wrapper);
        if (count > 0) {
            throw new BusinessException(400, "productCode already exists");
        }
    }

    private void assertListedCoreFieldsNotChanged(PortfolioProduct product, PortfolioProductUpdateRequest request, String productCode) {
        if (!safeEquals(product.getProductCode(), productCode)
                || !safeEquals(product.getStrategyId(), request.getStrategyId())
                || !safeEquals(normalizeUpper(product.getRiskLevel()), normalizeUpper(request.getRiskLevel()))
                || !safeEquals(normalizeUpper(product.getProductType()), normalizeUpper(request.getProductType()))) {
            throw new BusinessException(400, "listed or suspended product core fields cannot be modified directly");
        }
    }

    private void validateStatusTransition(String currentStatus, String targetStatus) {
        if ("TERMINATED".equals(currentStatus)) {
            throw new BusinessException(400, "terminated product status cannot be changed");
        }
        if (safeEquals(currentStatus, targetStatus)) {
            return;
        }
        boolean allowed = switch (currentStatus == null ? "" : currentStatus) {
            case "DRAFT" -> Set.of("SUBMITTED", "UNDER_REVIEW", "PENDING_APPROVAL", "TERMINATED").contains(targetStatus);
            case "SUBMITTED", "UNDER_REVIEW", "PENDING_APPROVAL" -> Set.of("UNDER_REVIEW", "APPROVED", "REJECTED", "DRAFT", "TERMINATED").contains(targetStatus);
            case "REJECTED" -> Set.of("DRAFT", "SUBMITTED", "UNDER_REVIEW", "PENDING_APPROVAL", "TERMINATED").contains(targetStatus);
            case "APPROVED" -> Set.of("LISTED", "TERMINATED").contains(targetStatus);
            case "LISTED" -> Set.of("SUSPENDED", "OFFLINE", "TERMINATED").contains(targetStatus);
            case "SUSPENDED" -> Set.of("LISTED", "OFFLINE", "TERMINATED").contains(targetStatus);
            case "OFFLINE" -> Set.of("LISTED", "TERMINATED").contains(targetStatus);
            default -> false;
        };
        if (!allowed) {
            throw new BusinessException(400, "invalid product status transition: " + currentStatus + " -> " + targetStatus);
        }
    }

    private List<ProductPerformance> listPerformanceAsc(Long productId) {
        List<ProductPerformance> performances = productPerformanceMapper.selectList(new LambdaQueryWrapper<ProductPerformance>()
                .eq(ProductPerformance::getProductId, productId)
                .orderByAsc(ProductPerformance::getPerformanceDate)
                .orderByAsc(ProductPerformance::getId));
        return performances == null ? List.of() : performances.stream()
                .filter(item -> item.getPerformanceDate() != null && item.getNav() != null && item.getNav().compareTo(BigDecimal.ZERO) > 0)
                .sorted(Comparator.comparing(ProductPerformance::getPerformanceDate).thenComparing(ProductPerformance::getId))
                .toList();
    }

    private BigDecimal calculatePeriodReturn(List<ProductPerformance> performances, ProductPerformance latest, int days) {
        LocalDate targetDate = latest.getPerformanceDate().minusDays(days);
        ProductPerformance base = null;
        for (ProductPerformance performance : performances) {
            if (!performance.getPerformanceDate().isAfter(targetDate)) {
                base = performance;
            } else {
                break;
            }
        }
        return base == null ? null : calculateReturn(base.getNav(), latest.getNav());
    }

    private BigDecimal calculateReturn(BigDecimal baseNav, BigDecimal latestNav) {
        if (baseNav == null || latestNav == null || baseNav.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return latestNav.divide(baseNav, 10, RoundingMode.HALF_UP)
                .subtract(BigDecimal.ONE)
                .setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateMaxDrawdown(List<ProductPerformance> performances) {
        BigDecimal peak = BigDecimal.ZERO;
        BigDecimal maxDrawdown = BigDecimal.ZERO;
        for (ProductPerformance performance : performances) {
            BigDecimal nav = performance.getNav();
            if (nav.compareTo(peak) > 0) {
                peak = nav;
            }
            if (peak.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal drawdown = nav.divide(peak, 10, RoundingMode.HALF_UP).subtract(BigDecimal.ONE);
                if (drawdown.compareTo(maxDrawdown) < 0) {
                    maxDrawdown = drawdown;
                }
            }
        }
        return maxDrawdown.setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateVolatility(List<ProductPerformance> performances) {
        List<BigDecimal> returns = dailyReturns(performances);
        if (returns.size() < 2) {
            return null;
        }
        double mean = returns.stream().mapToDouble(BigDecimal::doubleValue).average().orElse(0);
        double variance = returns.stream()
                .mapToDouble(value -> Math.pow(value.doubleValue() - mean, 2))
                .sum() / (returns.size() - 1);
        double volatility = Math.sqrt(variance) * Math.sqrt(252);
        return BigDecimal.valueOf(volatility).setScale(6, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateSharpeRatio(List<ProductPerformance> performances, BigDecimal volatility) {
        List<BigDecimal> returns = dailyReturns(performances);
        if (CollectionUtils.isEmpty(returns) || volatility == null || volatility.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        double avgDailyReturn = returns.stream().mapToDouble(BigDecimal::doubleValue).average().orElse(0);
        BigDecimal annualReturn = BigDecimal.valueOf(avgDailyReturn * 252);
        return annualReturn.subtract(RISK_FREE_RATE)
                .divide(volatility, 6, RoundingMode.HALF_UP);
    }

    private List<BigDecimal> dailyReturns(List<ProductPerformance> performances) {
        List<BigDecimal> returns = new ArrayList<>();
        for (int index = 1; index < performances.size(); index++) {
            ProductPerformance current = performances.get(index);
            if (current.getDailyReturn() != null) {
                returns.add(current.getDailyReturn());
                continue;
            }
            ProductPerformance previous = performances.get(index - 1);
            BigDecimal periodReturn = calculateReturn(previous.getNav(), current.getNav());
            if (periodReturn != null) {
                returns.add(periodReturn);
            }
        }
        return returns;
    }

    private PortfolioProductRule selectProductRule(Long productId) {
        return portfolioProductRuleMapper.selectOne(new LambdaQueryWrapper<PortfolioProductRule>()
                .eq(PortfolioProductRule::getProductId, productId)
                .last("LIMIT 1"));
    }

    private PortfolioProductRuleResponse toRuleResponse(PortfolioProductRule rule) {
        if (rule == null) {
            return null;
        }
        PortfolioProductRuleResponse response = new PortfolioProductRuleResponse();
        response.setRuleId(rule.getId());
        response.setProductId(rule.getProductId());
        response.setMinBuyAmount(rule.getMinBuyAmount());
        response.setMinAppendAmount(rule.getMinAppendAmount());
        response.setMinRedeemAmount(rule.getMinRedeemAmount());
        response.setLockPeriodDays(rule.getLockPeriodDays());
        response.setFeeRule(rule.getFeeRule());
        response.setRedeemRule(rule.getRedeemRule());
        response.setStatus(rule.getStatus());
        response.setCreatedAt(rule.getCreatedAt());
        response.setUpdatedAt(rule.getUpdatedAt());
        return response;
    }

    private PortfolioProductAssetAllocationResponse toAssetAllocationResponse(PortfolioProductAssetAllocation allocation) {
        PortfolioProductAssetAllocationResponse response = new PortfolioProductAssetAllocationResponse();
        response.setId(allocation.getId());
        response.setProductId(allocation.getProductId());
        response.setAssetType(allocation.getAssetType());
        response.setTargetRatio(allocation.getTargetRatio());
        response.setLowerLimit(allocation.getLowerLimit());
        response.setUpperLimit(allocation.getUpperLimit());
        response.setSortNo(allocation.getSortNo());
        return response;
    }

    private PortfolioProductRiskMetricResponse toRiskMetricResponse(PortfolioProductRiskMetric metric) {
        PortfolioProductRiskMetricResponse response = new PortfolioProductRiskMetricResponse();
        response.setId(metric.getId());
        response.setProductId(metric.getProductId());
        response.setCalculationDate(metric.getCalculationDate());
        response.setAnnualReturn(metric.getAnnualReturn());
        response.setAnnualVolatility(metric.getAnnualVolatility());
        response.setMaxDrawdown(metric.getMaxDrawdown());
        response.setSharpeRatio(metric.getSharpeRatio());
        response.setSortinoRatio(metric.getSortinoRatio());
        response.setCalmarRatio(metric.getCalmarRatio());
        return response;
    }

    private PortfolioProductVersionResponse toVersionResponse(PortfolioProductVersion version) {
        PortfolioProductVersionResponse response = new PortfolioProductVersionResponse();
        response.setId(version.getId());
        response.setProductId(version.getProductId());
        response.setVersion(version.getVersion());
        response.setStatus(version.getStatus());
        response.setCreatedBy(version.getCreatedBy());
        response.setCreatedAt(version.getCreatedAt());
        return response;
    }

    private List<PortfolioProductVersionResponse> listVersions(Long productId) {
        return portfolioProductVersionMapper.selectList(new LambdaQueryWrapper<PortfolioProductVersion>()
                        .eq(PortfolioProductVersion::getProductId, productId)
                        .orderByDesc(PortfolioProductVersion::getVersion)
                        .orderByDesc(PortfolioProductVersion::getId))
                .stream()
                .map(this::toVersionResponse)
                .toList();
    }

    private void validateAssetAllocations(List<PortfolioProductAssetAllocationRequest> requests) {
        if (CollectionUtils.isEmpty(requests) || requests.size() < 2) {
            throw new BusinessException(400, "asset allocation requires at least two asset types");
        }
        Set<String> assetTypes = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        for (PortfolioProductAssetAllocationRequest request : requests) {
            String assetType = normalizeUpper(request.getAssetType());
            if (!StringUtils.hasText(assetType) || !assetTypes.add(assetType)) {
                throw new BusinessException(400, "asset type cannot be blank or duplicated");
            }
            BigDecimal target = request.getTargetRatio();
            if (target == null || target.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException(400, "targetRatio must be greater than 0");
            }
            if (request.getLowerLimit() != null && request.getLowerLimit().compareTo(target) > 0) {
                throw new BusinessException(400, "lowerLimit cannot be greater than targetRatio");
            }
            if (request.getUpperLimit() != null && request.getUpperLimit().compareTo(target) < 0) {
                throw new BusinessException(400, "upperLimit cannot be less than targetRatio");
            }
            total = total.add(target);
        }
        if (total.compareTo(BigDecimal.ONE) != 0) {
            throw new BusinessException(400, "asset allocation target ratios must equal 1");
        }
    }

    private void applyStatus(PortfolioProduct product, String targetStatus) {
        product.setStatus(targetStatus);
        if ("LISTED".equals(targetStatus)) {
            handoff.verify(product.getId());
            product.setListedTime(LocalDateTime.now());
        }
        if ("TERMINATED".equals(targetStatus)) {
            product.setTerminatedTime(LocalDateTime.now());
        }
        if (portfolioProductMapper.updateById(product) != 1) {
            throw new BusinessException(500, "product status update failed");
        }
    }

    private void productApprovalMapperCancelPending(Long productId) {
        List<ProductApproval> approvals = productApprovalMapper.selectList(new LambdaQueryWrapper<ProductApproval>()
                .eq(ProductApproval::getProductId, productId)
                .eq(ProductApproval::getStatus, "PENDING")
                .last("FOR UPDATE"));
        if (approvals.isEmpty()) throw new BusinessException(409,"审核已处理，请刷新产品状态");
        var actor = com.example.advisor.auth.service.impl.WorkspaceAccess.requireOperator();
        for (ProductApproval approval : approvals) {
            approval.setAuditorId(actor.id());
            approval.setAuditorName(actor.name());
            approval.setStatus("CANCELLED");
            approval.setAuditResult("CANCELLED");
            approval.setApprovedAt(LocalDateTime.now());
            if (productApprovalMapper.updateById(approval)!=1)
                throw new BusinessException(409,"审核已变化，请刷新后重试");
        }
    }

    private void createVersionSnapshot(Long productId, String status) {
        PortfolioProduct product = getRequiredProduct(productId);
        int versionNo = product.getVersion() == null ? 1 : product.getVersion();
        Long existing = portfolioProductVersionMapper.selectCount(new LambdaQueryWrapper<PortfolioProductVersion>()
                .eq(PortfolioProductVersion::getProductId, productId)
                .eq(PortfolioProductVersion::getVersion, versionNo)
                .eq(PortfolioProductVersion::getStatus, status));
        if (existing != null && existing > 0) {
            return;
        }
        PortfolioProductVersion snapshot = new PortfolioProductVersion();
        snapshot.setProductId(productId);
        snapshot.setVersion(versionNo);
        snapshot.setStatus(status);
        snapshot.setCreatedBy(firstText(product.getCreatorName(), "system"));
        snapshot.setProductSnapshot("{\"productCode\":\"" + safeJson(product.getProductCode())
                + "\",\"productName\":\"" + safeJson(product.getProductName())
                + "\",\"status\":\"" + safeJson(product.getStatus()) + "\"}");
        snapshot.setStrategySnapshot("{\"strategyId\":" + (product.getStrategyId() == null ? "null" : product.getStrategyId())
                + ",\"strategyVersion\":" + (product.getStrategyVersion() == null ? "null" : product.getStrategyVersion()) + "}");
        snapshot.setFundSnapshot("{\"holdingCount\":" + portfolioHoldingService.listHoldings(productId).size() + "}");
        snapshot.setRuleSnapshot("{\"hasRule\":" + (selectProductRule(productId) != null) + "}");
        portfolioProductVersionMapper.insert(snapshot);
    }

    private String deriveProductType(String strategyType) {
        String normalized = normalizeUpper(strategyType);
        if ("FOF".equals(normalized)) {
            return "FOF_PRODUCT";
        }
        if ("ASSET_ALLOCATION".equals(normalized) || "ASSET_ALLOC".equals(normalized)) {
            return "ASSET_ALLOCATION_PRODUCT";
        }
        return "STRATEGY_PRODUCT";
    }

    private String firstText(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String safeJson(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String normalizeUpper(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase(Locale.ROOT) : null;
    }

    private boolean safeEquals(Object left, Object right) {
        return left == null ? right == null : left.equals(right);
    }

    private void saveForm(Long id, com.fasterxml.jackson.databind.node.ObjectNode form) {
        if(form==null) return;
        var fields=form.fieldNames();
        Set<String> allowed=Set.of("managerName","targetCustomer","benchmark","tags","strategyDescription","investGoal",
                "allocateLogic","investorProfile","rebalanceFrequency","supportBuy","supportRedeem",
                "disclosureTemplate","disclosureFrequency","reviewer","approvalRemark");
        while(fields.hasNext()){
            var field=fields.next();
            var value=form.path(field);
            boolean valid=allowed.contains(field) && switch(field){
                case "tags" -> value.isArray() && value.size()<=30 && value.toString().length()<=500;
                case "supportBuy","supportRedeem" -> value.isBoolean();
                default -> value.isTextual() && value.asText().length()<=500;
            };
            if(!valid)throw new BusinessException(400,"请检查产品资料字段 "+field);
        }
        if(form.has("tags"))for(var tag:form.path("tags"))
            if(!tag.isTextual())throw new BusinessException(400,"标签无效");
        portfolioProductMapper.saveProductForm(id,form.toString());
    }

    private void initializeRule(Long productId,com.example.advisor.portfolio.dto.InitialProductRule source) {
        PortfolioProductRule rule=new PortfolioProductRule();
        rule.setProductId(productId);
        rule.setMinBuyAmount(source.minBuyAmount());
        rule.setMinAppendAmount(source.minAppendAmount());
        rule.setMinAdditionalAmount(source.minAppendAmount());
        rule.setMinRedeemAmount(source.minRedeemAmount());
        rule.setLockPeriodDays(source.lockPeriodDays());
        rule.setBuyFeeRate(source.buyFeeRate());
        rule.setRedeemFeeRate(source.redeemFeeRate());
        rule.setAdvisoryFeeRate(source.advisoryFeeRate());
        rule.setBuyConfirmDays(source.buyConfirmDays());
        rule.setRedeemConfirmDays(source.redeemConfirmDays());
        rule.setFeeRule(source.feeRule());
        rule.setRedeemRule(source.redeemRule());
        rule.setStatus("ACTIVE");
        portfolioProductRuleMapper.insert(rule);
        portfolioProductMapper.initializeFeePolicy(productId,source.advisoryFeeRate(),calendar.instructionTime().toLocalDate());
    }
}
