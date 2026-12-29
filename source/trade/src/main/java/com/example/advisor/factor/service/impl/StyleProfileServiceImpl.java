package com.example.advisor.factor.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.factor.dto.FactorBatchResultResponse;
import com.example.advisor.factor.dto.FundStyleProfileResponse;
import com.example.advisor.factor.dto.StyleProfileQueryRequest;
import com.example.advisor.factor.entity.DerivedFactor;
import com.example.advisor.factor.entity.DerivedFactorResult;
import com.example.advisor.factor.entity.FactorValue;
import com.example.advisor.factor.entity.FundStyleProfile;
import com.example.advisor.factor.entity.StyleFactor;
import com.example.advisor.factor.entity.StyleFactorItem;
import com.example.advisor.factor.mapper.DerivedFactorMapper;
import com.example.advisor.factor.mapper.DerivedFactorResultMapper;
import com.example.advisor.factor.mapper.FundStyleProfileMapper;
import com.example.advisor.factor.mapper.StyleFactorItemMapper;
import com.example.advisor.factor.mapper.StyleFactorMapper;
import com.example.advisor.factor.service.StyleProfileService;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.mapper.FundMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class StyleProfileServiceImpl implements StyleProfileService {

    private final FundStyleProfileMapper profileMapper;
    private final StyleFactorMapper styleFactorMapper;
    private final StyleFactorItemMapper styleFactorItemMapper;
    private final DerivedFactorMapper derivedFactorMapper;
    private final DerivedFactorResultMapper derivedFactorResultMapper;
    private final FundMapper fundMapper;
    private final FactorValueWriteSupport factorValueWriteSupport;

    @Override
    public FundStyleProfileResponse getFundProfile(Long fundId) {
        FundStyleProfile profile = profileMapper.selectOne(new LambdaQueryWrapper<FundStyleProfile>()
                .eq(FundStyleProfile::getFundId, fundId)
                .orderByDesc(FundStyleProfile::getProfileDate)
                .last("LIMIT 1"));
        if (profile == null) throw new BusinessException(404,"该基金尚无完整的风格测算结果");
        return profileMapper.ranked(profile.getProfileDate()).stream()
                .filter(p -> fundId.equals(p.getFundId())).findFirst().map(this::toResponse)
                .orElseThrow(() -> new BusinessException(404,"当前样本未覆盖该基金"));
    }

    @Override
    public PageResult<FundStyleProfileResponse> listProfiles(StyleProfileQueryRequest request) {
        LocalDate date = request.getProfileDate();
        if (date == null) {
            FundStyleProfile latest = profileMapper.selectOne(new LambdaQueryWrapper<FundStyleProfile>()
                    .orderByDesc(FundStyleProfile::getProfileDate)
                    .last("LIMIT 1"));
            date = latest == null ? null : latest.getProfileDate();
        }
        List<FundStyleProfileResponse> rows = profileMapper.ranked(date)
                .stream()
                .map(this::toResponse)
                .filter(row -> matches(row, request))
                .toList();
        int pageNo = request.getPageNo() == null || request.getPageNo() < 1 ? 1 : request.getPageNo();
        int pageSize = request.getPageSize() == null || request.getPageSize() < 1 ? 10 : Math.min(200, request.getPageSize());
        int from = Math.min((pageNo - 1) * pageSize, rows.size());
        int to = Math.min(from + pageSize, rows.size());
        return PageResult.<FundStyleProfileResponse>builder()
                .records(rows.subList(from, to))
                .total(rows.size())
                .pageNo(pageNo)
                .pageSize(pageSize)
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FactorBatchResultResponse calculateProfiles(LocalDate profileDate) {
        List<Fund> funds = fundMapper.selectList(new LambdaQueryWrapper<Fund>()
                .eq(Fund::getStatus, 1)
                .orderByAsc(Fund::getId)
                .last("LIMIT 500"));
        List<StyleFactor> styles = styleFactorMapper.selectList(new LambdaQueryWrapper<StyleFactor>()
                .eq(StyleFactor::getStatus, "ACTIVE")
                .orderByAsc(StyleFactor::getDisplayOrder)
                .orderByAsc(StyleFactor::getId));
        int success = 0;
        List<String> errors = new ArrayList<>();
        for (Fund fund : funds) {
            try {
                Map<String, BigDecimal> styleScores = new LinkedHashMap<>();
                for (StyleFactor style : styles) {
                    styleScores.put(style.getStyleCode(), calculateStyleScore(style, fund.getId(), profileDate));
                }
                FundStyleProfile profile = profileMapper.selectOne(new LambdaQueryWrapper<FundStyleProfile>()
                        .eq(FundStyleProfile::getFundId, fund.getId())
                        .eq(FundStyleProfile::getProfileDate, profileDate)
                        .last("LIMIT 1"));
                if (profile == null) {
                    profile = new FundStyleProfile();
                    profile.setFundId(fund.getId());
                    profile.setProfileDate(profileDate);
                }
                profile.setGrowthScore(scoreFor(styleScores, "STYLE_GROWTH"));
                profile.setValueScore(scoreFor(styleScores, "STYLE_VALUE"));
                profile.setBalancedScore(scoreFor(styleScores, "STYLE_BALANCED"));
                profile.setDefensiveScore(scoreFor(styleScores, "STYLE_DEFENSIVE"));
                profile.setAggressiveScore(scoreFor(styleScores, "STYLE_AGGRESSIVE"));
                List<Map.Entry<String, BigDecimal>> ranked = coreScores(profile).entrySet().stream()
                        .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                        .toList();
                profile.setPrimaryStyle(ranked.isEmpty() ? "均衡型" : ranked.get(0).getKey());
                profile.setSecondaryStyle(ranked.size() < 2 ? "稳健观察" : ranked.get(1).getKey());
                if (profile.getId() == null) {
                    profileMapper.insert(profile);
                } else {
                    profileMapper.updateById(profile);
                }
                success++;
            } catch (RuntimeException ex) {
                errors.add(fund.getFundName() + " 画像计算失败：" + ex.getMessage());
            }
        }
        return FactorBatchResultResponse.builder()
                .batchNo("风格画像计算-" + profileDate)
                .totalCount(funds.size())
                .successCount(success)
                .failCount(errors.size())
                .errorMessages(errors.stream().limit(20).toList())
                .build();
    }

    private BigDecimal calculateStyleScore(StyleFactor style, Long fundId, LocalDate date) {
        List<StyleFactorItem> items = styleFactorItemMapper.selectList(new LambdaQueryWrapper<StyleFactorItem>()
                .eq(StyleFactorItem::getStyleFactorId, style.getId()));
        if (items.isEmpty()) {
            return BigDecimal.valueOf(50);
        }
        BigDecimal totalWeight = items.stream()
                .map(StyleFactorItem::getWeight)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalWeight.compareTo(BigDecimal.ZERO) <= 0) {
            totalWeight = BigDecimal.valueOf(items.size());
        }
        BigDecimal score = BigDecimal.ZERO;
        for (StyleFactorItem item : items) {
            BigDecimal rawScore = "DERIVED".equalsIgnoreCase(item.getSourceType())
                    ? latestDerivedScore(item.getDerivedFactorId(), fundId, date)
                    : latestBaseScore(item.getBaseFactorId(), fundId, date);
            if ("NEGATIVE".equalsIgnoreCase(item.getDirection())) {
                rawScore = BigDecimal.valueOf(100).subtract(rawScore);
            } else if ("NEUTRAL".equalsIgnoreCase(item.getDirection())) {
                rawScore = BigDecimal.valueOf(100).subtract(rawScore.subtract(BigDecimal.valueOf(50)).abs().multiply(BigDecimal.valueOf(2)));
            }
            BigDecimal weight = item.getWeight() == null ? BigDecimal.ONE : item.getWeight();
            score = score.add(clamp(rawScore).multiply(weight).divide(totalWeight, 8, RoundingMode.HALF_UP));
        }
        return scale(clamp(score));
    }

    private BigDecimal latestBaseScore(Long factorId, Long fundId, LocalDate date) {
        FactorValue value = factorValueWriteSupport.latestValueOnOrBefore(factorId, "FUND", fundId, date);
        if (value == null || value.getFactorValue() == null) {
            return BigDecimal.valueOf(50);
        }
        BigDecimal raw = value.getFactorValue();
        if (raw.abs().compareTo(BigDecimal.ONE) <= 0) {
            return clamp(raw.multiply(BigDecimal.valueOf(100)));
        }
        if (raw.compareTo(BigDecimal.valueOf(100)) > 0) {
            return clamp(raw.divide(BigDecimal.valueOf(10000000), 6, RoundingMode.HALF_UP));
        }
        return clamp(raw);
    }

    private BigDecimal latestDerivedScore(Long derivedFactorId, Long fundId, LocalDate date) {
        DerivedFactorResult result = derivedFactorResultMapper.selectOne(new LambdaQueryWrapper<DerivedFactorResult>()
                .eq(DerivedFactorResult::getDerivedFactorId, derivedFactorId)
                .eq(DerivedFactorResult::getFundId, fundId)
                .le(DerivedFactorResult::getCalculationDate, date)
                .orderByDesc(DerivedFactorResult::getCalculationDate)
                .last("LIMIT 1"));
        return result == null || result.getNormalizedScore() == null ? BigDecimal.valueOf(50) : clamp(result.getNormalizedScore());
    }

    private FundStyleProfileResponse toResponse(FundStyleProfile profile) {
        Fund fund = fundMapper.selectById(profile.getFundId());
        FundStyleProfileResponse response = new FundStyleProfileResponse();
        response.setProfileId(profile.getId());
        response.setFundId(profile.getFundId());
        response.setFundCode(fund == null ? null : fund.getFundCode());
        response.setFundName(fund == null ? null : fund.getFundName());
        response.setProfileDate(profile.getProfileDate());
        response.setGrowthScore(profile.getGrowthScore());
        response.setValueScore(profile.getValueScore());
        response.setBalancedScore(profile.getBalancedScore());
        response.setDefensiveScore(profile.getDefensiveScore());
        response.setAggressiveScore(profile.getAggressiveScore());
        response.setPrimaryStyle(profile.getPrimaryStyle());
        response.setSecondaryStyle(profile.getSecondaryStyle());
        response.setComprehensiveScore(profile.getComprehensiveScore());
        response.setPeerRanking(profile.getPeerRanking());
        response.setStrengthText(strengthText(profile.getPrimaryStyle()));
        response.setRiskText(riskText(profile.getPrimaryStyle()));
        return response;
    }

    private boolean matches(FundStyleProfileResponse row, StyleProfileQueryRequest request) {
        if (StringUtils.hasText(request.getPrimaryStyle()) && !request.getPrimaryStyle().equals(row.getPrimaryStyle())) {
            return false;
        }
        if (StringUtils.hasText(request.getKeyword())) {
            return SearchText.matches(request.getKeyword(), row.getFundCode(), row.getFundName());
        }
        return true;
    }

    private Map<String, BigDecimal> coreScores(FundStyleProfile profile) {
        Map<String, BigDecimal> scores = new LinkedHashMap<>();
        scores.put("成长型", profile.getGrowthScore());
        scores.put("价值型", profile.getValueScore());
        scores.put("均衡型", profile.getBalancedScore());
        scores.put("防御型", profile.getDefensiveScore());
        scores.put("进取型", profile.getAggressiveScore());
        return scores;
    }

    private BigDecimal scoreFor(Map<String, BigDecimal> scores, String code) {
        return scale(scores.getOrDefault(code, BigDecimal.valueOf(50)));
    }

    private String strengthText(String primaryStyle) {
        return switch (String.valueOf(primaryStyle)) {
            case "成长型" -> "成长和动量指标突出，适合关注中长期弹性的配置。";
            case "价值型" -> "价值与红利特征较强，估值和收益稳定性表现更优。";
            case "防御型" -> "回撤控制和低波动特征较好，适合稳健配置。";
            case "进取型" -> "权益仓位和趋势因子较高，进攻属性更明显。";
            default -> "收益、风险和风格暴露较均衡，适合组合底仓观察。";
        };
    }

    private String riskText(String primaryStyle) {
        return switch (String.valueOf(primaryStyle)) {
            case "成长型" -> "需关注成长风格切换和波动放大风险。";
            case "价值型" -> "需关注价值风格修复节奏和估值陷阱风险。";
            case "防御型" -> "需关注上涨阶段弹性不足风险。";
            case "进取型" -> "需关注行业集中和净值波动风险。";
            default -> "需持续关注收益贡献来源是否稳定。";
        };
    }

    private BigDecimal clamp(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return value.max(BigDecimal.ZERO).min(BigDecimal.valueOf(100));
    }

    private BigDecimal scale(BigDecimal value) {
        return value == null ? null : value.setScale(6, RoundingMode.HALF_UP);
    }
}
