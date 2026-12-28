package com.factor.interfaces.rest;

import com.factor.common.api.ApiResponse;
import com.unified.flow.FlowBook;
import com.unified.flow.LanLink;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import static com.unified.flow.FlowBook.*;

@RestController
@RequestMapping("/api/handoff")
public class FactorHandoffController {
    private final LanLink lan;
    @EventListener(ApplicationReadyEvent.class) public void openLink(){lan.start();}
    @PreDestroy public void closeLink(){lan.close();}
    private final FlowBook book;
    public FactorHandoffController(PlatformTransactionManager manager, JdbcTemplate db) { book=new FlowBook(db); lan=new LanLink("factor",db,manager); }
    public record Selection(String source, String factor, String direction, String date, String preview) {}

    @PostMapping("/sync")
    public ApiResponse<?> sync(HttpServletRequest session){return ApiResponse.ok(lan.refresh(actor(session)));}
    @GetMapping
    public ApiResponse<?> inbox(HttpServletRequest session) {
        Long owner = "1".equals(session.getParameter("mine")) ? actor(session) : null;
        return ApiResponse.ok(Map.of("research",book.inbox(RESEARCH,owner),"signals",book.inbox(SIGNAL,owner),
                "funds",book.universe(),"factors",book.factors(),"feedback",lan.feedback(),
                "lan",lan.status(actor(session))));
    }
    @PostMapping("/import") @Transactional
    public ApiResponse<?> receive(@RequestBody Upload upload, HttpServletRequest session) {
        return ApiResponse.ok(book.receive(upload,RESEARCH,actor(session)));
    }
    @PostMapping("/preview") @Transactional(readOnly=true)
    public ApiResponse<?> preview(@RequestBody Selection s) { return ApiResponse.ok(analyze(s)); }

    @PostMapping("/submit") @Transactional
    public ApiResponse<?> submit(@RequestBody Selection s,HttpServletRequest session) {
        Packet p=analyze(s);
        check(p.digest().equals(s.preview()),"因子或组合已变化，请重新预览");
        long user=actor(session);
        Packet saved=book.submit(p,user);
        lan.offer(saved,user);
        return ApiResponse.ok(saved);
    }
    private Packet analyze(Selection s) {
        return book.analyze(book.read(s.source(),RESEARCH,false).body().basket(),s.factor(),s.direction(),s.date());
    }
    private long actor(HttpServletRequest session) { Object id=session.getAttribute("actorId");
        if(id==null && session.getSession(false)!=null) id=session.getSession(false).getAttribute("actorId");
        if(id==null)throw new IllegalStateException("请先登录");
        return Long.parseLong(id.toString()); }
}
