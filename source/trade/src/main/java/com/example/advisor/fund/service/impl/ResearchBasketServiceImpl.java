package com.example.advisor.fund.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.dto.FundListResponse;
import com.example.advisor.fund.dto.ResearchBasketCreateRequest;
import com.example.advisor.fund.dto.ResearchBasketCreateResponse;
import com.example.advisor.fund.dto.ResearchBasketDetailResponse;
import com.example.advisor.fund.dto.ResearchBasketFundUpdateRequest;
import com.example.advisor.fund.dto.ResearchBasketListResponse;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.entity.ResearchBasket;
import com.example.advisor.fund.entity.ResearchBasketFund;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.mapper.ResearchBasketFundMapper;
import com.example.advisor.fund.mapper.ResearchBasketMapper;
import com.example.advisor.fund.service.ResearchBasketService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ResearchBasketServiceImpl implements ResearchBasketService {

    private final ResearchBasketMapper researchBasketMapper;
    private final com.example.advisor.auth.service.AuthService auth;
    private final jakarta.servlet.http.HttpServletRequest http;

    private Long currentUser() {
        return auth.getUserInfo(http.getHeader("Authorization"),null).getUserId();
    }
    private final ResearchBasketFundMapper researchBasketFundMapper;
    private final FundMapper fundMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResearchBasketCreateResponse createBasket(ResearchBasketCreateRequest request) {
        if (!StringUtils.hasText(request.getBasketName())) {
            throw new BusinessException(400, "basketName cannot be blank");
        }
        if (CollectionUtils.isEmpty(request.getFundIds())) {
            throw new BusinessException(400, "fundIds cannot be empty");
        }

        List<Long> fundIds = request.getFundIds().stream()
                .collect(Collectors.collectingAndThen(
                        Collectors.toCollection(LinkedHashSet::new),
                        List::copyOf
                ));
        if (CollectionUtils.isEmpty(fundIds)) {
            throw new BusinessException(400, "fundIds cannot be empty");
        }

        validateFundsExist(fundIds);

        ResearchBasket basket = new ResearchBasket();
        basket.setBasketName(request.getBasketName().trim());
        basket.setDescription(request.getDescription());
        basket.setCreatedBy(currentUser());

        int insertCount = researchBasketMapper.insert(basket);
        if (insertCount != 1 || basket.getId() == null) {
            throw new BusinessException(500, "研究组合保存失败");
        }

        List<ResearchBasketFund> basketFunds = buildBasketFunds(basket.getId(), fundIds);
        int relationInsertCount = researchBasketFundMapper.batchInsert(basketFunds);
        if (relationInsertCount != basketFunds.size()) {
            throw new BusinessException(500, "研究组合基金关联保存失败");
        }

        return new ResearchBasketCreateResponse(basket.getId());
    }

    @Override
    public PageResult<ResearchBasketListResponse> searchBaskets(String keyword, long pageNo, long pageSize) {
        Page<ResearchBasketListResponse> page = new Page<>(pageNo, pageSize);
        Page<ResearchBasketListResponse> resultPage = researchBasketMapper.selectBasketPage(page, keyword, currentUser());
        return PageResult.<ResearchBasketListResponse>builder()
                .records(resultPage.getRecords())
                .total(resultPage.getTotal())
                .pageNo(resultPage.getCurrent())
                .pageSize(resultPage.getSize())
                .build();
    }

    @Override
    public ResearchBasketDetailResponse getBasketDetail(Long basketId) {
        ResearchBasket basket = researchBasketMapper.selectById(basketId);
        if (basket == null || !currentUser().equals(basket.getCreatedBy())) {
            throw new BusinessException(404, "研究组合不存在");
        }
        List<FundListResponse> funds = researchBasketFundMapper.selectFundsByBasketId(basketId);
        ResearchBasketDetailResponse response = new ResearchBasketDetailResponse();
        response.setBasketId(basket.getId());
        response.setBasketName(basket.getBasketName());
        response.setDescription(basket.getDescription());
        response.setFunds(funds == null ? Collections.emptyList() : funds);
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResearchBasketDetailResponse addFunds(Long basketId, ResearchBasketFundUpdateRequest request) {
        ResearchBasket basket = researchBasketMapper.selectById(basketId);
        if (basket == null || !currentUser().equals(basket.getCreatedBy())) {
            throw new BusinessException(404, "研究组合不存在");
        }
        if (CollectionUtils.isEmpty(request.getFundIds())) {
            throw new BusinessException(400, "fundIds cannot be empty");
        }

        List<Long> fundIds = request.getFundIds().stream()
                .collect(Collectors.collectingAndThen(
                        Collectors.toCollection(LinkedHashSet::new),
                        List::copyOf
                ));
        validateFundsExist(fundIds);

        List<ResearchBasketFund> existing = researchBasketFundMapper.selectList(new LambdaQueryWrapper<ResearchBasketFund>()
                .eq(ResearchBasketFund::getBasketId, basketId));
        Set<Long> existingFundIds = existing.stream()
                .map(ResearchBasketFund::getFundId)
                .collect(Collectors.toSet());
        int nextSortNo = existing.stream()
                .map(ResearchBasketFund::getSortNo)
                .filter(sortNo -> sortNo != null)
                .max(Integer::compareTo)
                .orElse(0) + 1;

        List<ResearchBasketFund> newRelations = new ArrayList<>();
        for (Long fundId : fundIds) {
            if (existingFundIds.contains(fundId)) {
                continue;
            }
            ResearchBasketFund relation = new ResearchBasketFund();
            relation.setBasketId(basketId);
            relation.setFundId(fundId);
            relation.setSortNo(nextSortNo++);
            newRelations.add(relation);
        }
        if (!newRelations.isEmpty()) {
            researchBasketFundMapper.batchInsert(newRelations);
        }
        return getBasketDetail(basketId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ResearchBasketDetailResponse removeFund(Long basketId, Long fundId) {
        ResearchBasket basket = researchBasketMapper.selectById(basketId);
        if (basket == null || !currentUser().equals(basket.getCreatedBy())) {
            throw new BusinessException(404, "研究组合不存在");
        }
        researchBasketFundMapper.delete(new LambdaQueryWrapper<ResearchBasketFund>()
                .eq(ResearchBasketFund::getBasketId, basketId)
                .eq(ResearchBasketFund::getFundId, fundId));
        return getBasketDetail(basketId);
    }

    private void validateFundsExist(List<Long> fundIds) {
        List<Fund> funds = fundMapper.selectBatchIds(fundIds);
        Set<Long> existingIds = funds.stream()
                .map(Fund::getId)
                .collect(Collectors.toSet());
        List<Long> missingFundIds = fundIds.stream()
                .filter(fundId -> !existingIds.contains(fundId))
                .toList();
        if (!missingFundIds.isEmpty()) {
            throw new BusinessException(400, "部分基金不存在: " + missingFundIds);
        }
    }

    private List<ResearchBasketFund> buildBasketFunds(Long basketId, List<Long> fundIds) {
        if (basketId == null) {
            throw new BusinessException(500, "研究组合主键回填失败");
        }
        List<ResearchBasketFund> basketFunds = new ArrayList<>(fundIds.size());
        for (int i = 0; i < fundIds.size(); i++) {
            ResearchBasketFund basketFund = new ResearchBasketFund();
            basketFund.setBasketId(basketId);
            basketFund.setFundId(fundIds.get(i));
            basketFund.setSortNo(i + 1);
            basketFunds.add(basketFund);
        }
        return basketFunds;
    }
}
