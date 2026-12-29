package com.example.advisor.customer.service;

import com.example.advisor.customer.dto.KycSubmitRequest;
import com.example.advisor.customer.entity.CustomerKycOption;
import com.example.advisor.customer.entity.CustomerKycQuestion;
import com.example.advisor.customer.entity.CustomerRiskAssessment;

import java.util.List;

public interface CustomerKycService {

    Long createQuestion(CustomerKycQuestion question);

    Long createOption(CustomerKycOption option);

    List<CustomerKycQuestion> listQuestions();

    List<CustomerKycOption> listOptions(Long questionId);

    CustomerRiskAssessment submitAssessment(KycSubmitRequest request);
}
