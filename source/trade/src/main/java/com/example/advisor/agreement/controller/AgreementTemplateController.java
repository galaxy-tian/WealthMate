package com.example.advisor.agreement.controller;

import com.example.advisor.agreement.entity.AgreementTemplate;
import com.example.advisor.agreement.service.AgreementService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/agreement-templates")
public class AgreementTemplateController {

    private final AgreementService agreementService;

    @PostMapping
    public ApiResponse<Long> createTemplate(@RequestBody AgreementTemplate template) {
        return ApiResponse.ok(agreementService.createTemplate(template));
    }

    @GetMapping
    public ApiResponse<PageResult<AgreementTemplate>> searchTemplates(@RequestParam(required = false) String keyword,
                                                                      @RequestParam(required = false) String status,
                                                                      @RequestParam(defaultValue = "1") Integer pageNo,
                                                                      @RequestParam(defaultValue = "10") Integer pageSize) {
        return ApiResponse.ok(agreementService.searchTemplates(keyword, status, pageNo, pageSize));
    }
}
