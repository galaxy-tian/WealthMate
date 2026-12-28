package com.example.advisor.fund.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.fund.dto.FundManagerQueryRequest;
import com.example.advisor.fund.dto.FundManagerResponse;
import com.example.advisor.fund.entity.FundManager;
import com.example.advisor.fund.mapper.FundManagerMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FundManagerServiceImplTest {

    @Mock
    private FundManagerMapper fundManagerMapper;

    @InjectMocks
    private FundManagerServiceImpl fundManagerService;

    @Test
    void searchManagersSuccess() {
        FundManagerQueryRequest request = new FundManagerQueryRequest();
        request.setKeyword("张");
        request.setPageNo(1);
        request.setPageSize(10);

        FundManager manager = new FundManager();
        manager.setId(1L);
        manager.setManagerName("张三");
        manager.setEducation("硕士");
        manager.setProfile("资深基金经理");

        Page<FundManager> page = new Page<>(1, 10);
        page.setTotal(1);
        page.setRecords(List.of(manager));

        when(fundManagerMapper.selectPage(any(Page.class), any())).thenReturn(page);

        PageResult<FundManagerResponse> result = fundManagerService.searchManagers(request);

        assertEquals(1, result.getTotal());
        assertEquals("张三", result.getRecords().get(0).getManagerName());
    }
}
