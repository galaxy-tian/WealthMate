package com.factor.interfaces.rest;

import com.factor.common.api.ApiResponse;
import com.factor.common.exception.BusinessException;
import com.factor.application.factor.UnifiedFactorService;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/factors")
@Profile("jpa")
public class FactorWorkspaceController {
    private final UnifiedFactorService service;
    private final JdbcTemplate db;
    public FactorWorkspaceController(UnifiedFactorService service,JdbcTemplate db) {
        this.service=service;
        this.db=db;
    }
    @PostMapping("/recompute")
    public ApiResponse<?> recompute(@RequestAttribute("actorId") long actor) {
        String batch="NAV-"+UUID.randomUUID();
        int n=db.update("""
            INSERT INTO ua_factor_run(batch_no,actor_id,nav_batch,latest_day,state)
            SELECT ?,id,(SELECT batch_no FROM ua_research_batch WHERE kind='NAV' ORDER BY id DESC LIMIT 1),
                   (SELECT MAX(nav_date) FROM ua_nav),'RUNNING'
            FROM account WHERE id=? AND enabled=1 AND user_type IN ('SYSTEM_ADMIN','RESEARCHER')
            """,batch,actor);
        if(n!=1)throw new BusinessException("仅管理员或研究员可申请重算");
        try{
            return ApiResponse.ok(service.recompute(batch));
        }catch(RuntimeException e) {
            // The outer insert and this failure receipt survive rollback of the calculation.
            String detail=e instanceof BusinessException?e.getMessage():"运算失败，净值与因子数据未改动，请查看服务日志";
            db.update("UPDATE ua_factor_run SET state='FAILED',detail=LEFT(?,300),finished_at=NOW(6) WHERE batch_no=?",detail,batch);
            throw e;
        }
    }
    @PostMapping("/{kind}/preview")
    public ApiResponse<?> preview(@PathVariable String kind,@RequestBody List<UnifiedFactorService.PreviewItem> data){
        return ApiResponse.ok(service.preview(data,kind));
    }
    @GetMapping("/workspace")
    public ApiResponse<?> catalog(@RequestAttribute("actorId") long actor){
        var factors=db.queryForList("""
            SELECT CAST(f.id AS CHAR) id,f.factor_code code,f.factor_type kind,
             IF(f.creator_id=? AND f.source_type='CUSTOM',1,0) editable,
             IF(p.factor_id IS NULL,0,1) pinned, f.version, f.status,
             (SELECT MAX(value_date) FROM ua_factor_value WHERE factor_id=f.id) asOf
            FROM ua_factor f LEFT JOIN ua_factor_pin p ON p.factor_id=f.id AND p.owner_id=?
            WHERE f.status<>'ARCHIVED' ORDER BY p.pinned_at DESC,f.id
            """,actor,actor);
        var components=db.queryForList("SELECT CAST(parent_id AS CHAR) parent,CAST(child_id AS CHAR) id,weight FROM ua_component ORDER BY parent_id,sort_no");
        var jobs=db.queryForList("""
            SELECT j.id,j.factor_code code,j.action_type action,j.value_count num,j.latest_date asOf,
                j.factor_version version,j.created_at created,u.username actor,j.batch_no batch,r.nav_batch navBatch
            FROM ua_factor_job j JOIN ua_user u ON u.id=j.actor_id LEFT JOIN ua_factor_run r ON r.batch_no=j.batch_no
            ORDER BY j.id DESC LIMIT 100
            """);
        var runs=db.queryForList("""
            SELECT r.batch_no batch,r.state,r.detail,r.latest_day asOf,r.nav_batch navBatch,
                   r.started_at started,r.finished_at finished,u.username actor
            FROM ua_factor_run r JOIN ua_user u ON u.id=r.actor_id ORDER BY r.started_at DESC LIMIT 25
            """);
        return ApiResponse.ok(Map.of("factors",factors,"components",components,"jobs",jobs,"runs",runs));
    }
    @PatchMapping({"/style/{id}/pin","/derived/{id}/pin"})
    public ApiResponse<?> pin(@RequestAttribute("actorId") long actor,@PathVariable long id,@RequestBody Map<String,Boolean> data){
        if(Boolean.TRUE.equals(data.get("pinned"))){
            db.update("""
               INSERT INTO ua_factor_pin(owner_id,factor_id)
               SELECT ?,id FROM ua_factor WHERE id=? AND status='ACTIVE' ON DUPLICATE KEY UPDATE pinned_at=CURRENT_TIMESTAMP(6)
               """,actor,id);
            if(db.queryForObject("SELECT COUNT(*) FROM ua_factor_pin WHERE owner_id=? AND factor_id=?",Integer.class,actor,id)!=1)
                throw new BusinessException("因子已停用或不存在");
        } else db.update("DELETE FROM ua_factor_pin WHERE owner_id=? AND factor_id=?",actor,id);
        return ApiResponse.ok(true);
    }
}
