package com.example.advisor.fund.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.fund.dto.FundPoolAuditQueryRequest;
import com.example.advisor.fund.dto.FundPoolAuditRequest;
import com.example.advisor.fund.dto.FundPoolAuditResponse;
import com.example.advisor.fund.dto.FundPoolInRequest;
import com.example.advisor.fund.dto.FundPoolOutRequest;
import com.example.advisor.fund.dto.FundPoolQueryRequest;
import com.example.advisor.fund.dto.FundPoolResponse;

public interface FundPoolService {

    PageResult<FundPoolResponse> searchPools(FundPoolQueryRequest request);

    FundPoolResponse getPool(Long id);

    Long applyIn(FundPoolInRequest request);

    Long applyOut(FundPoolOutRequest request);

    void audit(Long id, FundPoolAuditRequest request);

    PageResult<FundPoolAuditResponse> searchAudits(FundPoolAuditQueryRequest request);
}
