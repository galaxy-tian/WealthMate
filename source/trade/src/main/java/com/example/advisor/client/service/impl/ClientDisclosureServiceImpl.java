package com.example.advisor.client.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.dto.ClientDisclosureDetailResponse;
import com.example.advisor.client.dto.ClientDisclosureItemResponse;
import com.example.advisor.client.dto.ClientDisclosureQueryRequest;
import com.example.advisor.client.dto.ClientDisclosureStatsResponse;
import com.example.advisor.client.entity.ClientDisclosureRead;
import com.example.advisor.client.entity.PortfolioProductDisclosureTarget;
import com.example.advisor.client.mapper.ClientDisclosureReadMapper;
import com.example.advisor.client.mapper.PortfolioProductDisclosureTargetMapper;
import com.example.advisor.client.service.ClientDisclosureService;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.dto.ProductDisclosureResponse;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.entity.PortfolioProductDisclosure;
import com.example.advisor.portfolio.mapper.PortfolioProductDisclosureMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.trade.entity.TransactionFlow;
import com.example.advisor.trade.entity.WealthAccount;
import com.example.advisor.trade.mapper.TransactionFlowMapper;
import com.example.advisor.trade.mapper.WealthAccountMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ClientDisclosureServiceImpl implements ClientDisclosureService {

    private final ClientIdentityResolver clientIdentityResolver;
    private final PortfolioProductDisclosureMapper disclosureMapper;
    private final PortfolioProductMapper productMapper;
    private final ClientDisclosureReadMapper readMapper;
    private final PortfolioProductDisclosureTargetMapper targetMapper;
    private final WealthAccountMapper wealthAccountMapper;
    private final TransactionFlowMapper transactionFlowMapper;

    @Override
    public PageResult<ClientDisclosureItemResponse> list(String authorization, ClientDisclosureQueryRequest request) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        List<PortfolioProductDisclosure> visible = visibleDisclosures(client, request);
        long page = request.resolvedPage();
        long size = Math.min(20, Math.max(1, request.resolvedSize()));
        int from = (int) Math.min(visible.size(), Math.max(0, (page - 1) * size));
        int to = (int) Math.min(visible.size(), from + size);
        List<PortfolioProductDisclosure> pageItems = visible.subList(from, to);
        Map<Long, PortfolioProduct> products = productMap(pageItems);
        Map<Long, ClientDisclosureRead> readMap = readMap(client.getCustomerId(), pageItems);
        List<ClientDisclosureItemResponse> records = pageItems.stream()
                .map(item -> toItem(item, products.get(item.getProductId()), readMap.get(item.getId())))
                .toList();
        return PageResult.<ClientDisclosureItemResponse>builder()
                .records(records)
                .total(visible.size())
                .pageNo(page)
                .pageSize(size)
                .build();
    }

    @Override
    public ClientDisclosureDetailResponse detail(String authorization, Long disclosureId) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        PortfolioProductDisclosure disclosure = disclosureMapper.selectById(disclosureId);
        if (disclosure == null || !isPublished(disclosure) || !canView(client, disclosure)) {
            throw new BusinessException(404, "披露不存在或无权查看");
        }
        List<PortfolioProductDisclosure> visible = visibleDisclosures(client, new ClientDisclosureQueryRequest());
        Map<Long, ClientDisclosureRead> readMap = readMap(client.getCustomerId(), visible);
        int index = -1;
        for (int i = 0; i < visible.size(); i++) {
            if (Objects.equals(visible.get(i).getId(), disclosureId)) {
                index = i;
                break;
            }
        }
        PortfolioProduct product = productMapper.selectById(disclosure.getProductId());
        ClientDisclosureDetailResponse response = toDetail(disclosure, product);
        response.setRead(readMap.containsKey(disclosureId));
        if (index > 0) {
            response.setPreviousId(visible.get(index - 1).getId());
            response.setPreviousTitle(visible.get(index - 1).getTitle());
        }
        if (index >= 0 && index + 1 < visible.size()) {
            response.setNextId(visible.get(index + 1).getId());
            response.setNextTitle(visible.get(index + 1).getTitle());
        }
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markRead(String authorization, Long disclosureId) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        PortfolioProductDisclosure disclosure = disclosureMapper.selectById(disclosureId);
        if (disclosure == null || !isPublished(disclosure) || !canView(client, disclosure)) {
            throw new BusinessException(404, "披露不存在或无权查看");
        }
        upsertRead(client.getCustomerId(), disclosureId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markAllRead(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        visibleDisclosures(client, new ClientDisclosureQueryRequest()).forEach(item -> upsertRead(client.getCustomerId(), item.getId()));
    }

    @Override
    public long unreadCount(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        Set<Long> readIds = readMapper.selectList(new LambdaQueryWrapper<ClientDisclosureRead>()
                        .eq(ClientDisclosureRead::getCustomerId, client.getCustomerId())
                        .eq(ClientDisclosureRead::getReadStatus, "READ"))
                .stream()
                .map(ClientDisclosureRead::getDisclosureId)
                .collect(Collectors.toSet());
        return visibleDisclosures(client, new ClientDisclosureQueryRequest()).stream()
                .filter(item -> !readIds.contains(item.getId()))
                .count();
    }

    @Override
    public ClientDisclosureStatsResponse stats(String authorization) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        List<PortfolioProductDisclosure> visible = visibleDisclosures(client, new ClientDisclosureQueryRequest());
        Set<Long> readIds = readMapper.selectList(new LambdaQueryWrapper<ClientDisclosureRead>()
                        .eq(ClientDisclosureRead::getCustomerId, client.getCustomerId())
                        .eq(ClientDisclosureRead::getReadStatus, "READ"))
                .stream()
                .map(ClientDisclosureRead::getDisclosureId)
                .collect(Collectors.toSet());
        return ClientDisclosureStatsResponse.builder()
                .total(visible.size())
                .unread(visible.stream().filter(item -> !readIds.contains(item.getId())).count())
                .riskNotice(countType(visible, "RISK_NOTICE"))
                .investmentReport(visible.stream().filter(item -> Set.of("MONTHLY_REPORT", "QUARTERLY_REPORT").contains(ClientLabelSupport.normalize(item.getDisclosureType()))).count())
                .rebalanceNotice(countType(visible, "REBALANCE_NOTICE"))
                .build();
    }

    @Override
    public List<PortfolioProductDisclosure> visibleForProduct(AuthenticatedClient client, Long productId) {
        var request=new ClientDisclosureQueryRequest();
        request.setProductId(Objects.requireNonNull(productId));
        return visibleDisclosures(client,request);
    }

    private List<PortfolioProductDisclosure> visibleDisclosures(AuthenticatedClient client, ClientDisclosureQueryRequest request) {
        LocalDateTime now = LocalDateTime.now();
        LambdaQueryWrapper<PortfolioProductDisclosure> wrapper = new LambdaQueryWrapper<PortfolioProductDisclosure>()
                .eq(PortfolioProductDisclosure::getStatus, "PUBLISHED")
                .eq(PortfolioProductDisclosure::getIsDeleted, 0)
                .eq(request.getProductId() != null, PortfolioProductDisclosure::getProductId, request.getProductId())
                .eq(StringUtils.hasText(request.getDisclosureType()), PortfolioProductDisclosure::getDisclosureType, ClientLabelSupport.normalize(request.getDisclosureType()))
                .ge(request.getStartDate() != null, PortfolioProductDisclosure::getPublishTime, request.getStartDate() == null ? null : request.getStartDate().atStartOfDay())
                .lt(request.getEndDate() != null, PortfolioProductDisclosure::getPublishTime, request.getEndDate() == null ? null : request.getEndDate().plusDays(1).atStartOfDay())
                .orderByDesc(PortfolioProductDisclosure::getPublishTime)
                .orderByDesc(PortfolioProductDisclosure::getId);
        String keyword = request.getKeyword() == null ? "" : request.getKeyword().trim();
        List<PortfolioProductDisclosure> base = disclosureMapper.selectList(wrapper).stream()
                .filter(item -> item.getPublishTime() == null || !item.getPublishTime().isAfter(now))
                .toList();
        if (base.isEmpty()) {
            return List.of();
        }
        Map<Long, PortfolioProduct> products = productMap(base);
        Set<Long> holderProductIds = holderProductIds(client.getCustomerId(), products.keySet());
        Set<Long> targetDisclosureIds = targetDisclosureIds(client.getCustomerId(), base);
        List<PortfolioProductDisclosure> visible = base.stream()
                .filter(item -> canView(item, products.get(item.getProductId()), holderProductIds, targetDisclosureIds))
                .filter(item -> {
                    if (!StringUtils.hasText(keyword)) {
                        return true;
                    }
                    PortfolioProduct product = products.get(item.getProductId());
                    return SearchText.matches(keyword, item.getTitle(), item.getSummary(),
                            product == null ? null : product.getProductCode(), product == null ? null : product.getProductName());
                })
                .sorted(Comparator.comparing(PortfolioProductDisclosure::getPublishTime, Comparator.nullsLast(Comparator.naturalOrder())).reversed()
                        .thenComparing(PortfolioProductDisclosure::getId, Comparator.reverseOrder()))
                .toList();
        if (!StringUtils.hasText(request.getReadStatus())) {
            return visible;
        }
        Map<Long, ClientDisclosureRead> readMap = readMap(client.getCustomerId(), visible);
        String readStatus = ClientLabelSupport.normalize(request.getReadStatus());
        return visible.stream()
                .filter(item -> {
                    boolean read = readMap.containsKey(item.getId());
                    return "READ".equals(readStatus) ? read : !read;
                })
                .toList();
    }

    private Map<Long, PortfolioProduct> productMap(List<PortfolioProductDisclosure> disclosures) {
        Set<Long> productIds = disclosures.stream()
                .map(PortfolioProductDisclosure::getProductId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (productIds.isEmpty()) {
            return Map.of();
        }
        return productMapper.selectList(new LambdaQueryWrapper<PortfolioProduct>()
                        .in(PortfolioProduct::getId, productIds))
                .stream()
                .collect(Collectors.toMap(PortfolioProduct::getId, Function.identity(), (left, right) -> left));
    }

    private Set<Long> holderProductIds(Long customerId, Set<Long> productIds) {
        if (productIds.isEmpty()) {
            return Set.of();
        }
        Set<Long> result = wealthAccountMapper.selectList(new LambdaQueryWrapper<WealthAccount>()
                        .select(WealthAccount::getProductId)
                        .eq(WealthAccount::getCustomerId, customerId)
                        .eq(WealthAccount::getIsTestData, false)
                        .in(WealthAccount::getProductId, productIds)
                        .in(WealthAccount::getStatus, "ACTIVE", "OPEN"))
                .stream()
                .map(WealthAccount::getProductId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        result.addAll(transactionFlowMapper.selectList(new LambdaQueryWrapper<TransactionFlow>()
                        .select(TransactionFlow::getProductId)
                        .eq(TransactionFlow::getCustomerId, customerId)
                        .in(TransactionFlow::getProductId, productIds))
                .stream()
                .map(TransactionFlow::getProductId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
        return result;
    }

    private Set<Long> targetDisclosureIds(Long customerId, List<PortfolioProductDisclosure> disclosures) {
        List<Long> disclosureIds = disclosures.stream()
                .map(PortfolioProductDisclosure::getId)
                .filter(Objects::nonNull)
                .toList();
        if (disclosureIds.isEmpty()) {
            return Set.of();
        }
        return targetMapper.selectList(new LambdaQueryWrapper<PortfolioProductDisclosureTarget>()
                        .select(PortfolioProductDisclosureTarget::getDisclosureId)
                        .eq(PortfolioProductDisclosureTarget::getCustomerId, customerId)
                        .in(PortfolioProductDisclosureTarget::getDisclosureId, disclosureIds))
                .stream()
                .map(PortfolioProductDisclosureTarget::getDisclosureId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private boolean isPublished(PortfolioProductDisclosure disclosure) {
        return disclosure != null
                && "PUBLISHED".equals(ClientLabelSupport.normalize(disclosure.getStatus()))
                && (disclosure.getIsDeleted() == null || disclosure.getIsDeleted() == 0)
                && (disclosure.getPublishTime() == null || !disclosure.getPublishTime().isAfter(LocalDateTime.now()));
    }

    private boolean canView(AuthenticatedClient client, PortfolioProductDisclosure disclosure) {
        if (!isPublished(disclosure)) {
            return false;
        }
        PortfolioProduct product = productMapper.selectById(disclosure.getProductId());
        if (product == null || isDirty(product.getProductName()) || isDirty(product.getProductCode())) {
            return false;
        }
        String scope = ClientLabelSupport.normalize(disclosure.getVisibilityScope());
        if (!StringUtils.hasText(scope) || "PUBLIC".equals(scope)) {
            return true;
        }
        if ("PRODUCT_HOLDERS".equals(scope)) {
            return isProductHolder(client.getCustomerId(), disclosure.getProductId());
        }
        if ("TARGET_CUSTOMERS".equals(scope)) {
            return targetMapper.selectCount(new LambdaQueryWrapper<PortfolioProductDisclosureTarget>()
                    .eq(PortfolioProductDisclosureTarget::getDisclosureId, disclosure.getId())
                    .eq(PortfolioProductDisclosureTarget::getCustomerId, client.getCustomerId())) > 0;
        }
        return false;
    }

    private boolean canView(PortfolioProductDisclosure disclosure,
                            PortfolioProduct product,
                            Set<Long> holderProductIds,
                            Set<Long> targetDisclosureIds) {
        if (!isPublished(disclosure)) {
            return false;
        }
        if (product == null || isDirty(product.getProductName()) || isDirty(product.getProductCode())) {
            return false;
        }
        String scope = ClientLabelSupport.normalize(disclosure.getVisibilityScope());
        if (!StringUtils.hasText(scope) || "PUBLIC".equals(scope)) {
            return true;
        }
        if ("PRODUCT_HOLDERS".equals(scope)) {
            return holderProductIds.contains(disclosure.getProductId());
        }
        if ("TARGET_CUSTOMERS".equals(scope)) {
            return targetDisclosureIds.contains(disclosure.getId());
        }
        return false;
    }

    private boolean isProductHolder(Long customerId, Long productId) {
        Long accountCount = wealthAccountMapper.selectCount(new LambdaQueryWrapper<WealthAccount>()
                .eq(WealthAccount::getCustomerId, customerId)
                .eq(WealthAccount::getProductId, productId)
                .eq(WealthAccount::getIsTestData, false)
                .in(WealthAccount::getStatus, "ACTIVE", "OPEN"));
        if (accountCount != null && accountCount > 0) {
            return true;
        }
        Long flowCount = transactionFlowMapper.selectCount(new LambdaQueryWrapper<TransactionFlow>()
                .eq(TransactionFlow::getCustomerId, customerId)
                .eq(TransactionFlow::getProductId, productId)
                .last("LIMIT 1"));
        return flowCount != null && flowCount > 0;
    }

    private Map<Long, ClientDisclosureRead> readMap(Long customerId, List<PortfolioProductDisclosure> disclosures) {
        if (disclosures.isEmpty()) {
            return Map.of();
        }
        return readMapper.selectList(new LambdaQueryWrapper<ClientDisclosureRead>()
                        .eq(ClientDisclosureRead::getCustomerId, customerId)
                        .in(ClientDisclosureRead::getDisclosureId, disclosures.stream().map(PortfolioProductDisclosure::getId).toList()))
                .stream()
                .collect(Collectors.toMap(ClientDisclosureRead::getDisclosureId, Function.identity(), (left, right) -> left));
    }

    private void upsertRead(Long customerId, Long disclosureId) {
        LocalDateTime now = LocalDateTime.now();
        ClientDisclosureRead existing = readMapper.selectOne(new LambdaQueryWrapper<ClientDisclosureRead>()
                .eq(ClientDisclosureRead::getDisclosureId, disclosureId)
                .eq(ClientDisclosureRead::getCustomerId, customerId)
                .last("LIMIT 1"));
        if (existing == null) {
            ClientDisclosureRead read = new ClientDisclosureRead();
            read.setDisclosureId(disclosureId);
            read.setCustomerId(customerId);
            read.setReadStatus("READ");
            read.setFirstReadTime(now);
            read.setLastReadTime(now);
            read.setReadCount(1);
            readMapper.insert(read);
            return;
        }
        existing.setReadStatus("READ");
        if (existing.getFirstReadTime() == null) {
            existing.setFirstReadTime(now);
        }
        existing.setLastReadTime(now);
        existing.setReadCount((existing.getReadCount() == null ? 0 : existing.getReadCount()) + 1);
        readMapper.updateById(existing);
    }

    private ClientDisclosureItemResponse toItem(PortfolioProductDisclosure disclosure, PortfolioProduct product, ClientDisclosureRead read) {
        ClientDisclosureItemResponse response = new ClientDisclosureItemResponse();
        response.setDisclosureId(disclosure.getId());
        response.setDisclosureNo(disclosure.getDisclosureNo());
        response.setTitle(disclosure.getTitle());
        response.setSummary(disclosure.getSummary());
        response.setDisclosureType(disclosure.getDisclosureType());
        response.setDisclosureTypeLabel(ClientLabelSupport.disclosureTypeLabel(disclosure.getDisclosureType()));
        response.setProductId(disclosure.getProductId());
        response.setProductName(product == null ? "投顾组合" : product.getProductName());
        response.setPublishTime(disclosure.getPublishTime());
        boolean isRead = read != null && "READ".equals(ClientLabelSupport.normalize(read.getReadStatus()));
        response.setRead(isRead);
        response.setReadStatus(isRead ? "READ" : "UNREAD");
        response.setReadStatusLabel(isRead ? "已读" : "未读");
        response.setImportant(disclosure.getImportantFlag() != null && disclosure.getImportantFlag() == 1);
        response.setVisibilityScope(disclosure.getVisibilityScope());
        response.setVisibilityScopeLabel(ClientLabelSupport.visibilityScopeLabel(disclosure.getVisibilityScope()));
        return response;
    }

    private ClientDisclosureDetailResponse toDetail(PortfolioProductDisclosure disclosure, PortfolioProduct product) {
        ClientDisclosureDetailResponse response = new ClientDisclosureDetailResponse();
        response.setDisclosureId(disclosure.getId());
        response.setDisclosureNo(disclosure.getDisclosureNo());
        response.setTitle(disclosure.getTitle());
        response.setProductId(disclosure.getProductId());
        response.setProductName(product == null ? "投顾组合" : product.getProductName());
        response.setDisclosureType(disclosure.getDisclosureType());
        response.setDisclosureTypeLabel(ClientLabelSupport.disclosureTypeLabel(disclosure.getDisclosureType()));
        response.setSummary(disclosure.getSummary());
        response.setContent(disclosure.getContent());
        response.setPublishTime(disclosure.getPublishTime());
        response.setEffectiveDate(disclosure.getEffectiveDate());
        response.setRiskLevel(disclosure.getRiskLevel());
        response.setRiskLevelLabel(ClientLabelSupport.riskLevelLabel(disclosure.getRiskLevel()));
        response.setFileUrl(disclosure.getFileUrl());
        response.setImportant(disclosure.getImportantFlag() != null && disclosure.getImportantFlag() == 1);
        response.setVisibilityScopeLabel(ClientLabelSupport.visibilityScopeLabel(disclosure.getVisibilityScope()));
        if (product != null) {
            response.getRelatedHoldings().add(product.getProductName() + " 当前为客户可见产品，请结合账户持仓和风险承受能力阅读。");
        }
        response.getRelatedRebalances().add("近期待执行调仓将通过客户端消息中心同步，已完成调仓以交易和交割记录为准。");
        return response;
    }

    private long countType(List<PortfolioProductDisclosure> disclosures, String type) {
        return disclosures.stream()
                .filter(item -> type.equals(ClientLabelSupport.normalize(item.getDisclosureType())))
                .count();
    }

    private boolean isDirty(String value) {
        String text = value == null ? "" : value.toLowerCase();
        return text.contains("demo") || text.contains("e2e") || text.contains("test")
                || text.contains("playwright") || text.contains("portfolio product");
    }
}
