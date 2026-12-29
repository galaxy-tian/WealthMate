package com.fund.research.module.portfolio.controller;

import com.fund.research.common.Result;
import com.fund.research.security.SecurityUtils;
import com.unified.flow.FlowBook;
import com.unified.flow.LanLink;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import jakarta.annotation.PreDestroy;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/handoff")
public class ResearchHandoffController {
    private final LanLink lan;
    @EventListener(ApplicationReadyEvent.class) public void openLink(){lan.start();}
    @PreDestroy public void closeLink(){lan.close();}
    private final JdbcTemplate db;
    private final FlowBook flow;
    public ResearchHandoffController(PlatformTransactionManager manager, JdbcTemplate db) { this.db=db; flow=new FlowBook(db); lan=new LanLink("fund",db,manager); }

    // The fund application maps several business roles to USER. Check the unified grant, not that alias.
    private boolean allowed(long id) {
        return Boolean.TRUE.equals(db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM ua_user u JOIN sys_user_role ur ON ur.user_id=u.id
            JOIN sys_role r ON r.id=ur.role_id WHERE u.id=? AND u.status=1 AND r.status=1
            AND r.role_code IN ('RESEARCHER','ADMIN'))
            """,Boolean.class,id));
    }
    @GetMapping("/access")
    public Result<Boolean> access() { return Result.success(allowed(SecurityUtils.requireCurrentUserId())); }

    public record Submission(FlowBook.Packet packet, String sentAt, int analyses, int received, int listed, com.unified.flow.LanProgress.Summary progress) {}
    @GetMapping("/history")
    public ResponseEntity<?> history() {
        long actor=SecurityUtils.requireCurrentUserId();
        if(!allowed(actor)) return ResponseEntity.status(403).body(Result.fail(40300,"当前账号无权访问该页面。"));
        var progress=lan.cached(actor);
        var entries=db.query("""
            SELECT h.packet,DATE_FORMAT(h.received_at,'%Y-%m-%d %H:%i:%s'),COUNT(s.digest),COUNT(s.strategy_id),
                   COUNT(CASE WHEN p.status='LISTED' THEN 1 END),h.digest
            FROM ua_handoff h LEFT JOIN ua_handoff s ON s.parent_digest=h.digest
            LEFT JOIN portfolio_product p ON p.id=s.product_id
            WHERE h.stage='RESEARCH' AND h.origin='LOCAL' AND h.received_by=?
            GROUP BY h.digest ORDER BY h.received_at DESC
            """, (r,n)->new Submission(FlowBook.decode(r.getString(1)),r.getString(2),r.getInt(3),r.getInt(4),r.getInt(5),progress.get(r.getString(6))),actor);
        return ResponseEntity.ok(Result.success(entries));
    }
    @PostMapping("/progress")
    public ResponseEntity<?> progress(){
        long actor=SecurityUtils.requireCurrentUserId();
        if(!allowed(actor))return ResponseEntity.status(403).body(Result.fail(40300,"当前账号无权访问该页面。"));
        return ResponseEntity.ok(Result.success(lan.updateProgress(actor)));
    }
    @GetMapping("/lan")
    public ResponseEntity<?> delivery(){
        long actor=SecurityUtils.requireCurrentUserId();
        if(!allowed(actor))return ResponseEntity.status(403).body(Result.fail(40300,"当前账号无权访问该页面。"));
        return ResponseEntity.ok(Result.success(lan.senderStatus(actor)));
    }
    @PostMapping("/{id}")
    public ResponseEntity<?> publish(@PathVariable("id") long id) {
        long actor=SecurityUtils.requireCurrentUserId();
        if(!allowed(actor) || db.queryForList("SELECT id FROM ua_portfolio WHERE id=? AND owner_id=?",Long.class,id,actor).isEmpty())
            return ResponseEntity.status(403).body(Result.fail(40300,"当前账号无权访问该页面。"));
        return ResponseEntity.ok(Result.success(lan.publish(()->flow.publish(id,actor),actor)));
    }
    @ExceptionHandler(FlowBook.Invalid.class)
    public ResponseEntity<?> invalid(FlowBook.Invalid e) { return ResponseEntity.badRequest().body(Result.fail(40000,e.getMessage())); }
}
