package org.mawja.offline;
import android.content.*;
import java.util.*;
import org.json.*;

/** One device identity. Contacts are indexed by public-key fingerprint. */
final class Book {
    static final int NONE=0,SENT=1,REQUEST=2,FRIEND=3,BLOCKED=4;
    static final class User {
        Identity.Card card;
        int state,unread;
        long touched;
        JSONArray lines=new JSONArray();
        User(Identity.Card c){card=c;}
        void line(boolean mine,String text,long at){
            try{
                lines.put(new JSONObject().put("mine",mine).put("msg",text).put("at",at));
                while(lines.length()>80)lines.remove(0);touched=at;
            }catch(Exception e){throw new IllegalStateException(e);}
        }
    }
    final SharedPreferences prefs;
    final Vault vault;
    final Map<String,User> users=new LinkedHashMap<>();
    final Set<String> seen=new LinkedHashSet<>();
    Identity identity;
    Identity.Card me;
    boolean network,local,renew;
    long cursor;
    Book(Context ctx,Vault v)throws Exception{
        vault=v;prefs=ctx.getSharedPreferences("social-v2",Context.MODE_PRIVATE);
        if(!prefs.contains("encrypted"))return;
        JSONObject obj=new JSONObject(v.restore(prefs.getString("encrypted","")));
        identity=Identity.load(obj.getString("pair"));me=new Identity.Card(obj.getString("me"));
        network=obj.optBoolean("online");renew=obj.optBoolean("renew");local=obj.optBoolean("local");cursor=obj.optLong("cursor");
        JSONArray saved=obj.getJSONArray("contacts");
        for(int i=0;i<saved.length();i++){
            JSONObject j=saved.getJSONObject(i);User u=new User(new Identity.Card(j.getString("card")));
            u.state=j.getInt("status");u.unread=j.optInt("unread");u.touched=j.optLong("touched");u.lines=j.getJSONArray("chat");users.put(u.card.id,u);
        }
        JSONArray ids=obj.getJSONArray("seen");for(int i=0;i<ids.length();i++)seen.add(ids.getString(i));
    }
    void save(){
        if(me==null)return;
        try{
            JSONObject o=new JSONObject().put("pair",identity.save()).put("me",me.token).put("online",network).put("renew",renew).put("local",local).put("cursor",cursor);
            JSONArray saved=new JSONArray();
            for(User u:users.values())saved.put(new JSONObject().put("card",u.card.token).put("status",u.state).put("unread",u.unread).put("touched",u.touched).put("chat",u.lines));
            o.put("contacts",saved).put("seen",new JSONArray(seen));
            prefs.edit().putString("encrypted",vault.protect(o.toString())).apply();
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    User get(Identity.Card c){
        User u=users.get(c.id);
        if(u==null)return new User(c);
        return u;
    }
    void set(User u,int state){u.state=state;u.touched=Envelope.now();users.put(u.card.id,u);save();}
    int unread(){int n=0;for(User u:users.values())n+=u.state==REQUEST?1:u.unread;return n;}
    boolean remember(String s){
        if(!seen.add(s))return false;
        while(seen.size()>1024)seen.remove(seen.iterator().next());return true;
    }
}
