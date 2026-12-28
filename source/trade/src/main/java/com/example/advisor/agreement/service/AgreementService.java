package com.example.advisor.agreement.service;

import com.example.advisor.agreement.dto.AgreementSignRequest;
import com.example.advisor.agreement.entity.AgreementTemplate;
import com.example.advisor.agreement.entity.InvestmentAgreement;
import com.example.advisor.common.api.PageResult;

public interface AgreementService {

    Long createTemplate(AgreementTemplate template);

    PageResult<AgreementTemplate> searchTemplates(String keyword, String status, Integer pageNo, Integer pageSize);

    InvestmentAgreement signAgreement(AgreementSignRequest request);

    void revokeAgreement(Long agreementId);

    void terminateAgreement(Long agreementId);

    PageResult<InvestmentAgreement> searchAgreements(Long customerId, Long productId, String status, Integer pageNo, Integer pageSize);
}
