package com.example.advisor.suitability.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.suitability.dto.SuitabilityCheckRequest;
import com.example.advisor.suitability.entity.SuitabilityCheck;

public interface SuitabilityCheckService {

    SuitabilityCheck check(SuitabilityCheckRequest request);

    PageResult<SuitabilityCheck> searchChecks(Long customerId, Long productId, String checkResult, Integer pageNo, Integer pageSize);
}
