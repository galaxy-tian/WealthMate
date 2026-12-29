package com.example.advisor.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.trade.entity.BusinessNoCounter;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;

@Mapper
public interface BusinessNoCounterMapper extends BaseMapper<BusinessNoCounter> {

    @Select("SELECT COALESCE(MAX(CAST(SUBSTRING(flow_no,11) AS UNSIGNED)),0) FROM transaction_flow WHERE flow_no LIKE CONCAT(#{dayPrefix},'%')")
    long maxFlowSequence(@Param("dayPrefix") String dayPrefix);

    @Select("SELECT COALESCE(MAX(CAST(SUBSTRING(fee_no,12) AS UNSIGNED)),0) FROM fee_detail WHERE fee_no LIKE CONCAT(#{dayPrefix},'%')")
    long maxFeeSequence(@Param("dayPrefix") String dayPrefix);

    @Select("""
        SELECT COALESCE(MAX(CAST(SUBSTRING(task_no,11) AS UNSIGNED)),0) FROM rebalance_task
        WHERE task_no LIKE CONCAT(#{dayPrefix},'%') AND SUBSTRING(task_no,11) REGEXP '^[0-9]{1,18}$'
        """)
    long maxTaskSequence(@Param("dayPrefix") String dayPrefix);

    @Select("""
        SELECT COALESCE(MAX(CAST(SUBSTRING(rebalance_no,11) AS UNSIGNED)),0) FROM account_rebalance
        WHERE rebalance_no LIKE CONCAT(#{dayPrefix},'%') AND SUBSTRING(rebalance_no,11) REGEXP '^[0-9]{1,18}$'
        """)
    long maxAccountPlanSequence(@Param("dayPrefix") String dayPrefix);

    @Select("""
        SELECT COALESCE(MAX(CAST(SUBSTRING(approval_no,11) AS UNSIGNED)),0) FROM rebalance_approval_log
        WHERE approval_no LIKE CONCAT(#{dayPrefix},'%') AND SUBSTRING(approval_no,11) REGEXP '^[0-9]{1,18}$'
        """)
    long maxApprovalSequence(@Param("dayPrefix") String dayPrefix);

    @Select("""
        SELECT COALESCE(MAX(CAST(SUBSTRING(delivery_no,11) AS UNSIGNED)),0) FROM delivery_order
        WHERE delivery_no LIKE CONCAT(#{dayPrefix},'%') AND SUBSTRING(delivery_no,11) REGEXP '^[0-9]{1,18}$'
        """)
    long maxSettlementSequence(@Param("dayPrefix") String dayPrefix);

    // The unique counter_key serializes first use too, without locking an absent row first.
    @Insert("""
        INSERT INTO business_no_counter (counter_key, prefix, biz_date, current_value)
        VALUES (#{key}, #{prefix}, #{date}, #{last} + 1)
        ON DUPLICATE KEY UPDATE current_value = GREATEST(current_value, #{last}) + 1
        """)
    void advanceRebalanceCounter(@Param("key") String key, @Param("prefix") String prefix,
                                 @Param("date") LocalDate date, @Param("last") long last);

    @Select("SELECT * FROM business_no_counter WHERE counter_key = #{counterKey} FOR UPDATE")
    BusinessNoCounter selectByCounterKeyForUpdate(@Param("counterKey") String counterKey);
}
