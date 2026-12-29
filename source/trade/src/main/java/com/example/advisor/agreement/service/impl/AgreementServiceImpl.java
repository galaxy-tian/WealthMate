package com.example.advisor.agreement.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.agreement.dto.AgreementSignRequest;
import com.example.advisor.agreement.entity.AgreementTemplate;
import com.example.advisor.agreement.entity.InvestmentAgreement;
import com.example.advisor.agreement.mapper.AgreementTemplateMapper;
import com.example.advisor.agreement.mapper.InvestmentAgreementMapper;
import com.example.advisor.agreement.service.AgreementService;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.customer.mapper.CustomerMapper;
import com.example.advisor.portfolio.mapper.PortfolioProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AgreementServiceImpl implements AgreementService {

    private final AgreementTemplateMapper agreementTemplateMapper;
    private final InvestmentAgreementMapper investmentAgreementMapper;
    private final CustomerMapper customerMapper;
    private final PortfolioProductMapper portfolioProductMapper;

    @Override
    public Long createTemplate(AgreementTemplate template) {
        if (!StringUtils.hasText(template.getTemplateCode())) {
            throw new BusinessException(400, "协议模板编码不能为空");
        }
        if (!StringUtils.hasText(template.getTemplateName())) {
            throw new BusinessException(400, "协议模板名称不能为空");
        }
        if (!StringUtils.hasText(template.getTemplateContent())) {
            throw new BusinessException(400, "协议模板内容不能为空");
        }
        if (!StringUtils.hasText(template.getVersion())) {
            throw new BusinessException(400, "协议模板版本不能为空");
        }
        if (!StringUtils.hasText(template.getStatus())) {
            template.setStatus("ACTIVE");
        }
        agreementTemplateMapper.insert(template);
        return template.getId();
    }

    @Override
    public PageResult<AgreementTemplate> searchTemplates(String keyword, String status, Integer pageNo, Integer pageSize) {
        LambdaQueryWrapper<AgreementTemplate> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            String value = keyword.trim();
            wrapper.and(query -> query.like(AgreementTemplate::getTemplateCode, SearchText.likeLiteral(value))
                    .or()
                    .like(AgreementTemplate::getTemplateName, SearchText.likeLiteral(value)));
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(AgreementTemplate::getStatus, status);
        }
        wrapper.notLike(AgreementTemplate::getTemplateCode, "DEMO")
                .notLike(AgreementTemplate::getTemplateCode, "E2E")
                .notLike(AgreementTemplate::getTemplateCode, "TEST")
                .notLike(AgreementTemplate::getTemplateName, "DEMO")
                .notLike(AgreementTemplate::getTemplateName, "E2E")
                .notLike(AgreementTemplate::getTemplateName, "TEST")
                .notLike(AgreementTemplate::getTemplateContent, "DEMO")
                .notLike(AgreementTemplate::getTemplateContent, "E2E")
                .notLike(AgreementTemplate::getTemplateContent, "TEST")
                .notLike(AgreementTemplate::getTemplateContent, "Playwright")
                .notLike(AgreementTemplate::getTemplateContent, "portfolio product");
        wrapper.orderByDesc(AgreementTemplate::getId);
        Page<AgreementTemplate> page = agreementTemplateMapper.selectPage(new Page<>(normalizePageNo(pageNo), normalizePageSize(pageSize)), wrapper);
        return PageResult.<AgreementTemplate>builder()
                .records(page.getRecords())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public InvestmentAgreement signAgreement(AgreementSignRequest request) {
        if (request.getCustomerId() == null || customerMapper.selectById(request.getCustomerId()) == null) {
            throw new BusinessException(404, "客户不存在");
        }
        if (request.getProductId() == null || portfolioProductMapper.selectById(request.getProductId()) == null) {
            throw new BusinessException(404, "组合产品不存在");
        }
        if (request.getTemplateId() == null || agreementTemplateMapper.selectById(request.getTemplateId()) == null) {
            throw new BusinessException(404, "协议模板不存在");
        }
        InvestmentAgreement agreement = new InvestmentAgreement();
        agreement.setAgreementNo("AGR" + System.currentTimeMillis() + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
        agreement.setCustomerId(request.getCustomerId());
        agreement.setProductId(request.getProductId());
        agreement.setTemplateId(request.getTemplateId());
        var template=agreementTemplateMapper.selectById(request.getTemplateId());
        if(!"ACTIVE".equals(template.getStatus()) || template.getTemplateContent()==null || template.getTemplateContent().isBlank())
            throw new BusinessException(409,"协议已失效或缺少正文");
        agreement.setSignedVersion(template.getVersion());
        agreement.setSignedTitle(template.getTemplateName());
        agreement.setSignedContent(template.getTemplateContent());
        agreement.setStatus("SIGNED");
        agreement.setSignedAt(LocalDateTime.now());
        agreement.setRemark(request.getRemark());
        investmentAgreementMapper.insert(agreement);
        return agreement;
    }

    @Override
    public void revokeAgreement(Long agreementId) {
        InvestmentAgreement agreement = getAgreement(agreementId);
        if (!"SIGNED".equals(agreement.getStatus())) {
            throw new BusinessException(400, "只有已签署协议才能撤销");
        }
        agreement.setStatus("REVOKED");
        agreement.setRevokedAt(LocalDateTime.now());
        investmentAgreementMapper.updateById(agreement);
    }

    @Override
    public void terminateAgreement(Long agreementId) {
        InvestmentAgreement agreement = getAgreement(agreementId);
        if (!"SIGNED".equals(agreement.getStatus())) {
            throw new BusinessException(400, "只有已签署协议才能解约");
        }
        agreement.setStatus("TERMINATED");
        agreement.setTerminatedAt(LocalDateTime.now());
        investmentAgreementMapper.updateById(agreement);
    }

    @Override
    public PageResult<InvestmentAgreement> searchAgreements(Long customerId, Long productId, String status, Integer pageNo, Integer pageSize) {
        LambdaQueryWrapper<InvestmentAgreement> wrapper = new LambdaQueryWrapper<>();
        if (customerId != null) {
            wrapper.eq(InvestmentAgreement::getCustomerId, customerId);
        }
        if (productId != null) {
            wrapper.eq(InvestmentAgreement::getProductId, productId);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(InvestmentAgreement::getStatus, status);
        }
        wrapper.notLike(InvestmentAgreement::getAgreementNo, "DEMO")
                .notLike(InvestmentAgreement::getAgreementNo, "E2E")
                .notLike(InvestmentAgreement::getAgreementNo, "TEST")
                .and(query -> query.isNull(InvestmentAgreement::getRemark)
                        .or()
                        .notLike(InvestmentAgreement::getRemark, "DEMO")
                        .notLike(InvestmentAgreement::getRemark, "E2E")
                        .notLike(InvestmentAgreement::getRemark, "TEST")
                        .notLike(InvestmentAgreement::getRemark, "Playwright")
                        .notLike(InvestmentAgreement::getRemark, "portfolio product"));
        wrapper.orderByDesc(InvestmentAgreement::getId);
        Page<InvestmentAgreement> page = investmentAgreementMapper.selectPage(new Page<>(normalizePageNo(pageNo), normalizePageSize(pageSize)), wrapper);
        return PageResult.<InvestmentAgreement>builder()
                .records(page.getRecords())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    private InvestmentAgreement getAgreement(Long agreementId) {
        InvestmentAgreement agreement = investmentAgreementMapper.selectById(agreementId);
        if (agreement == null) {
            throw new BusinessException(404, "投顾协议不存在");
        }
        return agreement;
    }

    private long normalizePageNo(Integer pageNo) {
        return pageNo == null || pageNo < 1 ? 1 : pageNo;
    }

    private long normalizePageSize(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 200);
    }
}
