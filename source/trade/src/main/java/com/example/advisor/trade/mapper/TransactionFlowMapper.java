package com.example.advisor.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.trade.entity.TransactionFlow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.example.advisor.trade.dto.TraceCoverage;
import java.util.List;

@Mapper
public interface TransactionFlowMapper extends BaseMapper<TransactionFlow> {

    // The summary cards and drill-down share the predicates in TransactionFlowMapper.xml.
    long countHistoricalMissingTradeFlows(@Param("includeTestData") boolean includeTestData);
    long countNewTraceTotal(@Param("includeTestData") boolean includeTestData);
    long countNewTraceComplete(@Param("includeTestData") boolean includeTestData);

    TraceCoverage countCoverage(@Param("accountId") Long accountId, @Param("includeTestData") boolean includeTestData);
    List<TraceCoverage.Row> coverageRows(@Param("accountId") Long accountId, @Param("includeTestData") boolean includeTestData,
                                         @Param("offset") long offset, @Param("limit") int limit);
}
