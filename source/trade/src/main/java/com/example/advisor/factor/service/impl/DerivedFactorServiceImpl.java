package com.example.advisor.factor.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.factor.dto.DerivedFactorCalculateRequest;
import com.example.advisor.factor.dto.DerivedFactorCalculationResponse;
import com.example.advisor.factor.dto.DerivedFactorCreateRequest;
import com.example.advisor.factor.dto.DerivedFactorItemResponse;
import com.example.advisor.factor.dto.DerivedFactorItemSaveRequest;
import com.example.advisor.factor.dto.DerivedFactorPreviewResponse;
import com.example.advisor.factor.dto.DerivedFactorQueryRequest;
import com.example.advisor.factor.dto.DerivedFactorResponse;
import com.example.advisor.factor.dto.DerivedFactorResultDetailResponse;
import com.example.advisor.factor.dto.DerivedFactorResultQueryRequest;
import com.example.advisor.factor.dto.DerivedFactorResultResponse;
import com.example.advisor.factor.dto.FactorBatchResultResponse;
import com.example.advisor.factor.dto.FactorDistributionResponse;
import com.example.advisor.factor.entity.DerivedFactor;
import com.example.advisor.factor.entity.DerivedFactorCalculation;
import com.example.advisor.factor.entity.DerivedFactorItem;
import com.example.advisor.factor.entity.DerivedFactorResult;
import com.example.advisor.factor.entity.DerivedFactorResultDetail;
import com.example.advisor.factor.entity.Factor;
import com.example.advisor.factor.entity.FactorValue;
import com.example.advisor.factor.mapper.DerivedFactorCalculationMapper;
import com.example.advisor.factor.mapper.DerivedFactorItemMapper;
import com.example.advisor.factor.mapper.DerivedFactorMapper;
import com.example.advisor.factor.mapper.DerivedFactorResultDetailMapper;
import com.example.advisor.factor.mapper.DerivedFactorResultMapper;
import com.example.advisor.factor.mapper.FactorMapper;
import com.example.advisor.factor.service.DerivedFactorService;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.mapper.FundMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DerivedFactorServiceImpl implements DerivedFactorService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final DerivedFactorMapper derivedFactorMapper;
    private final DerivedFactorItemMapper derivedFactorItemMapper;
    private final DerivedFactorCalculationMapper calculationMapper;
    private final DerivedFactorResultMapper resultMapper;
    private final DerivedFactorResultDetailMapper resultDetailMapper;
    private final FactorMapper factorMapper;
    private final FundMapper fundMapper;
    private final FactorValueWriteSupport factorValueWriteSupport;

    @Override
    public PageResult<DerivedFactorResponse> search(DerivedFactorQueryRequest request) {
        LambdaQueryWrapper<DerivedFactor> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(request.getKeyword())) {
            wrapper.and(q -> q.like(DerivedFactor::getFactorCode, SearchText.likeLiteral(request.getKeyword()))
                    .or().like(DerivedFactor::getFactorName, SearchText.likeLiteral(request.getKeyword()))
                    .or().like(DerivedFactor::getFactorDesc, SearchText.likeLiteral(request.getKeyword())));
        }
        if (StringUtils.hasText(request.getCategory())) {
            wrapper.eq(DerivedFactor::getFactorCategory, normalizeUpper(request.getCategory(), null));
        }
        if (StringUtils.hasText(request.getStatus())) {
            wrapper.eq(DerivedFactor::getStatus, normalizeUpper(request.getStatus(), null));
        }
        if (StringUtils.hasText(request.getCreator())) {
            wrapper.like(DerivedFactor::getCreatorName, SearchText.likeLiteral(request.getCreator()));
        }
        wrapper.orderByDesc(DerivedFactor::getUpdateTime).orderByDesc(DerivedFactor::getId);
        Page<DerivedFactor> page = derivedFactorMapper.selectPage(new Page<>(request.getPageNo(), request.getPageSize()), wrapper);
        return PageResult.<DerivedFactorResponse>builder()
                .records(page.getRecords().stream().map(factor -> toResponse(factor, false)).toList())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    public DerivedFactorResponse getDetail(Long id) {
        return toResponse(getExisting(id), true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(DerivedFactorCreateRequest request) {
        validate(request, null);
        DerivedFactor factor = new DerivedFactor();
        fillDerivedFactor(factor, request);
        factor.setVersion(1);
        factor.setStatus(normalizeUpper(request.getStatus(), "ACTIVE"));
        derivedFactorMapper.insert(factor);
        replaceItems(factor.getId(), normalizeItems(request.getItems()));
        upsertVisibleFactor(factor);
        return factor.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, DerivedFactorCreateRequest request) {
        DerivedFactor factor = getExisting(id);
        validate(request, id);
        fillDerivedFactor(factor, request);
        factor.setVersion((factor.getVersion() == null ? 1 : factor.getVersion()) + 1);
        derivedFactorMapper.updateById(factor);
        replaceItems(id, normalizeItems(request.getItems()));
        upsertVisibleFactor(factor);
    }

    @Override
    public DerivedFactorPreviewResponse preview(DerivedFactorCreateRequest request) {
        validate(request, null);
        DerivedFactor transientFactor = new DerivedFactor();
        fillDerivedFactor(transientFactor, request);
        List<DerivedFactorItem> items = normalizeItems(request.getItems()).stream()
                .map(item -> toEntity(null, item, item.getSortNo() == null ? 0 : item.getSortNo()))
                .toList();
        CalculationOutcome outcome = compute(transientFactor, items, resolveFunds(null), LocalDate.now(), false);
        DerivedFactorPreviewResponse response = new DerivedFactorPreviewResponse();
        response.setTopFunds(outcome.results.stream().limit(10).map(this::toResultResponse).toList());
        response.setBottomFunds(outcome.results.stream()
                .sorted(Comparator.comparing(ComputedResult::normalizedScore))
                .limit(10)
                .map(this::toResultResponse)
                .toList());
        response.setScoreDistribution(buildDistribution(outcome.results));
        response.setSampleCount(outcome.results.size());
        response.setMissingCount(outcome.missingCount);
        response.setExcludedCount(outcome.excludedCount);
        return response;
    }

    @Override
    public void validate(DerivedFactorCreateRequest request, Long excludeId) {
        if (!StringUtils.hasText(request.getFactorCode())) {
            throw new BusinessException(400, "因子编码不能为空");
        }
        if (!StringUtils.hasText(request.getFactorName())) {
            throw new BusinessException(400, "因子名称不能为空");
        }
        if (!StringUtils.hasText(request.getTargetType()) || !"FUND".equalsIgnoreCase(request.getTargetType())) {
            throw new BusinessException(400, "本轮衍生因子仅支持基金目标");
        }
        ensureUniqueCodeAndName(request, excludeId);
        List<DerivedFactorItemSaveRequest> items = normalizeItems(request.getItems());
        if (items.size() < 2) {
            throw new BusinessException(400, "至少选择两个基础因子");
        }
        Set<Long> seen = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        for (DerivedFactorItemSaveRequest item : items) {
            Long baseFactorId = resolveBaseFactorId(item);
            if (!seen.add(baseFactorId)) {
                throw new BusinessException(400, "不能重复选择同一因子");
            }
            Factor base = factorMapper.selectById(baseFactorId);
            if (base == null) {
                throw new BusinessException(400, "基础因子不存在");
            }
            if (!"ACTIVE".equalsIgnoreCase(base.getStatus())) {
                throw new BusinessException(400, "基础因子不可用");
            }
            String direction = normalizeUpper(firstText(item.getFactorDirection(), item.getDirection()), "POSITIVE");
            if ("NEUTRAL".equals(direction) && item.getTargetValue() == null) {
                throw new BusinessException(400, "中性因子必须设置目标值");
            }
            if (item.getWeight() == null || item.getWeight().compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException(400, "权重不能为负数");
            }
            total = total.add(item.getWeight());
        }
        if (total.compareTo(BigDecimal.valueOf(99.99)) < 0 || total.compareTo(BigDecimal.valueOf(100.01)) > 0) {
            throw new BusinessException(400, "权重合计必须为100%");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FactorBatchResultResponse calculate(Long id, DerivedFactorCalculateRequest request) {
        DerivedFactor factor = getExisting(id);
        List<DerivedFactorItem> items = listItems(id);
        if (items.size() < 2) {
            throw new BusinessException(400, "衍生因子未配置足够的组成因子");
        }
        LocalDate calculationDate = request.getCalculationDate() != null ? request.getCalculationDate() : request.getValueDate();
        if (calculationDate == null) {
            calculationDate = LocalDate.now();
        }
        List<Fund> funds = resolveFunds(CollectionUtils.isEmpty(request.getFundIds()) ? request.getTargetIds() : request.getFundIds());
        boolean overwrite = Boolean.TRUE.equals(request.getOverwrite());

        DerivedFactorCalculation calculation = new DerivedFactorCalculation();
        calculation.setDerivedFactorId(id);
        calculation.setCalculationDate(calculationDate);
        calculation.setCalculationStatus("RUNNING");
        calculation.setOperatorName(StringUtils.hasText(request.getOperatorName()) ? request.getOperatorName() : "系统计算");
        calculation.setStartedAt(LocalDateTime.now());
        calculation.setTotalFundCount(funds.size());
        calculation.setSuccessCount(0);
        calculation.setFailureCount(0);
        calculationMapper.insert(calculation);

        try {
            long existing = resultMapper.selectCount(new LambdaQueryWrapper<DerivedFactorResult>()
                    .eq(DerivedFactorResult::getDerivedFactorId, id)
                    .eq(DerivedFactorResult::getCalculationDate, calculationDate));
            if (existing > 0 && !overwrite) {
                calculation.setCalculationStatus("SUCCESS");
                calculation.setSuccessCount((int) existing);
                calculation.setFailureCount(0);
                calculation.setErrorMessage("同日期结果已存在，未重复插入。");
                calculation.setFinishedAt(LocalDateTime.now());
                calculationMapper.updateById(calculation);
                return FactorBatchResultResponse.builder()
                        .batchNo("衍生因子计算-" + id + "-" + calculationDate)
                        .totalCount(funds.size())
                        .successCount((int) existing)
                        .failCount(0)
                        .errorMessages(List.of("同日期结果已存在，未重复插入。"))
                        .build();
            }
            if (overwrite) {
                deleteResults(id, calculationDate);
            }
            CalculationOutcome outcome = compute(factor, items, funds, calculationDate, true);
            saveResults(factor, calculationDate, outcome.results);
            calculation.setCalculationStatus(outcome.errors.isEmpty() ? "SUCCESS" : "PARTIAL_SUCCESS");
            calculation.setSuccessCount(outcome.results.size());
            calculation.setFailureCount(outcome.errors.size());
            calculation.setErrorMessage(String.join("；", outcome.errors.stream().limit(10).toList()));
            calculation.setFinishedAt(LocalDateTime.now());
            calculationMapper.updateById(calculation);
            return FactorBatchResultResponse.builder()
                    .batchNo("衍生因子计算-" + id + "-" + calculationDate)
                    .totalCount(funds.size())
                    .successCount(outcome.results.size())
                    .failCount(outcome.errors.size())
                    .errorMessages(outcome.errors.stream().limit(20).toList())
                    .build();
        } catch (RuntimeException ex) {
            calculation.setCalculationStatus("FAILED");
            calculation.setFailureCount(funds.size());
            calculation.setErrorMessage(ex.getMessage());
            calculation.setFinishedAt(LocalDateTime.now());
            calculationMapper.updateById(calculation);
            throw ex;
        }
    }

    @Override
    public PageResult<DerivedFactorResultResponse> listResults(Long id, DerivedFactorResultQueryRequest request) {
        getExisting(id);
        LocalDate date = resolveResultDate(id, request.getCalculationDate());
        List<DerivedFactorResultResponse> rows = resultMapper.selectList(new LambdaQueryWrapper<DerivedFactorResult>()
                        .eq(DerivedFactorResult::getDerivedFactorId, id)
                        .eq(date != null, DerivedFactorResult::getCalculationDate, date)
                        .orderByAsc(DerivedFactorResult::getRanking).orderByAsc(DerivedFactorResult::getFundId))
                .stream()
                .map(result -> toResultResponse(result, false))
                .filter(row -> matchesResultFilter(row, request))
                .toList();
        int pageNo = normalizePageNo(request.getPageNo());
        int pageSize = normalizePageSize(request.getPageSize());
        int from = Math.min((pageNo - 1) * pageSize, rows.size());
        int to = Math.min(from + pageSize, rows.size());
        return PageResult.<DerivedFactorResultResponse>builder()
                .records(rows.subList(from, to))
                .total(rows.size())
                .pageNo(pageNo)
                .pageSize(pageSize)
                .build();
    }

    @Override
    public DerivedFactorResultResponse getFundResult(Long id, Long fundId, DerivedFactorResultQueryRequest request) {
        getExisting(id);
        LocalDate date = resolveResultDate(id, request.getCalculationDate());
        DerivedFactorResult result = resultMapper.selectOne(new LambdaQueryWrapper<DerivedFactorResult>()
                .eq(DerivedFactorResult::getDerivedFactorId, id)
                .eq(DerivedFactorResult::getFundId, fundId)
                .eq(date != null, DerivedFactorResult::getCalculationDate, date)
                .orderByDesc(DerivedFactorResult::getCalculationDate)
                .last("LIMIT 1"));
        if (result == null) {
            throw new BusinessException(404, "未找到该基金的衍生因子结果");
        }
        return toResultResponse(result, true);
    }

    @Override
    public List<DerivedFactorCalculationResponse> listCalculations(Long id) {
        getExisting(id);
        return calculationMapper.selectList(new LambdaQueryWrapper<DerivedFactorCalculation>()
                        .eq(DerivedFactorCalculation::getDerivedFactorId, id)
                        .orderByDesc(DerivedFactorCalculation::getCalculationDate)
                        .orderByDesc(DerivedFactorCalculation::getId))
                .stream()
                .map(this::toCalculationResponse)
                .toList();
    }

    private void fillDerivedFactor(DerivedFactor factor, DerivedFactorCreateRequest request) {
        factor.setFactorCode(request.getFactorCode().trim());
        factor.setFactorName(request.getFactorName().trim());
        factor.setFactorDesc(firstText(request.getFactorDesc(), request.getDescription(), "用于基金评分排名的衍生因子。"));
        factor.setFactorCategory(normalizeUpper(request.getFactorCategory(), "SCORE"));
        factor.setNormalizationMethod(normalizeUpper(request.getNormalizationMethod(), "PERCENTILE"));
        factor.setMissingValueMethod(normalizeUpper(request.getMissingValueMethod(), "MEDIAN"));
        factor.setOutlierMethod(normalizeUpper(request.getOutlierMethod(), "WINSORIZE"));
        factor.setCalculationFrequency(normalizeUpper(request.getCalculationFrequency(), "MONTHLY"));
        factor.setCreatorId(request.getCreatorId());
        factor.setCreatorName(firstText(request.getCreatorName(), "研究员"));
    }

    private void ensureUniqueCodeAndName(DerivedFactorCreateRequest request, Long excludeId) {
        LambdaQueryWrapper<DerivedFactor> codeWrapper = new LambdaQueryWrapper<DerivedFactor>()
                .eq(DerivedFactor::getFactorCode, request.getFactorCode().trim());
        LambdaQueryWrapper<DerivedFactor> nameWrapper = new LambdaQueryWrapper<DerivedFactor>()
                .eq(DerivedFactor::getFactorName, request.getFactorName().trim());
        if (excludeId != null) {
            codeWrapper.ne(DerivedFactor::getId, excludeId);
            nameWrapper.ne(DerivedFactor::getId, excludeId);
        }
        if (derivedFactorMapper.selectCount(codeWrapper) > 0) {
            throw new BusinessException(400, "因子编码已存在");
        }
        if (derivedFactorMapper.selectCount(nameWrapper) > 0) {
            throw new BusinessException(400, "因子名称已存在");
        }
    }

    private List<DerivedFactorItemSaveRequest> normalizeItems(List<DerivedFactorItemSaveRequest> sourceItems) {
        if (CollectionUtils.isEmpty(sourceItems)) {
            throw new BusinessException(400, "组成因子不能为空");
        }
        BigDecimal total = sourceItems.stream()
                .map(DerivedFactorItemSaveRequest::getWeight)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        boolean ratioMode = total.compareTo(BigDecimal.ONE) <= 0;
        List<DerivedFactorItemSaveRequest> items = new ArrayList<>();
        for (int i = 0; i < sourceItems.size(); i++) {
            DerivedFactorItemSaveRequest source = sourceItems.get(i);
            DerivedFactorItemSaveRequest item = new DerivedFactorItemSaveRequest();
            item.setFactorId(resolveBaseFactorId(source));
            item.setBaseFactorId(resolveBaseFactorId(source));
            item.setDirection(firstText(source.getFactorDirection(), source.getDirection(), "POSITIVE"));
            item.setFactorDirection(item.getDirection());
            item.setTargetValue(source.getTargetValue());
            item.setWeight(ratioMode ? source.getWeight().multiply(HUNDRED) : source.getWeight());
            item.setSortNo(source.getSortNo() == null ? i + 1 : source.getSortNo());
            items.add(item);
        }
        return items;
    }

    private void replaceItems(Long derivedFactorId, List<DerivedFactorItemSaveRequest> items) {
        derivedFactorItemMapper.delete(new LambdaQueryWrapper<DerivedFactorItem>()
                .eq(DerivedFactorItem::getDerivedFactorId, derivedFactorId));
        int index = 1;
        for (DerivedFactorItemSaveRequest request : items) {
            derivedFactorItemMapper.insert(toEntity(derivedFactorId, request, index++));
        }
    }

    private DerivedFactorItem toEntity(Long derivedFactorId, DerivedFactorItemSaveRequest request, int sortNo) {
        DerivedFactorItem item = new DerivedFactorItem();
        item.setDerivedFactorId(derivedFactorId);
        item.setFactorId(resolveBaseFactorId(request));
        item.setBaseFactorId(resolveBaseFactorId(request));
        item.setFactorDirection(normalizeUpper(firstText(request.getFactorDirection(), request.getDirection()), "POSITIVE"));
        item.setTargetValue(request.getTargetValue());
        item.setWeight(request.getWeight().setScale(6, RoundingMode.HALF_UP));
        item.setSortNo(request.getSortNo() == null ? sortNo : request.getSortNo());
        return item;
    }

    private DerivedFactor getExisting(Long id) {
        DerivedFactor factor = derivedFactorMapper.selectById(id);
        if (factor == null) {
            throw new BusinessException(404, "衍生因子不存在");
        }
        return factor;
    }

    private List<DerivedFactorItem> listItems(Long id) {
        return derivedFactorItemMapper.selectList(new LambdaQueryWrapper<DerivedFactorItem>()
                .eq(DerivedFactorItem::getDerivedFactorId, id)
                .orderByAsc(DerivedFactorItem::getSortNo)
                .orderByAsc(DerivedFactorItem::getId));
    }

    private CalculationOutcome compute(DerivedFactor factor, List<DerivedFactorItem> items, List<Fund> funds, LocalDate calculationDate, boolean persistMode) {
        Map<Long, Fund> fundMap = funds.stream().collect(Collectors.toMap(Fund::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        Map<Long, Map<Long, BigDecimal>> rawByFactor = new LinkedHashMap<>();
        List<String> errors = new ArrayList<>();
        int missingCount = 0;
        for (DerivedFactorItem item : items) {
            Long baseFactorId = resolveItemFactorId(item);
            Map<Long, BigDecimal> rawValues = new LinkedHashMap<>();
            for (Fund fund : funds) {
                FactorValue value = factorValueWriteSupport.latestValueOnOrBefore(baseFactorId, "FUND", fund.getId(), calculationDate);
                if (value == null) {
                    missingCount++;
                    if ("EXCLUDE".equalsIgnoreCase(factor.getMissingValueMethod())) {
                        continue;
                    }
                }
                rawValues.put(fund.getId(), value == null ? null : value.getFactorValue());
            }
            rawByFactor.put(baseFactorId, rawValues);
        }

        Set<Long> excludedFunds = new HashSet<>();
        Map<Long, Map<Long, ScoreValue>> standardizedByFactor = new LinkedHashMap<>();
        for (DerivedFactorItem item : items) {
            Long baseFactorId = resolveItemFactorId(item);
            Map<Long, BigDecimal> rawValues = rawByFactor.getOrDefault(baseFactorId, Map.of());
            if ("EXCLUDE".equalsIgnoreCase(factor.getMissingValueMethod())) {
                funds.stream()
                        .filter(fund -> !rawValues.containsKey(fund.getId()))
                        .forEach(fund -> excludedFunds.add(fund.getId()));
            }
            Map<Long, BigDecimal> filled = fillMissing(rawValues, fundMap.keySet(), factor.getMissingValueMethod());
            Map<Long, BigDecimal> processed = processOutliers(filled, factor.getOutlierMethod());
            Map<Long, BigDecimal> directional = applyDirection(processed, item);
            Map<Long, BigDecimal> standardized = standardize(directional, factor.getNormalizationMethod());
            Map<Long, ScoreValue> scores = new HashMap<>();
            for (Long fundId : fundMap.keySet()) {
                scores.put(fundId, new ScoreValue(rawValues.get(fundId), processed.get(fundId), standardized.get(fundId)));
            }
            standardizedByFactor.put(baseFactorId, scores);
        }

        List<ComputedResult> results = new ArrayList<>();
        for (Fund fund : funds) {
            if (excludedFunds.contains(fund.getId())) {
                continue;
            }
            BigDecimal score = BigDecimal.ZERO;
            BigDecimal rawScore = BigDecimal.ZERO;
            List<ComputedDetail> details = new ArrayList<>();
            for (DerivedFactorItem item : items) {
                Long baseFactorId = resolveItemFactorId(item);
                ScoreValue value = standardizedByFactor.getOrDefault(baseFactorId, Map.of()).get(fund.getId());
                if (value == null || value.standardized == null) {
                    errors.add(fund.getFundName() + " 缺少可计算因子值");
                    continue;
                }
                BigDecimal weightRatio = item.getWeight().divide(HUNDRED, 8, RoundingMode.HALF_UP);
                BigDecimal weighted = value.standardized.multiply(weightRatio);
                score = score.add(weighted);
                rawScore = rawScore.add((value.processed == null ? BigDecimal.ZERO : value.processed).multiply(weightRatio));
                details.add(new ComputedDetail(baseFactorId, value.raw, value.processed, value.standardized, weighted));
            }
            if (details.size() == items.size()) {
                ComputedResult result = new ComputedResult();
                result.derivedFactorId = factor.getId();
                result.fund = fund;
                result.calculationDate = calculationDate;
                result.rawScore = rawScore;
                result.normalizedScore = clamp(score);
                result.sampleCount = details.size();
                result.details = details;
                results.add(result);
            }
        }
        results.sort(Comparator.comparing(ComputedResult::normalizedScore).reversed());
        int total = results.size();
        for (int i = 0; i < total; i++) {
            ComputedResult result = results.get(i);
            result.ranking = i + 1;
            result.percentileRank = total <= 1 ? HUNDRED : HUNDRED.multiply(BigDecimal.valueOf(total - i - 1)).divide(BigDecimal.valueOf(total - 1), 6, RoundingMode.HALF_UP);
        }
        CalculationOutcome outcome = new CalculationOutcome();
        outcome.results = results;
        outcome.errors = errors;
        outcome.missingCount = missingCount;
        outcome.excludedCount = excludedFunds.size();
        return outcome;
    }

    private Map<Long, BigDecimal> fillMissing(Map<Long, BigDecimal> rawValues, Set<Long> fundIds, String method) {
        List<BigDecimal> present = rawValues.values().stream().filter(Objects::nonNull).sorted().toList();
        BigDecimal fallback = switch (normalizeUpper(method, "MEDIAN")) {
            case "MEAN" -> average(present);
            case "ZERO" -> BigDecimal.ZERO;
            case "EXCLUDE" -> null;
            default -> median(present);
        };
        Map<Long, BigDecimal> filled = new LinkedHashMap<>();
        for (Long fundId : fundIds) {
            BigDecimal value = rawValues.get(fundId);
            filled.put(fundId, value == null ? fallback : value);
        }
        return filled;
    }

    private Map<Long, BigDecimal> processOutliers(Map<Long, BigDecimal> values, String method) {
        List<BigDecimal> present = values.values().stream().filter(Objects::nonNull).sorted().toList();
        if (present.isEmpty() || "NONE".equalsIgnoreCase(method)) {
            return values;
        }
        BigDecimal lower;
        BigDecimal upper;
        if ("CLIP_3SIGMA".equalsIgnoreCase(method)) {
            BigDecimal avg = average(present);
            BigDecimal std = stddev(present, avg);
            lower = avg.subtract(std.multiply(BigDecimal.valueOf(3)));
            upper = avg.add(std.multiply(BigDecimal.valueOf(3)));
        } else {
            lower = percentile(present, 0.05);
            upper = percentile(present, 0.95);
        }
        Map<Long, BigDecimal> processed = new LinkedHashMap<>();
        values.forEach((fundId, value) -> processed.put(fundId, value == null ? null : value.max(lower).min(upper)));
        return processed;
    }

    private Map<Long, BigDecimal> applyDirection(Map<Long, BigDecimal> values, DerivedFactorItem item) {
        String direction = normalizeUpper(item.getFactorDirection(), "POSITIVE");
        Map<Long, BigDecimal> adjusted = new LinkedHashMap<>();
        values.forEach((fundId, value) -> {
            if (value == null) {
                adjusted.put(fundId, null);
            } else if ("NEGATIVE".equals(direction)) {
                adjusted.put(fundId, value.negate());
            } else if ("NEUTRAL".equals(direction)) {
                BigDecimal target = item.getTargetValue() == null ? BigDecimal.ZERO : item.getTargetValue();
                adjusted.put(fundId, value.subtract(target).abs().negate());
            } else {
                adjusted.put(fundId, value);
            }
        });
        return adjusted;
    }

    private Map<Long, BigDecimal> standardize(Map<Long, BigDecimal> values, String method) {
        List<Map.Entry<Long, BigDecimal>> present = values.entrySet().stream()
                .filter(entry -> entry.getValue() != null)
                .sorted(Map.Entry.comparingByValue())
                .toList();
        Map<Long, BigDecimal> result = new LinkedHashMap<>();
        if (present.isEmpty()) {
            return result;
        }
        String normalized = normalizeUpper(method, "PERCENTILE");
        if ("NONE".equals(normalized)) {
            values.forEach((fundId, value) -> result.put(fundId, value == null ? null : clamp(value)));
            return result;
        }
        if ("ZSCORE".equals(normalized)) {
            List<BigDecimal> list = present.stream().map(Map.Entry::getValue).toList();
            BigDecimal avg = average(list);
            BigDecimal std = stddev(list, avg);
            values.forEach((fundId, value) -> {
                if (value == null) {
                    result.put(fundId, null);
                } else if (std.compareTo(BigDecimal.ZERO) == 0) {
                    result.put(fundId, BigDecimal.valueOf(50));
                } else {
                    BigDecimal z = value.subtract(avg).divide(std, 8, RoundingMode.HALF_UP);
                    result.put(fundId, clamp(BigDecimal.valueOf(50).add(z.multiply(BigDecimal.valueOf(15)))));
                }
            });
            return result;
        }
        BigDecimal min = present.get(0).getValue();
        BigDecimal max = present.get(present.size() - 1).getValue();
        if ("MIN_MAX".equals(normalized)) {
            values.forEach((fundId, value) -> {
                if (value == null) {
                    result.put(fundId, null);
                } else if (max.compareTo(min) == 0) {
                    result.put(fundId, BigDecimal.valueOf(50));
                } else {
                    result.put(fundId, value.subtract(min).multiply(HUNDRED).divide(max.subtract(min), 6, RoundingMode.HALF_UP));
                }
            });
            return result;
        }
        Map<Long, Integer> order = new HashMap<>();
        for (int i = 0; i < present.size(); i++) {
            order.put(present.get(i).getKey(), i);
        }
        values.forEach((fundId, value) -> {
            if (value == null) {
                result.put(fundId, null);
            } else if (present.size() == 1) {
                result.put(fundId, HUNDRED);
            } else {
                result.put(fundId, HUNDRED.multiply(BigDecimal.valueOf(order.get(fundId))).divide(BigDecimal.valueOf(present.size() - 1), 6, RoundingMode.HALF_UP));
            }
        });
        return result;
    }

    private void saveResults(DerivedFactor factor, LocalDate calculationDate, List<ComputedResult> computedResults) {
        Factor visibleFactor = getVisibleFactor(factor);
        for (ComputedResult computed : computedResults) {
            DerivedFactorResult result = new DerivedFactorResult();
            result.setDerivedFactorId(factor.getId());
            result.setFundId(computed.fund.getId());
            result.setCalculationDate(calculationDate);
            result.setRawScore(scale(computed.rawScore));
            result.setNormalizedScore(scale(computed.normalizedScore));
            result.setPercentileRank(scale(computed.percentileRank));
            result.setRanking(computed.ranking);
            result.setSampleCount(computed.sampleCount);
            resultMapper.insert(result);
            for (ComputedDetail detail : computed.details) {
                DerivedFactorResultDetail entity = new DerivedFactorResultDetail();
                entity.setResultId(result.getId());
                entity.setBaseFactorId(detail.baseFactorId);
                entity.setRawValue(scale(detail.rawValue));
                entity.setProcessedValue(scale(detail.processedValue));
                entity.setStandardizedValue(scale(detail.standardizedValue));
                entity.setWeightedScore(scale(detail.weightedScore));
                resultDetailMapper.insert(entity);
            }
            if (visibleFactor != null) {
                factorValueWriteSupport.upsert(visibleFactor.getId(), "FUND", computed.fund.getId(), calculationDate, scale(computed.normalizedScore), "衍生因子计算");
            }
        }
    }

    private void deleteResults(Long derivedFactorId, LocalDate date) {
        List<Long> resultIds = resultMapper.selectList(new LambdaQueryWrapper<DerivedFactorResult>()
                        .eq(DerivedFactorResult::getDerivedFactorId, derivedFactorId)
                        .eq(DerivedFactorResult::getCalculationDate, date))
                .stream()
                .map(DerivedFactorResult::getId)
                .toList();
        if (!resultIds.isEmpty()) {
            resultDetailMapper.delete(new LambdaQueryWrapper<DerivedFactorResultDetail>()
                    .in(DerivedFactorResultDetail::getResultId, resultIds));
            resultMapper.deleteBatchIds(resultIds);
        }
    }

    private void upsertVisibleFactor(DerivedFactor derivedFactor) {
        Factor factor = getVisibleFactor(derivedFactor);
        if (factor == null) {
            factor = new Factor();
            factor.setFactorCode(derivedFactor.getFactorCode());
            factor.setFactorType("DERIVED");
            factor.setTargetType("FUND");
            factor.setSourceType("DERIVED");
        }
        factor.setFactorName(derivedFactor.getFactorName());
        factor.setFactorCategory(derivedFactor.getFactorCategory());
        factor.setDataSource("衍生因子计算");
        factor.setValueUnit("评分");
        factor.setCalculationFrequency("月频");
        factor.setFormula("系统按配置生成的加权评分模型");
        factor.setDescription(derivedFactor.getFactorDesc());
        factor.setApplicableScope("基金评分、排名与投研筛选");
        factor.setStatus(derivedFactor.getStatus());
        if (factor.getId() == null) {
            factorMapper.insert(factor);
        } else {
            factorMapper.updateById(factor);
        }
    }

    private Factor getVisibleFactor(DerivedFactor derivedFactor) {
        return factorMapper.selectOne(new LambdaQueryWrapper<Factor>()
                .eq(Factor::getFactorCode, derivedFactor.getFactorCode())
                .last("LIMIT 1"));
    }

    private DerivedFactorResponse toResponse(DerivedFactor factor, boolean detail) {
        DerivedFactorResponse response = new DerivedFactorResponse();
        response.setDerivedFactorId(factor.getId());
        response.setFactorCode(factor.getFactorCode());
        response.setFactorName(factor.getFactorName());
        response.setFactorDesc(factor.getFactorDesc());
        response.setFactorCategory(factor.getFactorCategory());
        response.setNormalizationMethod(factor.getNormalizationMethod());
        response.setMissingValueMethod(factor.getMissingValueMethod());
        response.setOutlierMethod(factor.getOutlierMethod());
        response.setCalculationFrequency(factor.getCalculationFrequency());
        response.setStatus(factor.getStatus());
        response.setVersion(factor.getVersion());
        response.setCreatorId(factor.getCreatorId());
        response.setCreatorName(factor.getCreatorName());
        List<DerivedFactorItemResponse> items = listItems(factor.getId()).stream().map(this::toItemResponse).toList();
        response.setItemCount(items.size());
        response.setItems(detail ? items : null);
        List<DerivedFactorCalculationResponse> calculations = listCalculationsQuiet(factor.getId());
        response.setCalculations(detail ? calculations : null);
        if (!calculations.isEmpty()) {
            DerivedFactorCalculationResponse latest = calculations.get(0);
            response.setLatestCalculatedAt(latest.getFinishedAt());
            response.setLatestCalculationStatus(latest.getCalculationStatus());
        }
        setLatestStats(response, factor.getId(), detail);
        response.setCreateTime(factor.getCreateTime());
        response.setUpdateTime(factor.getUpdateTime());
        return response;
    }

    private DerivedFactorItemResponse toItemResponse(DerivedFactorItem item) {
        Long baseFactorId = resolveItemFactorId(item);
        Factor factor = factorMapper.selectById(baseFactorId);
        DerivedFactorItemResponse response = new DerivedFactorItemResponse();
        response.setItemId(item.getId());
        response.setDerivedFactorId(item.getDerivedFactorId());
        response.setFactorId(baseFactorId);
        response.setBaseFactorId(baseFactorId);
        response.setFactorCode(factor == null ? null : factor.getFactorCode());
        response.setFactorName(factor == null ? null : factor.getFactorName());
        response.setFactorDirection(item.getFactorDirection());
        response.setTargetValue(item.getTargetValue());
        response.setWeight(item.getWeight());
        response.setSortNo(item.getSortNo());
        response.setCreatedAt(item.getCreatedAt());
        return response;
    }

    private DerivedFactorCalculationResponse toCalculationResponse(DerivedFactorCalculation calculation) {
        DerivedFactorCalculationResponse response = new DerivedFactorCalculationResponse();
        response.setCalculationId(calculation.getId());
        response.setDerivedFactorId(calculation.getDerivedFactorId());
        response.setCalculationDate(calculation.getCalculationDate());
        response.setCalculationStatus(calculation.getCalculationStatus());
        response.setTotalFundCount(calculation.getTotalFundCount());
        response.setSuccessCount(calculation.getSuccessCount());
        response.setFailureCount(calculation.getFailureCount());
        response.setErrorMessage(calculation.getErrorMessage());
        response.setStartedAt(calculation.getStartedAt());
        response.setFinishedAt(calculation.getFinishedAt());
        response.setOperatorName(calculation.getOperatorName());
        return response;
    }

    private DerivedFactorResultResponse toResultResponse(DerivedFactorResult result, boolean withDetails) {
        Fund fund = fundMapper.selectById(result.getFundId());
        DerivedFactorResultResponse response = new DerivedFactorResultResponse();
        response.setResultId(result.getId());
        response.setDerivedFactorId(result.getDerivedFactorId());
        response.setFundId(result.getFundId());
        response.setFundCode(fund == null ? null : fund.getFundCode());
        response.setFundName(fund == null ? null : fund.getFundName());
        response.setFundType(fund == null ? null : fund.getFundType());
        response.setRiskLevel(fund == null ? null : fund.getRiskLevel());
        response.setCalculationDate(result.getCalculationDate());
        response.setRawScore(result.getRawScore());
        response.setNormalizedScore(result.getNormalizedScore());
        response.setPercentileRank(result.getPercentileRank());
        response.setRanking(result.getRanking());
        response.setSampleCount(result.getSampleCount());
        if (withDetails) {
            List<DerivedFactorResultDetailResponse> details = resultDetailMapper.selectList(new LambdaQueryWrapper<DerivedFactorResultDetail>()
                            .eq(DerivedFactorResultDetail::getResultId, result.getId())
                            .orderByDesc(DerivedFactorResultDetail::getWeightedScore))
                    .stream()
                    .map(this::toDetailResponse)
                    .toList();
            response.setDetails(details);
            response.setPrimaryContribution(details.isEmpty() ? null : details.get(0).getFactorName());
        } else {
            DerivedFactorResultDetail detail = resultDetailMapper.selectOne(new LambdaQueryWrapper<DerivedFactorResultDetail>()
                    .eq(DerivedFactorResultDetail::getResultId, result.getId())
                    .orderByDesc(DerivedFactorResultDetail::getWeightedScore)
                    .last("LIMIT 1"));
            if (detail != null) {
                Factor base = factorMapper.selectById(detail.getBaseFactorId());
                response.setPrimaryContribution(base == null ? null : base.getFactorName());
            }
        }
        return response;
    }

    private DerivedFactorResultResponse toResultResponse(ComputedResult result) {
        DerivedFactorResultResponse response = new DerivedFactorResultResponse();
        response.setFundId(result.fund.getId());
        response.setFundCode(result.fund.getFundCode());
        response.setFundName(result.fund.getFundName());
        response.setFundType(result.fund.getFundType());
        response.setRiskLevel(result.fund.getRiskLevel());
        response.setCalculationDate(result.calculationDate);
        response.setRawScore(scale(result.rawScore));
        response.setNormalizedScore(scale(result.normalizedScore));
        response.setPercentileRank(scale(result.percentileRank));
        response.setRanking(result.ranking);
        response.setSampleCount(result.sampleCount);
        return response;
    }

    private DerivedFactorResultDetailResponse toDetailResponse(DerivedFactorResultDetail detail) {
        Factor factor = factorMapper.selectById(detail.getBaseFactorId());
        DerivedFactorResultDetailResponse response = new DerivedFactorResultDetailResponse();
        response.setDetailId(detail.getId());
        response.setBaseFactorId(detail.getBaseFactorId());
        response.setFactorCode(factor == null ? null : factor.getFactorCode());
        response.setFactorName(factor == null ? null : factor.getFactorName());
        response.setRawValue(detail.getRawValue());
        response.setProcessedValue(detail.getProcessedValue());
        response.setStandardizedValue(detail.getStandardizedValue());
        response.setWeightedScore(detail.getWeightedScore());
        return response;
    }

    private void setLatestStats(DerivedFactorResponse response, Long id, boolean detail) {
        LocalDate date = resolveResultDate(id, null);
        if (date == null) {
            return;
        }
        var rows = resultMapper.selectList(new LambdaQueryWrapper<DerivedFactorResult>()
                .eq(DerivedFactorResult::getDerivedFactorId, id)
                .eq(DerivedFactorResult::getCalculationDate, date)
                .orderByAsc(DerivedFactorResult::getRanking)
                .orderByAsc(DerivedFactorResult::getFundId));
        List<BigDecimal> scores = rows.stream().map(DerivedFactorResult::getNormalizedScore)
                .filter(Objects::nonNull).toList();
        response.setScoreDate(date);
        if(detail) {
            // All valid raw values, including negative returns, have cross-sectional scores.
            int[] bins = new int[5];
            for (var score : scores) {
                bins[Math.max(0,Math.min(4,score.intValue()/20))]++;
            }
            response.setScoreDistribution(java.util.Arrays.stream(bins).boxed().toList());
            response.setTopFunds(rows.stream().limit(20).map(r -> toResultResponse(r,false)).toList());
        }
        if (!scores.isEmpty()) {
            response.setAverageScore(scale(average(scores)));
            response.setMaxScore(scores.stream().max(Comparator.naturalOrder()).orElse(null));
            response.setMinScore(scores.stream().min(Comparator.naturalOrder()).orElse(null));
        }
    }

    private List<DerivedFactorCalculationResponse> listCalculationsQuiet(Long id) {
        return calculationMapper.selectList(new LambdaQueryWrapper<DerivedFactorCalculation>()
                        .eq(DerivedFactorCalculation::getDerivedFactorId, id)
                        .orderByDesc(DerivedFactorCalculation::getCalculationDate)
                        .orderByDesc(DerivedFactorCalculation::getId)
                        .last("LIMIT 8"))
                .stream()
                .map(this::toCalculationResponse)
                .toList();
    }

    private List<FactorDistributionResponse.Bucket> buildDistribution(List<ComputedResult> results) {
        long[] buckets = new long[5];
        for (ComputedResult result : results) {
            int index = Math.min(4, Math.max(0, result.normalizedScore.intValue() / 20));
            buckets[index]++;
        }
        String[] names = {"0-20", "20-40", "40-60", "60-80", "80-100"};
        List<FactorDistributionResponse.Bucket> list = new ArrayList<>();
        for (int i = 0; i < buckets.length; i++) {
            FactorDistributionResponse.Bucket bucket = new FactorDistributionResponse.Bucket();
            bucket.setName(names[i]);
            bucket.setCount(buckets[i]);
            list.add(bucket);
        }
        return list;
    }

    private List<Fund> resolveFunds(List<Long> fundIds) {
        LambdaQueryWrapper<Fund> wrapper = new LambdaQueryWrapper<Fund>()
                .eq(Fund::getStatus, 1)
                .orderByAsc(Fund::getId);
        if (!CollectionUtils.isEmpty(fundIds)) {
            wrapper.in(Fund::getId, fundIds);
        } else {
            wrapper.last("LIMIT 500");
        }
        List<Fund> funds = fundMapper.selectList(wrapper);
        if (funds.isEmpty()) {
            throw new BusinessException(400, "没有可计算基金");
        }
        return funds;
    }

    private LocalDate resolveResultDate(Long id, LocalDate requested) {
        if (requested != null) {
            return requested;
        }
        DerivedFactorResult latest = resultMapper.selectOne(new LambdaQueryWrapper<DerivedFactorResult>()
                .eq(DerivedFactorResult::getDerivedFactorId, id)
                .orderByDesc(DerivedFactorResult::getCalculationDate)
                .last("LIMIT 1"));
        return latest == null ? null : latest.getCalculationDate();
    }

    private boolean matchesResultFilter(DerivedFactorResultResponse row, DerivedFactorResultQueryRequest request) {
        if (StringUtils.hasText(request.getFundType()) && !request.getFundType().equalsIgnoreCase(row.getFundType())) {
            return false;
        }
        if (request.getRiskLevel() != null && !request.getRiskLevel().equals(row.getRiskLevel())) {
            return false;
        }
        if (StringUtils.hasText(request.getKeyword())) {
            return SearchText.matches(request.getKeyword(), row.getFundCode(), row.getFundName());
        }
        return true;
    }

    private Long resolveBaseFactorId(DerivedFactorItemSaveRequest item) {
        return item.getBaseFactorId() != null ? item.getBaseFactorId() : item.getFactorId();
    }

    private Long resolveItemFactorId(DerivedFactorItem item) {
        return item.getBaseFactorId() != null ? item.getBaseFactorId() : item.getFactorId();
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String normalizeUpper(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase(Locale.ROOT) : fallback;
    }

    private int normalizePageNo(Integer value) {
        return value == null || value < 1 ? 1 : value;
    }

    private int normalizePageSize(Integer value) {
        return value == null || value < 1 ? 10 : Math.min(value, 200);
    }

    private BigDecimal median(List<BigDecimal> values) {
        if (values.isEmpty()) {
            return BigDecimal.ZERO;
        }
        int middle = values.size() / 2;
        if (values.size() % 2 == 1) {
            return values.get(middle);
        }
        return values.get(middle - 1).add(values.get(middle)).divide(BigDecimal.valueOf(2), 8, RoundingMode.HALF_UP);
    }

    private BigDecimal average(List<BigDecimal> values) {
        if (values.isEmpty()) {
            return BigDecimal.ZERO;
        }
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(values.size()), 8, RoundingMode.HALF_UP);
    }

    private BigDecimal stddev(List<BigDecimal> values, BigDecimal avg) {
        if (values.size() <= 1) {
            return BigDecimal.ZERO;
        }
        double variance = values.stream()
                .map(value -> value.subtract(avg).doubleValue())
                .mapToDouble(value -> value * value)
                .sum() / values.size();
        return BigDecimal.valueOf(Math.sqrt(variance)).setScale(8, RoundingMode.HALF_UP);
    }

    private BigDecimal percentile(List<BigDecimal> values, double percentile) {
        if (values.isEmpty()) {
            return BigDecimal.ZERO;
        }
        int index = (int) Math.floor((values.size() - 1) * percentile);
        return values.get(Math.min(values.size() - 1, Math.max(0, index)));
    }

    private BigDecimal clamp(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return value.max(BigDecimal.ZERO).min(HUNDRED);
    }

    private BigDecimal scale(BigDecimal value) {
        return value == null ? null : value.setScale(6, RoundingMode.HALF_UP);
    }

    private record ScoreValue(BigDecimal raw, BigDecimal processed, BigDecimal standardized) {
    }

    private record ComputedDetail(Long baseFactorId, BigDecimal rawValue, BigDecimal processedValue, BigDecimal standardizedValue, BigDecimal weightedScore) {
    }

    private static class ComputedResult {
        private Long derivedFactorId;
        private Fund fund;
        private LocalDate calculationDate;
        private BigDecimal rawScore;
        private BigDecimal normalizedScore;
        private BigDecimal percentileRank;
        private Integer ranking;
        private Integer sampleCount;
        private List<ComputedDetail> details;

        private BigDecimal normalizedScore() {
            return normalizedScore;
        }
    }

    private static class CalculationOutcome {
        private List<ComputedResult> results = List.of();
        private List<String> errors = List.of();
        private int missingCount;
        private int excludedCount;
    }
}
