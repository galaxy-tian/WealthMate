package com.example.advisor.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.trade.dto.RebalanceTaskAccountResponse;
import com.example.advisor.trade.entity.RebalanceTaskAccount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface RebalanceTaskAccountMapper extends BaseMapper<RebalanceTaskAccount> {

    int batchInsert(@Param("records") List<RebalanceTaskAccount> records);

    List<RebalanceTaskAccountResponse> selectTaskAccountList(@Param("taskId") Long taskId);
}
