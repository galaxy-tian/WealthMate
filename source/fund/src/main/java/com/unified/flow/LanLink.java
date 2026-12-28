package com.unified.flow;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.net.ssl.*;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.security.*;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;

import static com.unified.flow.FlowBook.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Durable local mailboxes. No business service, session, or database listener is exposed to peers. */
public final class LanLink implements AutoCloseable {
    private static final ObjectMapper JSON=new ObjectMapper();
    private static final String OUTBOX="OUTBOX";
    static final int PORT=19443;
    record Config(String role, boolean disabled, String ip, String certificate, String token,
                  String store, String password, String fund, String trade) {}
    public record Status(String mode,String message,int received,int waiting,String latest) {}
    private record Mail(String digest,String packet) {}
    private final String role;
    private final JdbcTemplate db;
    private final FlowBook book;
    private final TransactionTemplate tx;
    private Config config;
    private String channel;
    private HttpClient client;
    private LanHub hub;
    private LanProgress progress;
    private ScheduledExecutorService retries;
    private boolean broken;
    private volatile String lastProblem="";

    public LanLink(String role, JdbcTemplate db, PlatformTransactionManager manager) {
        this.role=role; this.db=db; book=new FlowBook(db); tx=new TransactionTemplate(manager);
        String path=System.getenv("ADVISOR_LAN_FILE");
        if(path==null||path.isBlank())return;
        try {
            Path file=Path.of(path);
            if(Files.notExists(file))return;
            Config c=JSON.readValue(Files.readAllBytes(file),Config.class);
            if(c.disabled)return;
            if(!role.equals(c.role)||!privateIp(c.ip))throw new IOException();
            byte[] der=Base64.getDecoder().decode(c.certificate);
            X509Certificate cert=(X509Certificate)CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(der));
            cert.checkValidity();
            channel=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(der));
            if(role.equals("factor")){
                if(!key(c.fund)||!key(c.trade)||c.fund.equals(c.trade)||!c.store.matches("hub-[a-zA-Z0-9_-]+\\.p12"))throw new IOException();
                hub=new LanHub(this,book,c,file.resolveSibling(c.store),cert);
            }else{
                if(!key(c.token))throw new IOException();
                KeyStore trust=KeyStore.getInstance("PKCS12"); trust.load(null,null); trust.setCertificateEntry("hub",cert);
                TrustManagerFactory tm=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()); tm.init(trust);
                SSLContext ctx=SSLContext.getInstance("TLS"); ctx.init(null,tm.getTrustManagers(),null);
                client=HttpClient.newBuilder().sslContext(ctx).proxy(HttpClient.Builder.NO_PROXY)
                        .connectTimeout(Duration.ofSeconds(2)).followRedirects(HttpClient.Redirect.NEVER)
                        .version(HttpClient.Version.HTTP_1_1).build();
            }
            progress=new LanProgress(db,tx,channel);
            config=c;
        } catch(Exception e) { broken=true; }
    }
    private static boolean key(String s){return s!=null&&s.matches("[a-zA-Z0-9_-]{32}");}
    static boolean privateIp(String ip) throws IOException {
        if(ip==null||!ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))return false;
        InetAddress address=InetAddress.getByName(ip);
        return ip.equals(address.getHostAddress())&&(address.isSiteLocalAddress()||ip.equals("127.0.0.1"));
    }
    public void start(){
        if(config==null)return;
        if(hub!=null){
            try {hub.start();} catch(IOException e){broken=true;}
        }else{
            retries=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"ua-delivery");t.setDaemon(true);return t;});
            retries.scheduleWithFixedDelay(()->{
                try {
                    if(role.equals("trade"))sendFeedback(); else dispatch(null);
                }catch(RuntimeException e){lastProblem="本地待发队列暂不可用";}
            },4,role.equals("trade")?5:12,TimeUnit.SECONDS);
        }
    }
    public void close(){if(retries!=null)retries.shutdownNow();if(hub!=null)hub.close();}
    private Status state(int count,int pending,String latest,String message) {
        if(broken)return new Status("ERROR","局域网设置或监听异常，请检查地址、证书和端口，修复后重启并重新提交。本机记录保留。",0,0,null);
        if(config==null)return new Status("LOCAL","独立模式：本机可继续工作；跨电脑请运行 setup-lan.cmd 配对，或使用文件交接。",0,0,null);
        return new Status("LAN",message,count,pending,latest);
    }
    LanProgress progress(){return progress;}
    public Map<String,LanProgress.Feedback> feedback(){return progress==null?Map.of():progress.feedback();}
    public Map<String,LanProgress.Summary> cached(long owner){return progress==null?Map.of():progress.cached(owner);}
    public Status status(long owner){
        if(role.equals("factor")){
            if(config==null||broken)return state(0,0,null,"");
            return state(0,0,null,"局域网交接中心已启动，监听 "+config.ip+":"+PORT+"。基金组提交后请刷新接收。");
        }
        return senderStatus(owner);
    }
    public synchronized Status updateProgress(long owner){
        if(config==null)return state(0,0,null,"");
        try{progress.cache(owner,JSON.readValue(request("progress",null),LanProgress.Summary[].class));}
        catch(Exception e){return new Status("OFFLINE","暂时无法同步进度。下表仅显示本机记录及最近一次收到的状态，请检查交接中心或重新配对。",0,0,null);}
        return senderStatus(owner);
    }
    private synchronized void sendFeedback(){
        lastProblem="";
        for(var change:progress.changes()){
            try{
                if(!"OK".equals(request("feedback",encode(change))))throw new IOException();
                progress.acknowledge(change);
            }catch(Invalid e){lastProblem="交接中心未接受进度，请核对配对及版本";continue;}
            catch(Exception e){lastProblem="交易进度等待回传，系统将自动重试";return;}
        }
    }
    public Status senderStatus(long owner){
        if(config==null)return state(0,0,null,"");
        int pending=db.queryForObject("SELECT COUNT(*) FROM ua_lan_transfer WHERE channel=? AND kind='OUTBOX' AND owner_id=? AND delivered_at IS NULL",Integer.class,channel,owner);
        if(pending==0){
            try {if(!"OK".equals(request("ping",null)))throw new IOException();}
            catch(Exception e){return new Status("OFFLINE","交接中心暂不可用，当前无待发组合。本机可继续使用。",0,0,null);}
            return state(0,0,null,"已连接因子组，当前无待发组合。请在「研究组合分析」刷新接收。");
        }
        return
            new Status("OFFLINE","本机已保存，仍有 "+pending+" 份待发。"+lastProblem+"；保持本组运行，系统会自动重试。",0,pending,null);
    }
    // The local business record and its outbox commit together. Never wait on the network inside a transaction.
    public Packet publish(Supplier<Packet> action,long actor){
        Packet p=tx.execute(s->{Packet submitted=action.get();
            if(config!=null)enqueue(OUTBOX,submitted,actor);
            return submitted;
        });
        if(config!=null)dispatch(p.digest());
        return p;
    }
    public void offer(Packet p,long actor){if(config!=null)enqueue(SIGNAL,p,actor);}
    void enqueue(String kind,Packet p,Long owner){
        db.update("""
            INSERT INTO ua_lan_transfer(channel,kind,digest,packet,owner_id) VALUES(?,?,?,?,?)
            ON DUPLICATE KEY UPDATE digest=digest
            """,channel,kind,p.digest(),FlowBook.encode(p),owner);
    }
    private void dispatch(String target){
        List<Mail> queue=db.query("""
            SELECT digest,packet FROM ua_lan_transfer WHERE channel=? AND kind='OUTBOX' AND delivered_at IS NULL
            AND (? IS NULL OR digest=?) ORDER BY queued_at,seq LIMIT 12
            """,(r,n)->new Mail(r.getString(1),r.getString(2)),channel,target,target);
        for(Mail mail:queue){
            try {
                if(!mail.digest.equals(request("research",mail.packet)))throw new IOException();
                db.update("UPDATE ua_lan_transfer SET delivered_at=NOW(6) WHERE channel=? AND kind='OUTBOX' AND digest=? AND delivered_at IS NULL",channel,mail.digest);
                lastProblem="";
            } catch(Invalid bad){
                lastProblem=bad.getMessage();
                db.update("UPDATE ua_lan_transfer SET queued_at=NOW(6) WHERE channel=? AND kind='OUTBOX' AND digest=? AND delivered_at IS NULL",channel,mail.digest);
            }
            catch(Exception e){lastProblem="暂未连通因子组，请检查交接点或重新配对";break;}
        }
    }
    private String request(String path,String payload) throws IOException,InterruptedException {
        var b=HttpRequest.newBuilder(URI.create("https://"+config.ip+":"+PORT+"/v1/"+path)).timeout(Duration.ofSeconds(4))
                .header("Authorization","Bearer "+config.token);
        if(payload!=null)b.header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(payload,UTF_8));
        var result=client.send(b.build(),HttpResponse.BodyHandlers.ofString(UTF_8));
        if(result.statusCode()==422)throw new Invalid("交接中心校验不通过，请核对两端版本、数据与成分");
        if(result.statusCode()==403)throw new Invalid("配对已失效，请重新配对");
        if(result.statusCode()!=200)throw new IOException();
        return result.body();
    }
    List<String> signals(){
        return db.queryForList("SELECT digest FROM ua_lan_transfer WHERE channel=? AND kind='SIGNAL' ORDER BY seq DESC",String.class,channel);
    }
    String envelope(String kind,String id){
        var packets=db.queryForList("SELECT packet FROM ua_lan_transfer WHERE channel=? AND kind=? AND digest=?",String.class,channel,kind,id);
        return packets.isEmpty()?null:packets.get(0);
    }
    private List<String> pending(String stage) throws IOException,InterruptedException {
        if(stage.equals(RESEARCH))return db.queryForList("""
                SELECT m.digest FROM ua_lan_transfer m LEFT JOIN ua_handoff h ON h.digest=m.digest
                WHERE m.channel=? AND m.kind='RESEARCH' AND h.digest IS NULL ORDER BY m.seq DESC
                """,String.class,channel);
        var remote=JSON.readValue(request("signals",null),String[].class);
        var known=new HashSet<>(db.queryForList("SELECT digest FROM ua_lan_receipt WHERE channel=?",String.class,channel));
        List<String> todo=new ArrayList<>();
        for(String id:remote){if(!id.matches("[0-9a-f]{64}"))throw new IOException(); if(known.add(id))todo.add(id);}
        return todo;
    }
    // Called only from authenticated local POSTs. Import under that local actor, not a remote identity.
    public synchronized Status refresh(long actor){
        if(config==null||broken)return state(0,0,null,"");
        String stage=role.equals("factor")?RESEARCH:SIGNAL;
        int count=0,total=0; String latest=null,issue=null;
        try{
            List<String> todo=pending(stage); total=todo.size();
            long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(7);
            for(String id:todo){
                if(System.nanoTime()>deadline)break;
                String body=stage.equals(RESEARCH)?envelope(stage,id):request("signals/"+id,null);
                try{
                    Packet p=FlowBook.decode(body);
                    check(p!=null&&id.equals(p.digest()),"交接版本不符");
                    tx.executeWithoutResult(s->{
                        book.receiveLan(p,stage,actor);
                        if(stage.equals(SIGNAL))progress.register(id);
                    });
                    if(latest==null)latest=id;
                    count++;
                }catch(Invalid e){issue="版本 "+id.substring(0,8)+"："+e.getMessage();}
            }
        }catch(Invalid e){issue=e.getMessage();}
        catch(Exception e){issue="同步未完成，请检查因子组服务、局域网配对和本机数据库";}
        int remaining=total-count;
        String where=role.equals("factor")?"交接中心 "+config.ip+":"+PORT:"已连接因子组";
        String info=where+"，本次接收 "+count+" 份"+(remaining>0?"，剩余 "+remaining+" 份，请再次刷新":"")+"。";
        if(issue!=null)return new Status("OFFLINE","已接收 "+count+" 份。"+issue+"。保留已入库记录，请处理后刷新。",count,remaining,latest);
        if(role.equals("trade")){
            // A manual refresh must immediately publish the newest committed local progress.
            sendFeedback();
            if(!lastProblem.isEmpty())info+=lastProblem+"。";
        }
        return state(count,remaining,latest,info);
    }
}
