package com.example.advisor.fund.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.fund.dto.ResearchBasketListResponse;
import com.example.advisor.fund.entity.ResearchBasket;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ResearchBasketMapper extends BaseMapper<ResearchBasket> {

    Page<ResearchBasketListResponse> selectBasketPage(Page<ResearchBasketListResponse> page, @Param("keyword") String keyword, @Param("owner") Long owner);
}
