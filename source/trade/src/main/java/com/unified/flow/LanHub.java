package com.unified.flow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.*;
import javax.net.ssl.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.concurrent.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Only a paired factor installation starts this dedicated, minimal TLS listener. */
final class LanHub implements AutoCloseable {
    private final LanLink link;
    private final FlowBook book;
    private final LanLink.Config config;
    private final SSLContext context;
    private final ObjectMapper json=new ObjectMapper();
    private HttpsServer server;
    private final ExecutorService workers=new ThreadPoolExecutor(2,4,60,TimeUnit.SECONDS,new ArrayBlockingQueue<>(32),
        r->{Thread t=new Thread(r,"ua-exchange");t.setDaemon(true);return t;},new ThreadPoolExecutor.AbortPolicy());

    LanHub(LanLink link,FlowBook book,LanLink.Config config,Path file,X509Certificate cert) throws Exception {
        this.link=link; this.book=book;this.config=config;
        KeyStore keys=KeyStore.getInstance("PKCS12");
        var password=config.password().toCharArray();
        try(InputStream in=Files.newInputStream(file)){keys.load(in,password);}
        if(!cert.equals(keys.getCertificate("lan")))throw new GeneralSecurityException();
        var km=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());km.init(keys,password);
        context=SSLContext.getInstance("TLS"); context.init(km.getKeyManagers(),null,null);
    }
    void start() throws IOException {
        server=HttpsServer.create(new InetSocketAddress(config.ip(),LanLink.PORT),32);
        server.setHttpsConfigurator(new HttpsConfigurator(context));
        server.createContext("/v1/",this::handle);
        server.setExecutor(workers);server.start();
    }
    public void close(){if(server!=null)server.stop(0);workers.shutdownNow();}
    private static boolean matches(String auth,String token){
        return auth!=null&&MessageDigest.isEqual(("Bearer "+token).getBytes(UTF_8),auth.getBytes(UTF_8));
    }
    private void handle(HttpExchange ex)throws IOException {
        try(ex){
            var auth=ex.getRequestHeaders().getFirst("Authorization");
            boolean fund=matches(auth,config.fund()),trade=matches(auth,config.trade());
            if(!(fund||trade)||!LanLink.privateIp(ex.getRemoteAddress().getAddress().getHostAddress())){send(ex,403,"");return;}
            String path=ex.getRequestURI().getRawPath(),method=ex.getRequestMethod();
            try {
                if(path.equals("/v1/ping")&&method.equals("GET")){send(ex,200,"OK");return;}
                if(fund&&path.equals("/v1/progress")&&method.equals("GET")){
                    send(ex,200,json.writeValueAsString(link.progress().summaries()));return;
                }
                if(trade&&path.equals("/v1/feedback")&&method.equals("POST")){
                    byte[] input=ex.getRequestBody().readNBytes(1025);
                    if(input.length>1024){send(ex,413,"");return;}
                    link.progress().accept(new String(input,UTF_8));send(ex,200,"OK");return;
                }
                if(fund&&path.equals("/v1/research")&&method.equals("POST")){
                    byte[] bytes=ex.getRequestBody().readNBytes(65537);
                    if(bytes.length>65536){send(ex,413,"");return;}
                    var p=book.verify(FlowBook.decode(new String(bytes,UTF_8)),FlowBook.RESEARCH);
                    link.enqueue(FlowBook.RESEARCH,p,null);
                    send(ex,200,p.digest());return;
                }
                if(trade&&method.equals("GET")){
                    if(path.equals("/v1/signals")){send(ex,200,json.writeValueAsString(link.signals()));return;}
                    if(path.matches("/v1/signals/[a-f0-9]{64}")){
                        String packet=link.envelope(FlowBook.SIGNAL,path.substring(path.lastIndexOf('/')+1));
                        send(ex,packet==null?404:200,packet==null?"":packet);return;
                    }
                }
                send(ex,403,"");
            }catch(FlowBook.Invalid e){send(ex,422,"");}
            catch(RuntimeException e){send(ex,503,"");}
        }
    }
    private static void send(HttpExchange ex,int status,String text)throws IOException {
        ex.getResponseHeaders().set("Cache-Control","no-store");
        byte[] payload=text.getBytes(UTF_8);
        ex.sendResponseHeaders(status,payload.length==0?-1:payload.length);
        if(payload.length>0)ex.getResponseBody().write(payload);
    }
}
