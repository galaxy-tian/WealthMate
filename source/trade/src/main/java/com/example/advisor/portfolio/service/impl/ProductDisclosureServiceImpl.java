package com.example.advisor.portfolio.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.dto.ProductDisclosureQueryRequest;
import com.example.advisor.portfolio.dto.ProductDisclosureRequest;
import com.example.advisor.portfolio.dto.ProductDisclosureResponse;
import com.example.advisor.portfolio.dto.ProductDisclosureStatusRequest;
import com.example.advisor.portfolio.entity.PortfolioProductDisclosure;
import com.example.advisor.portfolio.mapper.PortfolioProductDisclosureMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.portfolio.service.ProductDisclosureService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ProductDisclosureServiceImpl implements ProductDisclosureService {

    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.jdbc.core.JdbcTemplate db;
    private final PortfolioProductMapper portfolioProductMapper;
    private final PortfolioProductDisclosureMapper portfolioProductDisclosureMapper;

    @Override
    public PageResult<ProductDisclosureResponse> listDisclosures(Long productId, ProductDisclosureQueryRequest request) {
        assertProductExists(productId);
        LambdaQueryWrapper<PortfolioProductDisclosure> wrapper = new LambdaQueryWrapper<PortfolioProductDisclosure>()
                .eq(PortfolioProductDisclosure::getProductId, productId)
                .eq(StringUtils.hasText(request.getDisclosureType()), PortfolioProductDisclosure::getDisclosureType,
                        normalizeOptional(request.getDisclosureType()))
                .eq(StringUtils.hasText(request.getStatus()), PortfolioProductDisclosure::getStatus,
                        normalizeOptional(request.getStatus()))
                .ge(request.getStartDate() != null, PortfolioProductDisclosure::getPublishTime,
                        request.getStartDate() == null ? null : request.getStartDate().atStartOfDay())
                .lt(request.getEndDate() != null, PortfolioProductDisclosure::getPublishTime,
                        request.getEndDate() == null ? null : request.getEndDate().plusDays(1).atStartOfDay())
                .orderByDesc(PortfolioProductDisclosure::getPublishTime)
                .orderByDesc(PortfolioProductDisclosure::getId);
        Page<PortfolioProductDisclosure> page = portfolioProductDisclosureMapper.selectPage(
                new Page<>(request.getPageNo(), request.getPageSize()), wrapper);
        return PageResult.<ProductDisclosureResponse>builder()
                .records(page.getRecords().stream().map(this::toResponse).toList())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    public ProductDisclosureResponse getDisclosure(Long id) {
        PortfolioProductDisclosure disclosure = portfolioProductDisclosureMapper.selectById(id);
        if (disclosure == null) {
            throw new BusinessException(404, "product disclosure does not exist");
        }
        return toResponse(disclosure);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createDisclosure(Long productId, ProductDisclosureRequest request) {
        assertProductExists(productId);
        PortfolioProductDisclosure disclosure = new PortfolioProductDisclosure();
        fillDisclosure(disclosure, productId, request);
        int insertCount = portfolioProductDisclosureMapper.insert(disclosure);
        if (insertCount != 1 || disclosure.getId() == null) {
            throw new BusinessException(500, "product disclosure create failed");
        }
        setTargets(disclosure,request);
        notifyRecipients(disclosure);
        return disclosure.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateDisclosure(Long id, ProductDisclosureRequest request) {
        PortfolioProductDisclosure disclosure = portfolioProductDisclosureMapper.selectById(id);
        if (disclosure == null) {
            throw new BusinessException(404, "product disclosure does not exist");
        }
        if("PUBLISHED".equals(disclosure.getStatus()))throw new BusinessException(409,"披露已发布，请归档后创建新版本");
        fillDisclosure(disclosure, disclosure.getProductId(), request);
        if (portfolioProductDisclosureMapper.updateById(disclosure) != 1) {
            throw new BusinessException(500, "product disclosure update failed");
        }
        setTargets(disclosure,request);
        notifyRecipients(disclosure);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, ProductDisclosureStatusRequest request) {
        PortfolioProductDisclosure disclosure = portfolioProductDisclosureMapper.selectById(id);
        if (disclosure == null) {
            throw new BusinessException(404, "product disclosure does not exist");
        }
        String status=normalizeRequired(request.getStatus(), "status");
        if(!java.util.Set.of("DRAFT","PENDING","PUBLISHED","ARCHIVED").contains(status))
            throw new BusinessException(400,"未知披露状态");
        if ("PUBLISHED".equals(status)) {
            checkListing(disclosure.getProductId());
            if (!status.equals(disclosure.getStatus())) disclosure.setPublishTime(LocalDateTime.now().withNano(0));
        }
        disclosure.setStatus(status);
        if (portfolioProductDisclosureMapper.updateById(disclosure) != 1) {
            throw new BusinessException(500, "product disclosure status update failed");
        }
        notifyRecipients(disclosure);
    }

    private void checkListing(Long productId) {
        if (com.example.advisor.auth.service.impl.WorkspaceAccess.operator()!=null) {
            if (!"LISTED".equals(portfolioProductMapper.selectById(productId).getStatus())) throw new BusinessException(400,"请先完成产品审核和上架，再发布披露材料");
        }
    }

    private void assertProductExists(Long productId) {
        if (portfolioProductMapper.selectById(productId) == null) {
            throw new BusinessException(404, "组合产品不存在");
        }
    }

    private void fillDisclosure(PortfolioProductDisclosure disclosure, Long productId, ProductDisclosureRequest request) {
        disclosure.setProductId(productId);
        disclosure.setTitle(request.getTitle().trim());
        disclosure.setDisclosureType(normalizeRequired(request.getDisclosureType(), "disclosureType"));
        disclosure.setContent(trimToNull(request.getContent()));
        var actor=com.example.advisor.auth.service.impl.WorkspaceAccess.operator();
        if(actor!=null && disclosure.getId()==null)disclosure.setCreatorName(actor.name());
        String scope=normalizeOptional(request.getVisibilityScope());
        if(scope==null)scope=disclosure.getVisibilityScope()==null?"PUBLIC":disclosure.getVisibilityScope();
        if(!java.util.Set.of("PUBLIC","PRODUCT_HOLDERS","TARGET_CUSTOMERS").contains(scope))
            throw new BusinessException(400,"披露范围无效");
        disclosure.setVisibilityScope(scope);
        disclosure.setFileUrl(trimToNull(request.getFileUrl()));
        disclosure.setPublishTime(request.getPublishTime() == null ? LocalDateTime.now() : request.getPublishTime());
        disclosure.setStatus(StringUtils.hasText(request.getStatus()) ? normalizeOptional(request.getStatus()) : "PUBLISHED");
        if ("PUBLISHED".equals(disclosure.getStatus())){
            if(disclosure.getPublishTime().isAfter(LocalDateTime.now()))throw new BusinessException(400,"未来发布请先保存草稿，到时手动发布");
            checkListing(productId);
            // MySQL DATETIME stores seconds. Rounding up would hide an immediate publication until the next second.
            disclosure.setPublishTime(disclosure.getPublishTime().withNano(0));
        }
    }

    private ProductDisclosureResponse toResponse(PortfolioProductDisclosure disclosure) {
        ProductDisclosureResponse response = new ProductDisclosureResponse();
        response.setDisclosureId(disclosure.getId());
        response.setProductId(disclosure.getProductId());
        response.setDisclosureNo(disclosure.getDisclosureNo());
        response.setTitle(disclosure.getTitle());
        response.setDisclosureType(disclosure.getDisclosureType());
        response.setSummary(disclosure.getSummary());
        response.setContent(disclosure.getContent());
        response.setFileUrl(disclosure.getFileUrl());
        response.setPublishTime(disclosure.getPublishTime());
        response.setEffectiveDate(disclosure.getEffectiveDate());
        response.setCreatorName(disclosure.getCreatorName());
        response.setStatus(disclosure.getStatus());
        response.setVisibilityScope(disclosure.getVisibilityScope());
        if("TARGET_CUSTOMERS".equals(disclosure.getVisibilityScope()))
            response.setTargetCustomerIds(db.queryForList("SELECT customer_id FROM portfolio_product_disclosure_target WHERE disclosure_id=?",Long.class,disclosure.getId()));
        response.setImportant(disclosure.getImportantFlag() != null && disclosure.getImportantFlag() == 1);
        response.setRiskLevel(disclosure.getRiskLevel());
        response.setCreatedAt(disclosure.getCreatedAt());
        return response;
    }

    private String normalizeRequired(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(400, fieldName + " cannot be blank");
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeOptional(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase(Locale.ROOT) : null;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private void setTargets(PortfolioProductDisclosure d,ProductDisclosureRequest request){
        if(db==null)return;
        db.update("DELETE FROM portfolio_product_disclosure_target WHERE disclosure_id=?",d.getId());
        if(!"TARGET_CUSTOMERS".equals(d.getVisibilityScope()))return;
        if(request.getTargetCustomerIds()==null || request.getTargetCustomerIds().isEmpty())
            throw new BusinessException(400,"请选择指定客户");
        for(Long customer:new java.util.LinkedHashSet<>(request.getTargetCustomerIds())){
            if(db.update("""
                    INSERT INTO portfolio_product_disclosure_target(disclosure_id,customer_id)
                    SELECT ?,id FROM customer WHERE id=? AND status='ACTIVE'
                    """,d.getId(),customer)!=1)throw new BusinessException(400,"指定客户不存在或已停用");
        }
    }

    private void notifyRecipients(PortfolioProductDisclosure d){
        if(db==null)return;
        if(!"PUBLISHED".equals(d.getStatus())){
            db.update("""
                UPDATE client_message SET read_status='READ',title='披露已撤回',summary='材料已撤回或归档',
                  action_path=NULL,action_text=NULL WHERE related_type='DISCLOSURE' AND related_id=?
                """,d.getId());
            return;
        }
        String scope=d.getVisibilityScope()==null?"PUBLIC":d.getVisibilityScope();
        // Exactly the same visibility predicate as the client disclosure service.
        db.update("""
            INSERT INTO client_message(customer_id,message_key,category,title,summary,priority,action_text,action_path,related_type,related_id)
            SELECT c.id,CONCAT('DISCLOSURE:',?,':',c.id),'DISCLOSURE','新的产品信息披露',LEFT(?,500),
               'LOW','查看披露',CONCAT('/client/disclosures/',?),'DISCLOSURE',?
            FROM customer c WHERE c.status='ACTIVE' AND (
               ?='PUBLIC' OR
               (?='PRODUCT_HOLDERS' AND (EXISTS(SELECT 1 FROM wealth_account w WHERE w.customer_id=c.id
                   AND w.product_id=? AND w.status IN ('ACTIVE','OPEN') AND w.is_test_data=0)
                   OR EXISTS(SELECT 1 FROM transaction_flow f WHERE f.customer_id=c.id AND f.product_id=?)))
               OR (?='TARGET_CUSTOMERS' AND EXISTS(SELECT 1 FROM portfolio_product_disclosure_target t
                   WHERE t.customer_id=c.id AND t.disclosure_id=?))
            )
            ON DUPLICATE KEY UPDATE read_status=IF(action_path IS NULL,'UNREAD',read_status),
                   title=VALUES(title),summary=VALUES(summary),action_path=VALUES(action_path),action_text=VALUES(action_text)
            """,d.getId(),d.getTitle(),d.getId(),d.getId(),scope,scope,d.getProductId(),d.getProductId(),scope,d.getId());
    }
}
