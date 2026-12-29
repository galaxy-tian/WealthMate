package com.example.advisor.client.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.agreement.entity.AgreementTemplate;
import com.example.advisor.agreement.entity.InvestmentAgreement;
import com.example.advisor.agreement.mapper.AgreementTemplateMapper;
import com.example.advisor.agreement.mapper.InvestmentAgreementMapper;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.dto.ClientAgreementResponse;
import com.example.advisor.client.dto.ClientSuitabilityCheckRequest;
import com.example.advisor.client.dto.ClientSuitabilityCheckResponse;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.client.service.ClientSuitabilityService;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.customer.entity.CustomerRiskAssessment;
import com.example.advisor.customer.mapper.CustomerRiskAssessmentMapper;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import com.example.advisor.suitability.dto.SuitabilityCheckRequest;
import com.example.advisor.suitability.entity.SuitabilityCheck;
import com.example.advisor.suitability.service.SuitabilityCheckService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ClientSuitabilityServiceImpl implements ClientSuitabilityService {

    private final ClientIdentityResolver clientIdentityResolver;
    private final SuitabilityCheckService suitabilityCheckService;
    private final PortfolioProductMapper productMapper;
    private final CustomerRiskAssessmentMapper assessmentMapper;
    private final AgreementTemplateMapper templateMapper;
    private final InvestmentAgreementMapper agreementMapper;

    @Override
    public ClientSuitabilityCheckResponse check(String authorization, ClientSuitabilityCheckRequest request) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        if (request == null || request.getProductId() == null) {
            throw new BusinessException(400, "组合产品不能为空");
        }
        PortfolioProduct product = productMapper.selectById(request.getProductId());
        if (product == null) {
            throw new BusinessException(404, "组合产品不存在");
        }

        ClientSuitabilityCheckResponse response = new ClientSuitabilityCheckResponse();
        response.setProductId(product.getId());
        response.setProductName(product.getProductName());
        response.setProductRiskLevel(product.getRiskLevel());
        response.setProductRiskLevelLabel(ClientLabelSupport.riskLevelLabel(product.getRiskLevel()));
        response.setTradeScene(StringUtils.hasText(request.getTradeScene()) ? request.getTradeScene().trim().toUpperCase() : "PURCHASE");

        CustomerRiskAssessment assessment = latestValidAssessment(client.getCustomerId());
        response.setAssessmentValid(assessment != null);
        if (assessment == null) {
            response.getBlockingReasons().add("未完成有效风险测评");
        } else {
            response.setCustomerRiskLevel(assessment.getRiskLevel());
            response.setCustomerRiskLevelLabel(ClientLabelSupport.riskLevelLabel(assessment.getRiskLevel()));
            response.setAssessmentExpireTime(assessment.getExpireTime());
        }
        if (!"LISTED".equals(ClientLabelSupport.normalize(product.getStatus()))) {
            response.getBlockingReasons().add("组合产品未上架或不可购买");
        }

        if (assessment != null && "LISTED".equals(ClientLabelSupport.normalize(product.getStatus()))) {
            SuitabilityCheckRequest checkRequest = new SuitabilityCheckRequest();
            checkRequest.setCustomerId(client.getCustomerId());
            checkRequest.setProductId(product.getId());
            checkRequest.setCustomerConfirmed(Boolean.TRUE.equals(request.getCustomerConfirmed()));
            SuitabilityCheck check = suitabilityCheckService.check(checkRequest);
            response.setCheckId(check.getId());
            response.setRiskMatched("PASS".equals(ClientLabelSupport.normalize(check.getCheckResult())));
            if (!Boolean.TRUE.equals(response.getRiskMatched())) {
                response.getBlockingReasons().add(StringUtils.hasText(check.getMismatchReason()) ? check.getMismatchReason() : "客户风险等级低于产品风险等级");
            }
        } else {
            response.setRiskMatched(false);
        }

        response.getMissingAgreements().addAll(missingAgreements(client.getCustomerId(), product.getId()));
        boolean noBlocking = response.getBlockingReasons().isEmpty();
        response.setPassed(noBlocking && Boolean.TRUE.equals(response.getRiskMatched()) && Boolean.TRUE.equals(response.getAssessmentValid()));
        response.setAllowTrade(Boolean.TRUE.equals(response.getPassed()) && response.getMissingAgreements().isEmpty());
        if (!response.getMissingAgreements().isEmpty()) {
            response.getWarnings().add("交易前需完成必签协议确认");
        }
        return response;
    }

    private CustomerRiskAssessment latestValidAssessment(Long customerId) {
        return assessmentMapper.selectOne(new LambdaQueryWrapper<CustomerRiskAssessment>()
                .eq(CustomerRiskAssessment::getCustomerId, customerId)
                .eq(CustomerRiskAssessment::getStatus, "VALID")
                .gt(CustomerRiskAssessment::getExpireTime, LocalDateTime.now())
                .orderByDesc(CustomerRiskAssessment::getAssessTime)
                .orderByDesc(CustomerRiskAssessment::getId)
                .last("LIMIT 1"));
    }

    private List<ClientAgreementResponse> missingAgreements(Long customerId, Long productId) {
        return templateMapper.selectList(new LambdaQueryWrapper<AgreementTemplate>()
                        .eq(AgreementTemplate::getStatus, "ACTIVE")
                        .notLike(AgreementTemplate::getTemplateCode, "DEMO")
                        .notLike(AgreementTemplate::getTemplateCode, "E2E")
                        .notLike(AgreementTemplate::getTemplateCode, "TEST")
                        .orderByAsc(AgreementTemplate::getTemplateCode)
                        .orderByDesc(AgreementTemplate::getId))
                .stream()
                .filter(template -> !hasSigned(customerId, productId, template.getId()))
                .map(template -> {
                    ClientAgreementResponse item = new ClientAgreementResponse();
                    item.setAgreementId(template.getId());
                    item.setTemplateId(template.getId());
                    item.setProductId(productId);
                    item.setTemplateCode(template.getTemplateCode());
                    item.setTemplateName(template.getTemplateName());
                    item.setVersion(template.getVersion());
                    item.setStatus("UNSIGNED");
                    item.setSigned(false);
                    item.setUpdatedAt(template.getUpdatedAt() == null ? template.getCreatedAt() : template.getUpdatedAt());
                    return item;
                })
                .toList();
    }

    private boolean hasSigned(Long customerId, Long productId, Long templateId) {
        Long count = agreementMapper.selectCount(new LambdaQueryWrapper<InvestmentAgreement>()
                .eq(InvestmentAgreement::getCustomerId, customerId)
                .eq(InvestmentAgreement::getProductId, productId)
                .eq(InvestmentAgreement::getTemplateId, templateId)
                .eq(InvestmentAgreement::getSignedVersion, templateMapper.selectById(templateId).getVersion())
                .eq(InvestmentAgreement::getStatus, "SIGNED"));
        return count != null && count > 0;
    }
}
