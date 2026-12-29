package com.example.advisor.fund.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.dto.FundListResponse;
import com.example.advisor.fund.dto.FundProfileResponse;
import com.example.advisor.fund.dto.FundQueryRequest;
import com.example.advisor.fund.mapper.FundManagerMapper;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.mapper.FundNavMapper;
import com.example.advisor.fund.mapper.FundTagMapper;
import com.example.advisor.fund.service.FundResearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FundResearchServiceImpl implements FundResearchService {

    private final FundMapper fundMapper;
    private final FundManagerMapper fundManagerMapper;
    private final FundTagMapper fundTagMapper;
    private final FundNavMapper fundNavMapper;

    @Override
    public PageResult<FundListResponse> searchFunds(FundQueryRequest request) {
        normalizeTagCodes(request);
        Page<FundListResponse> page = new Page<>(request.getPageNo(), request.getPageSize());
        Page<FundListResponse> resultPage = fundMapper.selectFundPage(page, request);
        return PageResult.<FundListResponse>builder()
                .records(resultPage.getRecords())
                .total(resultPage.getTotal())
                .pageNo(resultPage.getCurrent())
                .pageSize(resultPage.getSize())
                .build();
    }

    @Override
    public FundProfileResponse getFundProfile(Long fundId) {
        FundProfileResponse profile = fundMapper.selectFundProfile(fundId);
        if (profile == null) {
            throw new BusinessException(404, "基金详情不存在");
        }
        profile.setManagers(fundManagerMapper.selectManagerNamesByFundId(fundId));
        profile.setTags(fundTagMapper.selectTagsByFundId(fundId));
        profile.setNavList(fundNavMapper.selectLatestNavsByFundId(fundId));
        if (profile.getManagers() == null) {
            profile.setManagers(Collections.emptyList());
        }
        if (profile.getTags() == null) {
            profile.setTags(Collections.emptyList());
        }
        if (profile.getNavList() == null) {
            profile.setNavList(Collections.emptyList());
        }
        return profile;
    }

    private void normalizeTagCodes(FundQueryRequest request) {
        if (CollectionUtils.isEmpty(request.getTagCodes())) {
            request.setTagCodes(null);
            request.setTagCodeCount(null);
            return;
        }
        List<String> normalizedTagCodes = request.getTagCodes().stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .distinct()
                .toList();
        if (normalizedTagCodes.isEmpty()) {
            request.setTagCodes(null);
            request.setTagCodeCount(null);
            return;
        }
        request.setTagCodes(normalizedTagCodes);
        request.setTagCodeCount(normalizedTagCodes.size());
    }
}
