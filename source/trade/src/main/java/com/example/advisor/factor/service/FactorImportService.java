package com.example.advisor.factor.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.factor.dto.FactorBatchResultResponse;
import com.example.advisor.factor.dto.FactorImportLogQueryRequest;
import com.example.advisor.factor.dto.FactorImportLogResponse;
import org.springframework.web.multipart.MultipartFile;

public interface FactorImportService {

    FactorBatchResultResponse importCsv(MultipartFile file, Long createdBy);

    PageResult<FactorImportLogResponse> searchLogs(FactorImportLogQueryRequest request);

    FactorImportLogResponse getLog(Long id);
}
