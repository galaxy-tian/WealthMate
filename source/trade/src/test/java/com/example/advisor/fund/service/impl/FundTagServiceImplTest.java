package com.example.advisor.fund.service.impl;

import com.example.advisor.fund.dto.FundTagResponse;
import com.example.advisor.fund.entity.FundTag;
import com.example.advisor.fund.mapper.FundTagMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FundTagServiceImplTest {

    @Mock
    private FundTagMapper fundTagMapper;

    @InjectMocks
    private FundTagServiceImpl fundTagService;

    @Test
    void listTagsSuccess() {
        FundTag tag1 = new FundTag();
        tag1.setId(1L);
        tag1.setTagCode("CSI300");
        tag1.setTagName("沪深300");
        tag1.setTagType("INDEX");

        FundTag tag2 = new FundTag();
        tag2.setId(2L);
        tag2.setTagCode("INDEX_ENHANCED");
        tag2.setTagName("指数增强");
        tag2.setTagType("INDEX");

        when(fundTagMapper.selectList(any())).thenReturn(List.of(tag1, tag2));

        List<FundTagResponse> result = fundTagService.listTags("INDEX");

        assertEquals(2, result.size());
        assertTrue(result.get(0).getTagCode().contains("CSI300"));
    }
}
