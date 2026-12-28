package com.example.advisor.customer.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.customer.dto.KycSubmitRequest;
import com.example.advisor.customer.entity.CustomerKycOption;
import com.example.advisor.customer.entity.CustomerKycQuestion;
import com.example.advisor.customer.entity.CustomerRiskAssessment;
import com.example.advisor.customer.service.CustomerKycService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/customer-kyc")
public class CustomerKycController {

    private final CustomerKycService customerKycService;

    @PostMapping("/questions")
    public ApiResponse<Long> createQuestion(@RequestBody CustomerKycQuestion question) {
        return ApiResponse.ok(customerKycService.createQuestion(question));
    }

    @PostMapping("/options")
    public ApiResponse<Long> createOption(@RequestBody CustomerKycOption option) {
        return ApiResponse.ok(customerKycService.createOption(option));
    }

    @GetMapping("/questions")
    public ApiResponse<List<CustomerKycQuestion>> listQuestions() {
        return ApiResponse.ok(customerKycService.listQuestions());
    }

    @GetMapping("/options")
    public ApiResponse<List<CustomerKycOption>> listOptions(@RequestParam Long questionId) {
        return ApiResponse.ok(customerKycService.listOptions(questionId));
    }

    @PostMapping("/assessments")
    public ApiResponse<CustomerRiskAssessment> submitAssessment(@RequestBody KycSubmitRequest request) {
        return ApiResponse.ok(customerKycService.submitAssessment(request));
    }
}
