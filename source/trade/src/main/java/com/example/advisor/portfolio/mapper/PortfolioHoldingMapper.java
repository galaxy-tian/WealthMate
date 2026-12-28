package com.example.advisor.portfolio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.portfolio.dto.PortfolioHoldingResponse;
import com.example.advisor.portfolio.entity.PortfolioHolding;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PortfolioHoldingMapper extends BaseMapper<PortfolioHolding> {

    int batchInsert(@Param("records") List<PortfolioHolding> records);

    List<PortfolioHoldingResponse> selectHoldingList(@Param("productId") Long productId);
}
