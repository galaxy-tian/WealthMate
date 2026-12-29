package com.example.advisor.client.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.agreement.dto.AgreementSignRequest;
import com.example.advisor.agreement.entity.AgreementTemplate;
import com.example.advisor.agreement.entity.InvestmentAgreement;
import com.example.advisor.agreement.mapper.AgreementTemplateMapper;
import com.example.advisor.agreement.mapper.InvestmentAgreementMapper;
import com.example.advisor.agreement.service.AgreementService;
import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.service.impl.ClientIdentityResolver;
import com.example.advisor.client.dto.ClientAgreementResponse;
import com.example.advisor.client.dto.ClientAgreementSignRequest;
import com.example.advisor.client.service.ClientAgreementFacadeService;
import com.example.advisor.client.service.ClientLabelSupport;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.portfolio.entity.PortfolioProduct;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ClientAgreementFacadeServiceImpl implements ClientAgreementFacadeService {

    private final ClientIdentityResolver clientIdentityResolver;
    private final AgreementService agreementService;
    private final AgreementTemplateMapper templateMapper;
    private final InvestmentAgreementMapper agreementMapper;
    private final PortfolioProductMapper productMapper;

    @Override
    public List<ClientAgreementResponse> required(String authorization, Long productId) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        requireListedProduct(productId);
        return activeTemplates().stream().map(template -> toResponse(template, latestSigned(client.getCustomerId(), productId, template.getId()), true)).toList();
    }

    @Override
    public ClientAgreementResponse detail(String authorization, Long templateId, Long productId) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        AgreementTemplate template = requireTemplate(templateId);
        InvestmentAgreement signed = productId == null ? latestSignedAnyProduct(client.getCustomerId(), templateId)
                : latestSigned(client.getCustomerId(), productId, templateId);
        return toResponse(template, signed, true);
    }

    @Override
    public ClientAgreementResponse sign(String authorization, Long templateId, ClientAgreementSignRequest request) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        AgreementTemplate template = requireTemplate(templateId);
        if (request == null || request.getProductId() == null) {
            throw new BusinessException(400, "签署协议缺少组合产品");
        }
        if (!Boolean.TRUE.equals(request.getConfirmed())) {
            throw new BusinessException(400, "请先阅读并确认签署协议");
        }
        requireListedProduct(request.getProductId());
        if(!StringUtils.hasText(template.getTemplateContent())) throw new BusinessException(409,"当前协议缺少正文，暂不可签署");
        if(request.getVersion()!=null && !request.getVersion().equals(String.valueOf(template.getVersion())))
            throw new BusinessException(409,"协议版本已变化，请重新阅读");
        InvestmentAgreement existing = latestSigned(client.getCustomerId(), request.getProductId(), templateId);
        if (existing != null) {
            return toResponse(template, existing, false);
        }
        AgreementSignRequest signRequest = new AgreementSignRequest();
        signRequest.setCustomerId(client.getCustomerId());
        signRequest.setProductId(request.getProductId());
        signRequest.setTemplateId(templateId);
        signRequest.setRemark("客户端电子确认签署" + (StringUtils.hasText(request.getTradeScene()) ? "，场景：" + request.getTradeScene() : ""));
        return toResponse(template, agreementService.signAgreement(signRequest), false);
    }

    @Override
    public List<ClientAgreementResponse> signed(String authorization, Long productId) {
        AuthenticatedClient client = clientIdentityResolver.requireClient(authorization);
        LambdaQueryWrapper<InvestmentAgreement> wrapper = new LambdaQueryWrapper<InvestmentAgreement>()
                .eq(InvestmentAgreement::getCustomerId, client.getCustomerId())
                .eq(InvestmentAgreement::getStatus, "SIGNED")
                .eq(productId != null, InvestmentAgreement::getProductId, productId)
                .orderByDesc(InvestmentAgreement::getSignedAt)
                .orderByDesc(InvestmentAgreement::getId);
        return agreementMapper.selectList(wrapper).stream()
                .map(agreement -> toResponse(templateMapper.selectById(agreement.getTemplateId()), agreement, false))
                .filter(Objects::nonNull)
                .toList();
    }

    private PortfolioProduct requireListedProduct(Long productId) {
        PortfolioProduct product = productMapper.selectById(productId);
        if (product == null) {
            throw new BusinessException(404, "组合产品不存在");
        }
        if (!"LISTED".equals(ClientLabelSupport.normalize(product.getStatus()))) {
            throw new BusinessException(404, "组合产品不存在或不可购买");
        }
        return product;
    }

    private AgreementTemplate requireTemplate(Long templateId) {
        AgreementTemplate template = templateMapper.selectById(templateId);
        if (template == null || !"ACTIVE".equals(ClientLabelSupport.normalize(template.getStatus()))) {
            throw new BusinessException(404, "协议不存在或已失效");
        }
        return template;
    }

    private List<AgreementTemplate> activeTemplates() {
        return templateMapper.selectList(new LambdaQueryWrapper<AgreementTemplate>()
                .eq(AgreementTemplate::getStatus, "ACTIVE")
                .notLike(AgreementTemplate::getTemplateCode, "DEMO")
                .notLike(AgreementTemplate::getTemplateCode, "E2E")
                .notLike(AgreementTemplate::getTemplateCode, "TEST")
                .orderByAsc(AgreementTemplate::getTemplateCode)
                .orderByDesc(AgreementTemplate::getId));
    }

    private InvestmentAgreement latestSigned(Long customerId, Long productId, Long templateId) {
        return agreementMapper.selectOne(new LambdaQueryWrapper<InvestmentAgreement>()
                .eq(InvestmentAgreement::getCustomerId, customerId)
                .eq(InvestmentAgreement::getProductId, productId)
                .eq(InvestmentAgreement::getTemplateId, templateId)
                .eq(InvestmentAgreement::getSignedVersion, requireTemplate(templateId).getVersion())
                .eq(InvestmentAgreement::getStatus, "SIGNED")
                .orderByDesc(InvestmentAgreement::getSignedAt)
                .orderByDesc(InvestmentAgreement::getId)
                .last("LIMIT 1"));
    }

    private InvestmentAgreement latestSignedAnyProduct(Long customerId, Long templateId) {
        return agreementMapper.selectOne(new LambdaQueryWrapper<InvestmentAgreement>()
                .eq(InvestmentAgreement::getCustomerId, customerId)
                .eq(InvestmentAgreement::getTemplateId, templateId)
                .eq(InvestmentAgreement::getSignedVersion, requireTemplate(templateId).getVersion())
                .eq(InvestmentAgreement::getStatus, "SIGNED")
                .orderByDesc(InvestmentAgreement::getSignedAt)
                .orderByDesc(InvestmentAgreement::getId)
                .last("LIMIT 1"));
    }

    private ClientAgreementResponse toResponse(AgreementTemplate template, InvestmentAgreement agreement, boolean includeContent) {
        if (template == null) {
            return null;
        }
        ClientAgreementResponse response = new ClientAgreementResponse();
        response.setTemplateId(template.getId());
        response.setAgreementId(agreement == null ? template.getId() : agreement.getId());
        response.setProductId(agreement == null ? null : agreement.getProductId());
        response.setTemplateCode(template.getTemplateCode());
        response.setTemplateName(template.getTemplateName());
        response.setVersion(template.getVersion());
        response.setContent(includeContent ? template.getTemplateContent() : null);
        response.setStatus(agreement == null ? "UNSIGNED" : agreement.getStatus());
        response.setSigned(agreement != null && "SIGNED".equals(ClientLabelSupport.normalize(agreement.getStatus())));
        response.setSignedAt(agreement == null ? null : agreement.getSignedAt());
        response.setUpdatedAt(template.getUpdatedAt() == null ? template.getCreatedAt() : template.getUpdatedAt());
        return response;
    }
}
