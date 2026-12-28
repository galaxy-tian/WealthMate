package com.example.advisor.fund.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.fund.dto.FundTagResponse;
import com.example.advisor.fund.entity.FundTag;
import com.example.advisor.fund.mapper.FundTagMapper;
import com.example.advisor.fund.service.FundTagService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FundTagServiceImpl implements FundTagService {

    private final FundTagMapper fundTagMapper;

    @Override
    public List<FundTagResponse> listTags(String tagType) {
        LambdaQueryWrapper<FundTag> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StringUtils.hasText(tagType), FundTag::getTagType, tagType)
                .orderByAsc(FundTag::getTagType)
                .orderByAsc(FundTag::getId);
        return fundTagMapper.selectList(wrapper).stream()
                .map(this::toResponse)
                .toList();
    }

    private FundTagResponse toResponse(FundTag tag) {
        FundTagResponse response = new FundTagResponse();
        response.setTagId(tag.getId());
        response.setTagCode(tag.getTagCode());
        response.setTagName(tag.getTagName());
        response.setTagType(tag.getTagType());
        return response;
    }
}
