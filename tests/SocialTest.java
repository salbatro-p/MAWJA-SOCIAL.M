package org.mawja.offline;
import java.util.*;
import java.io.*;
import org.json.JSONObject;
public final class SocialTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    interface Test{void run()throws Exception;}
    static void rejected(Test t){try{t.run();throw new AssertionError();}catch(Exception expected){}}
    // In-memory model of the subset of the ntfy JSON API used by the application.
    static final class Local implements Relay.Endpoint {
        Map<String,String> store=new HashMap<>();
        public String request(String path,String content)throws Exception{
            if(content==null)return store.getOrDefault(path.split("/")[0],"");
            String json=new JSONObject().put("topic",path).put("message",content).put("event","message").toString();
            store.put(path,store.getOrDefault(path,"")+json+"\n");return json;
        }
    }
    public static void main(String[] args)throws Exception{
        long now=Envelope.now();
        Identity alice=Identity.make(),bob=Identity.make(),other=Identity.make();
        Identity.Card a=alice.profile("أنس","anas",1,now),b=bob.profile("مريم","maryam",3,now);
        check(a.matches("@Anas")&&a.matches("انس")&&b.matches("مري"));
        check(!a.id.equals(b.id)&&!a.available(now+43201));
        rejected(()->new Identity.Card(a.token.replace(".anas.",".ahmed.")));
        rejected(()->alice.profile("test","bad/#",2,now));
        rejected(()->alice.profile("test","test",6,now));
        check(a.id.equals(Identity.load(alice.save()).profile("Anas","anas",4,0).id));
        System.out.println("PASS registration, device key reload, Arabic normalization, signature, expiry, invalid profile rejection");
        String code=Envelope.generate();
        byte[] saved=Recovery.pack(alice.save(),code);
        check(Identity.load(Recovery.open(saved,code)).profile("Anas","anas",4,0).id.equals(a.id));
        rejected(()->Recovery.open(saved,Envelope.generate()));
        saved[47]=(byte)(saved[47]=='A'?'B':'A');rejected(()->Recovery.open(saved,code));
        System.out.println("PASS identity recovery, wrong recovery key and tampered archive rejection");
        Relay r=new Relay(new Local());r.announce(a);r.announce(a);r.announce(b);
        r.announce(other.profile("Maryam","maryam",0,now));r.announce(other.profile("stale","maryam",2,now-45000));
        check(r.find("maryam").size()==2&&r.find("anas").size()==1&&r.find("absent").isEmpty());
        System.out.println("PASS emulated temporary directory, duplicate names separated by key, deduplication, stale filtering");
        String request=alice.send(a,b,Identity.ASK,"",now);r.deliver(b,request);
        Identity.Letter msg=bob.read(b,r.collect(b,0).get(0),now);check(msg.kind==Identity.ASK&&msg.from.id.equals(a.id));
        r.deliver(a,bob.send(b,a,Identity.ALLOW,"",now));check(alice.read(a,r.collect(a,0).get(0),now).kind==Identity.ALLOW);
        String payload="موجة | مرحباً من سكاريا 🌊";
        String packet=alice.send(a,b,Identity.TEXT,payload,now);check(!packet.contains(payload));
        check(bob.read(b,packet,now).body.equals(payload));check(!packet.equals(alice.send(a,b,Identity.TEXT,payload,now)));
        rejected(()->other.read(other.profile("Eve","eve",0,now),packet,now));
        rejected(()->bob.read(b,packet.substring(0,packet.length()-5)+"abc",now));
        rejected(()->bob.read(b,packet,now+43210));
        rejected(()->bob.read(b,packet.replace(a.token,b.token),now));
        System.out.println("PASS encrypted invitation, approval, message round trip, nonce variation, wrong recipient, tampering and stale rejection");
        for(int i=0;i<64;i++){
            String s=Identity.b64(Identity.random(1100));
            String p=alice.send(a,b,Identity.OFFER,s,now);
            check(p.length()<4000&&bob.read(b,p,now).body.equals(s));
        }
        System.out.println("PASS 64 simulated signaling payloads under transport cap. No public messages sent.");
    }
}
