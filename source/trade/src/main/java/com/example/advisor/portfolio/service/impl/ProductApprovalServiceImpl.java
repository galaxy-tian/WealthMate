package com.example.advisor.portfolio.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.dto.ProductApprovalDecisionRequest;
import com.example.advisor.portfolio.dto.ProductApprovalResponse;
import com.example.advisor.portfolio.dto.ProductApprovalSubmitRequest;
import com.example.advisor.portfolio.dto.ProductRiskCheckResponse;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.entity.ProductApproval;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.portfolio.mapper.ProductApprovalMapper;
import com.example.advisor.portfolio.service.ProductApprovalService;
import com.example.advisor.portfolio.service.ProductRiskService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ProductApprovalServiceImpl implements ProductApprovalService {

    private final PortfolioProductMapper portfolioProductMapper;
    private final ProductApprovalMapper productApprovalMapper;
    private final ProductRiskService productRiskService;
    private final org.springframework.jdbc.core.JdbcTemplate db;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submitApproval(ProductApprovalSubmitRequest request) {
        portfolioProductMapper.lockHandoffStatus(request.getProductId());
        PortfolioProduct product = getRequiredProduct(request.getProductId());
        if (!"DRAFT".equals(product.getStatus()) && !"REJECTED".equals(product.getStatus())) {
            throw new BusinessException(400, "当前产品状态不允许提交审核");
        }

        ProductRiskCheckResponse riskCheck = productRiskService.checkProductRisk(request.getProductId());
        if (!riskCheck.isPassed()) {
            throw new BusinessException(400, riskCheck.getMessages().isEmpty()
                    ? "产品风控校验未通过"
                    : riskCheck.getMessages().get(0));
        }

        ProductApproval approval = new ProductApproval();
        approval.setProductId(request.getProductId());
        approval.setProductVersion(product.getVersion() == null ? 1 : product.getVersion());
        approval.setAuditNo("PA" + System.currentTimeMillis());
        approval.setApprovalType("LISTING");
        approval.setStatus("PENDING");
        var actor=com.example.advisor.auth.service.impl.WorkspaceAccess.operator();
        approval.setSubmitterId(actor==null ? 1L : actor.id());
        approval.setSubmitterName(actor==null ? "运营经理" : actor.name());
        approval.setOpinion(trimToNull(request.getOpinion()));

        int insertCount = productApprovalMapper.insert(approval);
        if (insertCount != 1 || approval.getId() == null) {
            throw new BusinessException(500, "产品审核提交失败");
        }

        product.setStatus("SUBMITTED");
        portfolioProductMapper.updateById(product);
        return approval.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(ProductApprovalDecisionRequest request) {
        var actor=com.example.advisor.auth.service.impl.WorkspaceAccess.operator();
        // Use the same product → approval lock order as withdrawal.
        db.queryForList("""
                SELECT id FROM portfolio_product WHERE id=(
                    SELECT product_id FROM product_approval WHERE id=?
                ) FOR UPDATE
                """, Long.class, request.getApprovalId());
        db.queryForList("SELECT id FROM product_approval WHERE id=? FOR UPDATE", Long.class, request.getApprovalId());
        ProductApproval approval = productApprovalMapper.selectById(request.getApprovalId());
        if (approval == null) {
            throw new BusinessException(404, "审核记录不存在");
        }
        if (!"PENDING".equals(approval.getStatus())) {
            throw new BusinessException(400, "审核记录已处理");
        }

        String decision = request.getDecision().trim().toUpperCase(Locale.ROOT);
        if (!"APPROVED".equals(decision) && !"REJECTED".equals(decision)) {
            throw new BusinessException(400, "decision must be APPROVED or REJECTED");
        }

        String linked=actor==null ? null : portfolioProductMapper.lockHandoffStatus(approval.getProductId());
        PortfolioProduct product = getRequiredProduct(approval.getProductId());
        if (actor!=null) {
            com.example.advisor.auth.service.impl.WorkspaceAccess.requireReviewer();
            if(linked==null) linked="PENDING_APPROVAL".equals(product.getStatus())?"SUBMITTED":product.getStatus();
            if (!StringUtils.hasText(request.getOpinion())) throw new BusinessException(400,"请填写独立复核意见");
            if (actor.id().equals(approval.getSubmitterId())) throw new BusinessException(400,"请由另一位有审批权限的人员复核，提交人不能自审");
            if (!"SUBMITTED".equals(linked) || !java.util.Objects.equals(product.getVersion(),approval.getProductVersion()))
                throw new BusinessException(400,"产品状态或版本已变化，请重新提交审核");
        }
        if ("APPROVED".equals(decision)) {
            var result=productRiskService.checkProductRisk(product.getId());
            if (!result.isPassed()) throw new BusinessException(400, "风控复核未通过，请退回调整。"
                    + (result.getMessages().isEmpty() ? "" : result.getMessages().get(result.getMessages().size()-1)));
        }
        approval.setStatus(decision);
        approval.setOpinion(trimToNull(request.getOpinion()));
        approval.setAuditResult(decision);
        approval.setAuditorId(actor==null ? 1L : actor.id());
        approval.setAuditorName(actor==null ? "产品审核员" : actor.name());
        approval.setApproverId(approval.getAuditorId());
        approval.setApprovedAt(LocalDateTime.now());
        productApprovalMapper.updateById(approval);

        product.setStatus(decision);
        portfolioProductMapper.updateById(product);
    }

    @Override
    public List<ProductApprovalResponse> listApprovals(Long productId) {
        getRequiredProduct(productId);
        return productApprovalMapper.selectApprovalList(productId);
    }

    @Override
    public List<ProductApprovalResponse> listAudits(String status, String keyword) {
        return productApprovalMapper.selectAuditList(normalizeOptional(status), trimToNull(keyword));
    }

    @Override
    public ProductApprovalResponse getAudit(Long approvalId) {
        ProductApprovalResponse response = productApprovalMapper.selectAuditDetail(approvalId);
        if (response == null) {
            throw new BusinessException(404, "audit record does not exist");
        }
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveAudit(Long approvalId, String opinion) {
        ProductApprovalDecisionRequest request = new ProductApprovalDecisionRequest();
        request.setApprovalId(approvalId);
        request.setDecision("APPROVED");
        request.setOpinion(StringUtils.hasText(opinion) ? opinion : "审核通过");
        approve(request);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectAudit(Long approvalId, String opinion) {
        if (!StringUtils.hasText(opinion)) {
            throw new BusinessException(400, "reject opinion cannot be blank");
        }
        ProductApprovalDecisionRequest request = new ProductApprovalDecisionRequest();
        request.setApprovalId(approvalId);
        request.setDecision("REJECTED");
        request.setOpinion(opinion);
        approve(request);
    }

    private PortfolioProduct getRequiredProduct(Long productId) {
        PortfolioProduct product = portfolioProductMapper.selectById(productId);
        if (product == null) {
            throw new BusinessException(404, "组合产品不存在");
        }
        return product;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String normalizeOptional(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase(Locale.ROOT) : null;
    }
}
