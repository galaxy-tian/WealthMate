package com.example.advisor.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.trade.dto.RebalanceTaskQueryRequest;
import com.example.advisor.trade.dto.RebalanceTaskResponse;
import com.example.advisor.trade.entity.RebalanceTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface RebalanceTaskMapper extends BaseMapper<RebalanceTask> {

    @Select("SELECT * FROM rebalance_task WHERE id = #{id} FOR UPDATE")
    RebalanceTask selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT COUNT(*) FROM strategy WHERE id=#{id} AND status='ACTIVE'")
    int activeStrategy(Long id);

    @Select("SELECT COALESCE(MAX(revision),0) FROM trade_review_version WHERE task_id=#{id}")
    int revision(Long id);

    @Select("SELECT account_rebalance_id FROM trade_review_version WHERE task_id=#{id} ORDER BY revision DESC LIMIT 1")
    Long accountPlan(Long id);

    @Select("SELECT t.* FROM rebalance_task t JOIN trade_review_version v ON t.id=v.task_id WHERE v.account_rebalance_id=#{id}")
    RebalanceTask approvalFor(Long id);

    @Select("SELECT applicant_id FROM trade_review_version WHERE task_id=#{id} ORDER BY revision DESC LIMIT 1")
    Long applicant(Long id);

    // The caller holds the task row lock. Keep the submitted detail, not a pointer to a mutable draft.
    @org.apache.ibatis.annotations.Insert("""
            INSERT INTO trade_review_version(task_id,revision,account_rebalance_id,applicant_id,snapshot)
            SELECT t.id,#{revision},#{plan},#{actor},JSON_OBJECT('name',t.task_name,'product',t.product_id,
                'strategy',t.strategy_id,'reason',t.trigger_reason,'asset',t.total_asset,'fee',t.estimated_fee,
                'details',(SELECT JSON_ARRAYAGG(JSON_OBJECT('fundId',d.fund_id,'before',d.old_weight,
                    'after',d.new_weight,'direction',d.trade_direction,'amount',d.estimate_amount,'shares',d.estimated_share))
                    FROM rebalance_task_detail d WHERE d.task_id=t.id))
            FROM rebalance_task t WHERE t.id=#{task}
            """)
    int snapshot(@Param("task") Long task, @Param("revision") int revision,
                 @Param("plan") Long plan, @Param("actor") Long actor);

    @org.apache.ibatis.annotations.Update("UPDATE rebalance_task SET reject_reason=NULL, approved_at=NULL, approved_by=NULL WHERE id=#{id}")
    void clearReview(Long id);

    Page<RebalanceTaskResponse> selectTaskPage(Page<RebalanceTaskResponse> page,
                                               @Param("query") RebalanceTaskQueryRequest query);

    RebalanceTaskResponse selectTaskDetail(@Param("taskId") Long taskId);
}
