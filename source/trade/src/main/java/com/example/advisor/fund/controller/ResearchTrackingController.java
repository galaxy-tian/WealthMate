package com.example.advisor.fund.controller;

import com.example.advisor.auth.service.AuthService;
import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.exception.BusinessException;
import com.unified.flow.FlowBook;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * A row identifies a publication and one precise allocation. Neither portfolio names
 * nor mutable current holdings are used to reconstruct a historical submission.
 */
@RestController
@ConditionalOnProperty(name="advisor.unified", havingValue="true")
@RequestMapping("/api/research-activity")
public class ResearchTrackingController {
    private final AuthService auth;
    private final JdbcTemplate db;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public ResearchTrackingController(AuthService auth, JdbcTemplate db) {
        this.auth = auth;
        this.db = db;
    }

    public record Fund(String code, String name, int originalPpm, Integer adjustedPpm, String value, Integer score) {}
    public record Factor(String code, String name, int version, String direction, String asOf,
                         String start, String end, String unit) {}
    public record Reference(long id, String code, String name, String status, Integer version) {}
    public record Backtest(long id, String name, String status, String startDate, String endDate,
                           BigDecimal totalReturn, BigDecimal annualReturn, BigDecimal maxDrawdown,
                           BigDecimal volatility, BigDecimal sharpeRatio, Integer navCount,
                           String startedAt, String finishedAt) {}
    public record Step(String key, String label, String at, String actor, String opinion, String status) {}
    public record Review(Integer version,String auditNo,String status,String submittedAt,String submitter,
                         String decidedAt,String operator,String opinion) {}
    public record Tracking(String source, String signal, Long portfolioId, Long revision, String name,
                           String submittedAt, String updatedAt, String status, String statusLabel,
                           String stage, Factor factor, List<Fund> funds, Reference strategy,
                           Backtest backtest, Reference product, List<Step> steps, String auditNo, String sourceOrigin, String signalOrigin, List<Review> reviews) {}

    /*
     * Each operation below is pinned to the signal's foreign keys. Only the latest
     * listing review of that exact product version is relevant after resubmission.
     * The legacy local flow did not record an owner-independent portfolio version.
     * Never join those packets to a similarly named current simulation.
     */
    private static final String QUERY = """
        SELECT h.digest src_id, h.packet src_packet, pub.portfolio_id, pub.revision, h.origin src_origin, s.origin sig_origin,
               COALESCE(pub.published_at,h.received_at) published_at,
               COALESCE(NULLIF(owner_u.display_name,''),owner_u.username) published_by,
               s.digest sig_id, s.packet sig_packet, s.received_at allocated_at,
               COALESCE(NULLIF(allocator.display_name,''),allocator.username) allocated_by,
               s.strategy_at, COALESCE(NULLIF(creator.display_name,''),creator.username) strategy_actor,
               st.id strategy_id, st.strategy_code, st.strategy_name, st.status strategy_status, st.version strategy_version,
               s.backtest_at, COALESCE(NULLIF(tester.display_name,''),tester.username) backtest_actor,
               b.id backtest_id, b.backtest_name, b.status backtest_status, b.start_date, b.end_date, b.started_at, b.finished_at,
               r.cumulative_return, r.annual_return, r.max_drawdown, r.annual_volatility, r.sharpe_ratio, r.nav_count,
               p.id product_id, p.product_code, p.product_name, p.version product_version, p.status product_status,
               COALESCE(a.submitted_at,s.submitted_at) sent_at,
               COALESCE(NULLIF(a.submitter_name,''),NULLIF(sender.display_name,''),sender.username) sent_by,
               a.audit_no, a.status review_status, a.opinion, a.approved_at,
               COALESCE(NULLIF(a.auditor_name,''),NULLIF(reviewer.display_name,''),reviewer.username) reviewed_by,
               p.listed_time, COALESCE(NULLIF(lister.display_name,''),lister.username) listed_by,
               GREATEST(COALESCE(pub.published_at,h.received_at),
                        COALESCE(s.received_at,h.received_at),COALESCE(s.strategy_at,h.received_at),
                        COALESCE(s.backtest_at,h.received_at),COALESCE(s.submitted_at,h.received_at),
                        COALESCE(a.submitted_at,h.received_at),COALESCE(a.approved_at,h.received_at),
                        COALESCE(p.listed_time,h.received_at),
                        CASE WHEN p.status IN ('SUSPENDED','OFFLINE','TERMINATED','DRAFT')
                             THEN p.updated_at ELSE h.received_at END) last_event
        FROM ua_handoff h
        LEFT JOIN wm_publication pub ON pub.digest=h.digest
        JOIN ua_user owner_u ON owner_u.id=COALESCE(pub.publisher,h.received_by)
        LEFT JOIN ua_handoff s ON s.parent_digest=h.digest AND s.stage='SIGNAL'
        LEFT JOIN ua_user allocator ON allocator.id=s.received_by
        LEFT JOIN ua_user creator ON creator.id=s.strategy_by
        LEFT JOIN ua_user tester ON tester.id=s.backtest_by
        LEFT JOIN strategy st ON st.id=s.strategy_id
        LEFT JOIN strategy_backtest b ON b.id=s.backtest_id AND b.strategy_id=s.strategy_id
        LEFT JOIN strategy_backtest_result r ON r.backtest_id=b.id AND b.status='SUCCESS'
        LEFT JOIN portfolio_product p ON p.id=s.product_id
        LEFT JOIN product_approval a ON a.id=(
            SELECT MAX(pa.id) FROM product_approval pa
            WHERE pa.product_id=p.id AND pa.product_version=p.version AND pa.approval_type='LISTING'
        )
        LEFT JOIN ua_user sender ON sender.id=COALESCE(a.submitter_id,s.submitted_by)
        LEFT JOIN ua_user reviewer ON reviewer.id=COALESCE(a.auditor_id,a.approver_id)
        LEFT JOIN sys_operation_log opl ON opl.id=(
            SELECT MAX(l.id) FROM sys_operation_log l
            -- MySQL rounds a JDBC time to DATETIME while the log default truncates fractions.
            WHERE p.listed_time IS NOT NULL
              AND l.created_at BETWEEN DATE_SUB(p.listed_time,INTERVAL 1 SECOND)
                                   AND DATE_ADD(p.listed_time,INTERVAL 1 MINUTE)
              AND l.result='SUCCESS' AND l.request_method='POST'
              AND l.request_uri IN (
                  CONCAT('/api/portfolio-products/',p.id,'/list'),
                  CONCAT('/api/portfolio-products/',p.id,'/publish'),
                  CONCAT('/api/portfolio-products/',p.id,'/resume'))
        )
        LEFT JOIN ua_user lister ON lister.id=opl.user_id
        WHERE h.stage='RESEARCH' AND owner_u.id=?
          AND (pub.digest IS NOT NULL OR JSON_EXTRACT(h.packet,'$.body.basket.source') IS NULL)
        """;

    @GetMapping("/tracking")
    @Transactional(readOnly=true)
    public ApiResponse<List<Tracking>> tracking(
            @RequestHeader("Authorization") String token,
            @RequestParam(value="limit", required=false) Integer limit,
            @RequestParam(value="source", required=false) String source,
            @RequestParam(value="signal", required=false) String signal) {
        var user=auth.getUserInfo(token,null);
        if (!user.getRoles().contains("RESEARCHER")) throw new BusinessException(403,"请使用研究员入口");
        long owner=user.getUserId();
        if (limit!=null && limit<1) throw new BusinessException(400,"记录数应大于零");
        var args=new ArrayList<Object>();
        args.add(owner);
        String sql=QUERY;
        if (source!=null) {
            sql+=" AND h.digest=?";
            args.add(digest(source));
        }
        if (signal!=null) {
            sql+=" AND s.digest=?";
            args.add(digest(signal));
        }
        sql+=" ORDER BY last_event DESC, published_at DESC, h.digest, s.digest";
        if (limit!=null) {
            sql+=" LIMIT ?";
            args.add(limit);
        }

        Map<String,String> names=new HashMap<>();
        db.query("SELECT fund_code,fund_name FROM ua_fund", rs->{names.put(rs.getString(1),rs.getString(2));});
        var rows=db.query(sql,(rs,n)->trackingRow(rs,owner,names),args.toArray());
        // Limit approval history to products already authorized by this exact owner/signal query.
        Map<Long,List<Review>> reviews=new HashMap<>();
        for(var t:rows) if(t.product()!=null) reviews.put(t.product().id(),t.reviews());
        if(!reviews.isEmpty()){
            String marks=String.join(",",Collections.nCopies(reviews.size(),"?"));
            db.query("""
                SELECT a.*,COALESCE(NULLIF(a.submitter_name,''),su.display_name,su.username) sender,
                       COALESCE(NULLIF(a.auditor_name,''),op.display_name,op.username) actor
                FROM product_approval a
                LEFT JOIN ua_user su ON su.id=a.submitter_id
                LEFT JOIN ua_user op ON op.id=COALESCE(a.auditor_id,a.approver_id)
                WHERE a.approval_type='LISTING' AND a.product_id IN (%s) ORDER BY a.id
                """.formatted(marks), rs->{
                    reviews.get(rs.getLong("product_id")).add(new Review(rs.getObject("product_version",Integer.class),
                        rs.getString("audit_no"),rs.getString("status"),time(rs,"submitted_at"),rs.getString("sender"),
                        time(rs,"approved_at"),rs.getString("actor"),rs.getString("opinion")));
                },reviews.keySet().toArray());
        }
        return ApiResponse.ok(rows);
    }

    private String digest(String value) {
        if (!value.matches("[a-f0-9]{64}")) throw new BusinessException(400,"交接编号格式不正确");
        return value;
    }

    private static String time(ResultSet row,String field) throws SQLException {
        LocalDateTime at=row.getObject(field,LocalDateTime.class);
        return at==null ? null : TIME.format(at);
    }

    private static void verify(boolean valid) {
        if (!valid) throw new BusinessException(409,"交接快照与发布版本不一致，请核对原始提交");
    }

    private Tracking trackingRow(ResultSet row,long owner,Map<String,String> names) throws SQLException {
        String source=row.getString("src_id"), signal=row.getString("sig_id");
        Long portfolioId=row.getObject("portfolio_id",Long.class), revision=row.getObject("revision",Long.class);
        var original=FlowBook.decode(row.getString("src_packet"));
        var basket=original.body().basket();
        var ref=basket.source();
        verify(source.equals(original.digest()) && "RESEARCH".equals(original.body().stage()));
        if (ref!=null) {
            verify(ref.publisher()==owner && Objects.equals(portfolioId,ref.portfolioId()) && Objects.equals(revision,ref.revision()));
        } else {
            verify(portfolioId==null && revision==null);
        }

        Factor factor=null;
        Map<String,FlowBook.Grade> grades=new HashMap<>();
        if(signal!=null) {
            var allocation=FlowBook.decode(row.getString("sig_packet"));
            verify(signal.equals(allocation.digest()) && "SIGNAL".equals(allocation.body().stage())
                    && basket.equals(allocation.body().basket()));
            var s=allocation.body().signal();
            var f=s.factor();
            factor=new Factor(f.code(),f.name(),f.version(),s.direction(),s.asOf(),s.start(),s.end(),f.unit());
            for (var g:s.grades()) verify(grades.put(g.code(),g)==null);
            verify(grades.size()==basket.items().size());
        }
        List<Fund> funds=new ArrayList<>();
        for(var item:basket.items()) {
            var g=grades.get(item.code());
            verify(signal==null || g!=null);
            funds.add(new Fund(item.code(),names.get(item.code()),item.ppm(),g==null?null:g.ppm(),
                    g==null?null:g.value(),g==null?null:g.score()));
        }

        Reference strategy=reference(row,"strategy"), product=reference(row,"product");
        Long backtestId=row.getObject("backtest_id",Long.class);
        Backtest test=backtestId==null?null:new Backtest(backtestId,row.getString("backtest_name"),
                row.getString("backtest_status"),row.getString("start_date"),row.getString("end_date"),
                row.getBigDecimal("cumulative_return"),row.getBigDecimal("annual_return"),
                row.getBigDecimal("max_drawdown"),row.getBigDecimal("annual_volatility"),
                row.getBigDecimal("sharpe_ratio"),row.getObject("nav_count",Integer.class),
                time(row,"started_at"),time(row,"finished_at"));

        String review=row.getString("review_status");
        boolean withdrawn="CANCELLED".equals(review);
        boolean draft=product!=null && "DRAFT".equals(product.status());
        boolean rejected=!draft && "REJECTED".equals(review);
        boolean reviewed=!draft && (rejected || "APPROVED".equals(review));
        String submitted=time(row,"published_at");
        // The legacy approval table stores a single opinion. After a decision its
        // value is the reviewer's, so never attribute it to the original sender.
        List<Step> steps=List.of(
            new Step("SUBMIT","FILE".equals(row.getString("src_origin"))?"导入研究组合":"提交研究组合",submitted,row.getString("published_by"),null,"DONE"),
            step("ALLOCATE","FILE".equals(row.getString("sig_origin"))?"导入配权方案":"因子配权",signal!=null,time(row,"allocated_at"),row.getString("allocated_by"),null),
            step("STRATEGY","接收策略",strategy!=null,time(row,"strategy_at"),row.getString("strategy_actor"),null),
            step("BACKTEST","回测",test!=null,time(row,"backtest_at"),row.getString("backtest_actor"),null),
            step("REVIEW_SUBMIT","产品送审",!withdrawn&&!draft&&row.getObject("sent_at")!=null,time(row,"sent_at"),
                    row.getString("sent_by"),"PENDING".equals(review)?row.getString("opinion"):null),
            reviewed?new Step("REVIEW","产品审核",time(row,"approved_at"),row.getString("reviewed_by"),
                    row.getString("opinion"),rejected?"REJECTED":"DONE")
                    :new Step("REVIEW","产品审核",null,null,null,"PENDING"),
            step("LIST","产品上架",row.getObject("listed_time")!=null,time(row,"listed_time"),
                    row.getString("listed_by"),null)
        );
        String stage="SUBMIT";
        for(Step step:steps) if(!"PENDING".equals(step.status())) stage=step.key();

        String status=product!=null?product.status():test!=null?"BACKTESTED"
                :strategy!=null?"STRATEGY_CREATED":signal!=null?"WAIT_ACCEPT":"WAIT_ALLOCATION";
        return new Tracking(source,signal,portfolioId,revision,basket.name(),submitted,time(row,"last_event"),
                status,withdrawn&&draft?"已撤回，待重审":label(status),stage,factor,funds,strategy,test,product,steps,withdrawn?null:row.getString("audit_no"),
                row.getString("src_origin"),row.getString("sig_origin"),new ArrayList<>());
    }

    private static Reference reference(ResultSet row,String prefix) throws SQLException {
        Long id=row.getObject(prefix+"_id",Long.class);
        return id==null?null:new Reference(id,row.getString(prefix+"_code"),row.getString(prefix+"_name"),
                row.getString(prefix+"_status"),row.getObject(prefix+"_version",Integer.class));
    }

    private static Step step(String key,String label,boolean done,String at,String actor,String opinion) {
        return done?new Step(key,label,at,actor,opinion,"DONE")
                   :new Step(key,label,null,null,null,"PENDING");
    }

    private static String label(String status) {
        return switch(status) {
            case "WAIT_ALLOCATION" -> "待配权";
            case "WAIT_ACCEPT" -> "待接收";
            case "STRATEGY_CREATED" -> "策略已接收";
            case "BACKTESTED" -> "回测完成";
            case "DRAFT" -> "产品草稿";
            case "SUBMITTED" -> "待复核";
            case "UNDER_REVIEW","PENDING_APPROVAL" -> "待审核";
            case "APPROVED" -> "待上架";
            case "REJECTED" -> "已驳回";
            case "LISTED" -> "已上架";
            case "SUSPENDED" -> "暂停中";
            case "OFFLINE" -> "已下架";
            case "TERMINATED" -> "已终止";
            default -> status;
        };
    }
}
