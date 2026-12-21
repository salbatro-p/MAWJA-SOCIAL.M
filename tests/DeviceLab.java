package org.mawja.offline;
import android.app.*;
import android.os.*;
import android.util.Log;
import android.widget.TextView;
import java.util.*;
import java.net.*;
import java.util.concurrent.*;

/** Run in an isolated emulator application with the microphone disabled. No public relay. */
public class DeviceLab extends Activity {
    Voice[] v=new Voice[2];Identity[] pair=new Identity[2];Identity.Card[] c=new Identity.Card[2];
    StringBuilder out=new StringBuilder();TextView t;
    boolean stop=false;
    int joined=0;
    void log(String s){Log.i("MawjaLab",s);runOnUiThread(()->{out.append(s).append("\n");t.setText(out);});}
    void check(boolean ok){if(!ok)throw new AssertionError();}
    public void onCreate(Bundle b){
        super.onCreate(b);t=new TextView(this);setContentView(t);
        new Thread(()->{
            try{
                Vault store=new Vault(this);
                for(int i=0;i<2;i++){pair[i]=Identity.make();c[i]=pair[i].profile(i==0?"أنس":"ريم",i==0?"anas":"rim",i,0);}
                Book first=new Book(this,store);first.identity=pair[0];first.me=c[0];
                Book.User u=new Book.User(c[1]);u.line(false,"سلام",Envelope.now());first.set(u,Book.FRIEND);
                Book reload=new Book(this,new Vault(this));
                check(reload.me.id.equals(c[0].id)&&reload.users.get(c[1].id).lines.getJSONObject(0).getString("msg").equals("سلام"));
                log("PASS profile and chat encrypted storage reload");
                String packet=pair[0].send(c[0],c[1],Identity.TEXT,"سلام",Envelope.now());
                InetAddress local=Lan.addresses().get(0);
                CountDownLatch latch=new CountDownLatch(1);
                Beacon bcn=new Beacon(c[1],new Beacon.Listener(){
                    public void arrived(String p,InetAddress a){
                        try{if(pair[1].read(c[1],p,Envelope.now()).body.equals("سلام"))latch.countDown();}catch(Exception e){log("FAIL "+e);}
                    }
                    public void discovered(Identity.Card u,InetAddress a){}
                    public void failure(){log("FAIL listener");}
                });
                bcn.run();Thread.sleep(800);Beacon.send(packet,local);check(latch.await(4,TimeUnit.SECONDS));bcn.close();
                log("PASS signed identity, encrypted social message over private TCP on one emulator");
                runOnUiThread(this::calls);
            }catch(Throwable e){log("FAIL "+e);Log.e("MawjaLab","device",e);}
        }).start();
    }
    void calls(){
        try{
            for(int i=0;i<2;i++){
                final int n=i;v[i]=new Voice(new Voice.Callback(){
                    public void description(boolean offer,String sdp){
                        try{
                            int k=1-n;
                            String payload=pair[n].send(c[n],c[k],offer?Identity.OFFER:Identity.ANSWER,"0123456789abcdef|"+sdp,Envelope.now());
                            String parsed=pair[k].read(c[k],payload,Envelope.now()).body.substring(17);
                            check(sdp.equals(parsed));log("PASS "+(offer?"offer":"answer")+" encrypted signaling "+payload.length()+" bytes");
                            if(offer)v[k].begin(getApplicationContext(),false,parsed);else v[k].accept(parsed,false);
                        }catch(Throwable e){log("FAIL signal "+e);Log.e("MawjaLab","rtc",e);}
                    }
                    public void state(String msg){log("STATE "+msg);}
                    public void connected(){
                        if((joined&(1<<n))==0){joined|=(1<<n);log("Peer "+n+" CONNECTED");}
                        if(joined==3&&!stop){stop=true;log("PASS both WebRTC audio peers connected (emulator only)");
                            new Handler(Looper.getMainLooper()).postDelayed(()->{for(Voice x:v){x.mute(true);x.close();}log("PASS mute and dispose");},2000);}
                    }
                    public void fail(){log("FAIL Peer "+n);}
                });
            }
            v[0].begin(getApplicationContext(),false,null);
        }catch(Throwable e){log("FAIL "+e);Log.e("MawjaLab","startup",e);}
    }
}
