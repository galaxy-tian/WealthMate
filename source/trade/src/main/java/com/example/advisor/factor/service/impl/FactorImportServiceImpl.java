package com.example.advisor.factor.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.factor.dto.FactorBatchResultResponse;
import com.example.advisor.factor.dto.FactorImportLogQueryRequest;
import com.example.advisor.factor.dto.FactorImportLogResponse;
import com.example.advisor.factor.entity.Factor;
import com.example.advisor.factor.entity.FactorImportLog;
import com.example.advisor.factor.mapper.FactorImportLogMapper;
import com.example.advisor.factor.service.FactorImportService;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class FactorImportServiceImpl implements FactorImportService {

    private final FactorImportLogMapper factorImportLogMapper;
    private final FactorValueWriteSupport factorValueWriteSupport;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FactorBatchResultResponse importCsv(MultipartFile file, Long createdBy) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "导入文件不能为空");
        }
        String fileName = file.getOriginalFilename();
        String sourceType = resolveSourceType(fileName);
        String batchNo = "因子导入-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        FactorImportLog log = new FactorImportLog();
        log.setBatchNo(batchNo);
        log.setFileName(fileName);
        log.setSourceType(sourceType);
        log.setImportStatus("PROCESSING");
        log.setTotalCount(0);
        log.setSuccessCount(0);
        log.setFailCount(0);
        log.setOperatorName(createdBy == null ? "系统导入" : "用户" + createdBy);
        log.setCreatedBy(createdBy);
        factorImportLogMapper.insert(log);

        int successCount = 0;
        List<String> errors = new ArrayList<>();
        Set<String> factorCodes = new LinkedHashSet<>();
        List<ImportRow> rows = new ArrayList<>();
        try {
            rows = readImportRows(file, sourceType);
            for (ImportRow row : rows) {
                try {
                    Factor factor = factorValueWriteSupport.getFactorByCode(row.factorCode());
                    Long targetId = factorValueWriteSupport.resolveTargetId(row.targetType(), row.targetCode());
                    factorValueWriteSupport.upsert(factor.getId(), row.targetType(), targetId, row.valueDate(), row.factorValue(), batchNo);
                    factorCodes.add(row.factorCode());
                    successCount++;
                } catch (Exception ex) {
                    errors.add("line=" + row.lineNo() + ", reason=" + ex.getMessage());
                }
            }
            log.setImportStatus(errors.isEmpty() ? "SUCCESS" : (successCount > 0 ? "PARTIAL_SUCCESS" : "FAILED"));
        } catch (Exception ex) {
            log.setImportStatus("FAILED");
            errors.add("文件读取失败: " + ex.getMessage());
        }
        log.setFactorCode(factorCodes.size() == 1 ? factorCodes.iterator().next() : (factorCodes.isEmpty() ? null : "多因子"));
        log.setTotalCount(rows.size());
        log.setSuccessCount(successCount);
        log.setFailCount(errors.size());
        log.setErrorMessage(String.join("; ", errors.stream().limit(20).toList()));
        log.setFinishTime(LocalDateTime.now());
        factorImportLogMapper.updateById(log);

        return FactorBatchResultResponse.builder()
                .batchId(log.getId())
                .batchNo(batchNo)
                .totalCount(rows.size())
                .successCount(successCount)
                .failCount(errors.size())
                .errorMessages(errors.stream().limit(20).toList())
                .build();
    }

    @Override
    public PageResult<FactorImportLogResponse> searchLogs(FactorImportLogQueryRequest request) {
        Page<FactorImportLog> page = factorImportLogMapper.selectPage(
                new Page<>(normalizePageNo(request.getPageNo()), normalizePageSize(request.getPageSize())),
                buildQuery(request)
        );
        return PageResult.<FactorImportLogResponse>builder()
                .records(page.getRecords().stream().map(this::toResponse).toList())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    public FactorImportLogResponse getLog(Long id) {
        FactorImportLog log = factorImportLogMapper.selectById(id);
        if (log == null) {
            throw new BusinessException(404, "因子导入日志不存在");
        }
        return toResponse(log);
    }

    private QueryWrapper<FactorImportLog> buildQuery(FactorImportLogQueryRequest request) {
        QueryWrapper<FactorImportLog> wrapper = new QueryWrapper<>();
        if (StringUtils.hasText(request.getBatchNo())) {
            wrapper.like("batch_no", SearchText.likeLiteral(request.getBatchNo()));
        }
        if (StringUtils.hasText(request.getFactorCode())) {
            wrapper.like("factor_code", SearchText.likeLiteral(request.getFactorCode()));
        }
        if (StringUtils.hasText(request.getImportStatus())) {
            wrapper.eq("import_status", request.getImportStatus());
        }
        if (request.getStartTime() != null) {
            wrapper.ge("created_at", request.getStartTime());
        }
        if (request.getEndTime() != null) {
            wrapper.le("created_at", request.getEndTime());
        }
        wrapper.orderByDesc("id");
        return wrapper;
    }

    private FactorImportLogResponse toResponse(FactorImportLog log) {
        FactorImportLogResponse response = new FactorImportLogResponse();
        response.setImportLogId(log.getId());
        response.setBatchNo(log.getBatchNo());
        response.setFactorCode(log.getFactorCode());
        response.setFileName(log.getFileName());
        response.setSourceType(log.getSourceType());
        response.setImportStatus(log.getImportStatus());
        response.setTotalCount(log.getTotalCount());
        response.setSuccessCount(log.getSuccessCount());
        response.setFailCount(log.getFailCount());
        response.setErrorMessage(log.getErrorMessage());
        response.setOperatorName(log.getOperatorName());
        response.setCreatedBy(log.getCreatedBy());
        response.setFinishTime(log.getFinishTime());
        response.setCreatedAt(log.getCreatedAt());
        return response;
    }

    private List<ImportRow> readImportRows(MultipartFile file, String sourceType) throws Exception {
        return "XLSX".equals(sourceType) ? readXlsxRows(file.getInputStream()) : readCsvRows(file.getInputStream());
    }

    private List<ImportRow> readCsvRows(InputStream inputStream) throws Exception {
        List<ImportRow> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            int lineNo = 0;
            Map<String, Integer> header = null;
            while ((line = reader.readLine()) != null) {
                lineNo++;
                if (!StringUtils.hasText(line)) {
                    continue;
                }
                String[] columns = parseCsvLine(line);
                if (header == null && looksLikeHeader(columns)) {
                    header = buildHeader(columns);
                    validateHeader(header);
                    continue;
                }
                rows.add(buildImportRow(columns, header, lineNo));
            }
        }
        if (rows.isEmpty()) {
            throw new BusinessException(400, "导入文件没有可处理的数据行");
        }
        return rows;
    }

    private List<ImportRow> readXlsxRows(InputStream inputStream) throws Exception {
        List<ImportRow> rows = new ArrayList<>();
        DataFormatter formatter = new DataFormatter(Locale.CHINA);
        try (Workbook workbook = WorkbookFactory.create(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            Map<String, Integer> header = null;
            for (Row row : sheet) {
                int lineNo = row.getRowNum() + 1;
                String[] columns = new String[Math.max(row.getLastCellNum(), 0)];
                boolean hasText = false;
                for (int i = 0; i < columns.length; i++) {
                    columns[i] = formatter.formatCellValue(row.getCell(i)).trim();
                    hasText = hasText || StringUtils.hasText(columns[i]);
                }
                if (!hasText) {
                    continue;
                }
                if (header == null && looksLikeHeader(columns)) {
                    header = buildHeader(columns);
                    validateHeader(header);
                    continue;
                }
                rows.add(buildImportRow(columns, header, lineNo));
            }
        }
        if (rows.isEmpty()) {
            throw new BusinessException(400, "导入文件没有可处理的数据行");
        }
        return rows;
    }

    private ImportRow buildImportRow(String[] columns, Map<String, Integer> header, int lineNo) {
        if (header == null) {
            if (columns.length < 5) {
                throw new BusinessException(400, "字段数量不足");
            }
            return toImportRow(columns[0], columns[1], columns[2], columns[3], columns[4], lineNo);
        }
        String factorCode = columnValue(columns, header, "factor_code", "factorcode");
        String fundCode = columnValue(columns, header, "fund_code", "fundcode");
        String targetType = StringUtils.hasText(fundCode) ? "FUND" : columnValue(columns, header, "target_type", "targettype");
        String targetCode = StringUtils.hasText(fundCode) ? fundCode : columnValue(columns, header, "target_code", "targetcode");
        String factorDate = columnValue(columns, header, "factor_date", "factordate", "value_date", "valuedate");
        String factorValue = columnValue(columns, header, "factor_value", "factorvalue", "value");
        return toImportRow(factorCode, targetType, targetCode, factorDate, factorValue, lineNo);
    }

    private ImportRow toImportRow(String factorCode, String targetType, String targetCode, String factorDate, String factorValue, int lineNo) {
        if (!StringUtils.hasText(factorCode)) {
            throw new BusinessException(400, "factor_code不能为空");
        }
        if (!StringUtils.hasText(targetType)) {
            throw new BusinessException(400, "target_type不能为空");
        }
        if (!StringUtils.hasText(targetCode)) {
            throw new BusinessException(400, "目标对象编码不能为空");
        }
        if (!StringUtils.hasText(factorDate)) {
            throw new BusinessException(400, "factor_date不能为空");
        }
        if (!StringUtils.hasText(factorValue)) {
            throw new BusinessException(400, "factor_value不能为空");
        }
        return new ImportRow(
                factorCode.trim(),
                targetType.trim(),
                targetCode.trim(),
                LocalDate.parse(factorDate.trim()),
                new BigDecimal(factorValue.trim()),
                lineNo
        );
    }

    private void validateHeader(Map<String, Integer> header) {
        if (!header.containsKey("factor_code") && !header.containsKey("factorcode")) {
            throw new BusinessException(400, "缺少必填列factor_code");
        }
        boolean hasFundCode = header.containsKey("fund_code") || header.containsKey("fundcode");
        boolean hasTargetPair = (header.containsKey("target_type") || header.containsKey("targettype"))
                && (header.containsKey("target_code") || header.containsKey("targetcode"));
        if (!hasFundCode && !hasTargetPair) {
            throw new BusinessException(400, "缺少必填列fund_code或target_type/target_code");
        }
        if (!header.containsKey("factor_date") && !header.containsKey("factordate") && !header.containsKey("value_date") && !header.containsKey("valuedate")) {
            throw new BusinessException(400, "缺少必填列factor_date");
        }
        if (!header.containsKey("factor_value") && !header.containsKey("factorvalue") && !header.containsKey("value")) {
            throw new BusinessException(400, "缺少必填列factor_value");
        }
    }

    private String[] parseCsvLine(String line) {
        return line.split(",", -1);
    }

    private boolean looksLikeHeader(String[] columns) {
        for (String column : columns) {
            String normalized = normalizeHeader(column);
            if ("factor_code".equals(normalized) || "factorcode".equals(normalized)) {
                return true;
            }
        }
        return false;
    }

    private Map<String, Integer> buildHeader(String[] columns) {
        Map<String, Integer> header = new HashMap<>();
        for (int i = 0; i < columns.length; i++) {
            header.put(normalizeHeader(columns[i]), i);
        }
        return header;
    }

    private String normalizeHeader(String value) {
        return String.valueOf(value)
                .replace("\uFEFF", "")
                .trim()
                .toLowerCase(Locale.ROOT)
                .replace("-", "_")
                .replace(" ", "_");
    }

    private String columnValue(String[] columns, Map<String, Integer> header, String... names) {
        for (String name : names) {
            Integer index = header.get(name);
            if (index != null && index >= 0 && index < columns.length) {
                return columns[index];
            }
        }
        return "";
    }

    private String resolveSourceType(String fileName) {
        String normalized = String.valueOf(fileName).toLowerCase(Locale.ROOT);
        if (normalized.endsWith(".csv") || normalized.endsWith(".txt")) {
            return "CSV";
        }
        if (normalized.endsWith(".xlsx")) {
            return "XLSX";
        }
        throw new BusinessException(400, "仅支持CSV或XLSX文件");
    }

    private long normalizePageNo(Integer pageNo) {
        return pageNo == null || pageNo < 1 ? 1 : pageNo;
    }

    private long normalizePageSize(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 200);
    }

    private record ImportRow(
            String factorCode,
            String targetType,
            String targetCode,
            LocalDate valueDate,
            BigDecimal factorValue,
            int lineNo
    ) {
    }
}
