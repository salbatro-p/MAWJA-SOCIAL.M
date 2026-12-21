package org.mawja.offline;

import java.io.*;
import java.net.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** Bounded ntfy HTTPS operations. No background service, redirects or credentials. */
final class Relay {
    interface Endpoint {String request(String path,String body)throws Exception;}
    static final class PublicEndpoint implements Endpoint {
        public String request(String path,String body)throws Exception{
            if(!path.matches("mw2[di]_[0-9a-f]{40,48}(/json[?]poll=1&since=[0-9]+)?"))throw new IOException();
            HttpsURLConnection c=(HttpsURLConnection)new URL("https://ntfy.sh/"+path).openConnection();
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(7000);c.setReadTimeout(10000);c.setUseCaches(false);
            c.setRequestProperty("User-Agent","Mawja-Android/2.0");
            try{
                if(body!=null){
                    byte[] b=Identity.bytes(body);if(b.length>4000)throw new IOException();
                    c.setRequestMethod("POST");c.setDoOutput(true);c.setFixedLengthStreamingMode(b.length);
                    c.setRequestProperty("Content-Type","text/plain; charset=utf-8");
                    try(OutputStream out=c.getOutputStream()){out.write(b);}
                }
                int status=c.getResponseCode();if(status!=200)throw new IOException(status==429?"limit":"http "+status);
                try(InputStream in=c.getInputStream()){
                    ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
                    while((n=in.read(buf))!=-1){if(out.size()+n>1200000)throw new IOException("limit");out.write(buf,0,n);}
                    return Identity.str(out.toByteArray());
                }
            }finally{c.disconnect();}
        }
    }
    final Endpoint endpoint;
    Relay(Endpoint e){endpoint=e;}
    private void post(String topic,String body)throws Exception{
        JSONObject response=new JSONObject(endpoint.request(topic,body));
        if(!response.optString("topic").equals(topic)||!"message".equals(response.optString("event"))||!response.optString("message").equals(body))throw new IOException();
    }
    private List<String> fetch(String topic,long since)throws Exception{
        String response=endpoint.request(topic+"/json?poll=1&since="+Math.max(1,since),null);
        List<String> out=new ArrayList<>();
        for(String s:response.split("\n")){
            if(s.length()==0||s.length()>6200)continue;
            JSONObject j=new JSONObject(s);
            if(topic.equals(j.optString("topic"))&&"message".equals(j.optString("event")))out.add(j.optString("message"));
        }
        return out;
    }
    void announce(Identity.Card c)throws Exception{post(Identity.dir(c.user),c.token);}
    List<Identity.Card> find(String handle)throws Exception{
        if(!Identity.validHandle(handle))throw new IOException();
        long now=Envelope.now();LinkedHashMap<String,Identity.Card> result=new LinkedHashMap<>();
        for(String token:fetch(Identity.dir(handle),now-Identity.WINDOW)){
            try{Identity.Card c=new Identity.Card(token);
                if(c.available(now)&&c.user.equals(handle))result.put(c.id,c);
            }catch(Exception ignored){}
        }
        return new ArrayList<>(result.values());
    }
    void deliver(Identity.Card c,String packet)throws Exception{post(Identity.inbox(c.id),packet);}
    List<String> collect(Identity.Card me,long since)throws Exception{return fetch(Identity.inbox(me.id),since);}
}
