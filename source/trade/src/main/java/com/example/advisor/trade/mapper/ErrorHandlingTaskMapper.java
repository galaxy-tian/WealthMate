package com.example.advisor.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.trade.dto.ErrorHandlingTaskQueryRequest;
import com.example.advisor.trade.dto.ErrorHandlingTaskResponse;
import com.example.advisor.trade.entity.ErrorHandlingTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ErrorHandlingTaskMapper extends BaseMapper<ErrorHandlingTask> {

    Page<ErrorHandlingTaskResponse> selectErrorTaskPage(Page<ErrorHandlingTaskResponse> page,
                                                        @Param("query") ErrorHandlingTaskQueryRequest query);
}
