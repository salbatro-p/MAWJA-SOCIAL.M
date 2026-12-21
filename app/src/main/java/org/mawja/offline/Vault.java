package org.mawja.offline;
import android.content.*;
import android.security.keystore.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** Private preferences hold ciphertext, the active code wrapped by Android Keystore,
 *  and incomplete ciphertext fragments. No plaintext transcript. */
final class Vault {
    private static final String ALIAS="mw-device-1";
    private final SharedPreferences prefs;
    private final SecretKey wrappingKey;
    private String code;
    private final List<String> frames=new ArrayList<>(),pending=new ArrayList<>();
    Vault(Context c)throws Exception{
        prefs=c.getSharedPreferences("box",Context.MODE_PRIVATE);
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(!ks.containsAlias(ALIAS)){
            KeyGenerator gen=KeyGenerator.getInstance("AES","AndroidKeyStore");
            gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
               .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setKeySize(256).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            wrappingKey=gen.generateKey();
        }else wrappingKey=(SecretKey)ks.getKey(ALIAS,null);
        String saved=prefs.getString("key",null);
        if(saved==null)change(Envelope.generate());
        else{
            byte[] b=Base64.getDecoder().decode(saved);
            Cipher box=Cipher.getInstance("AES/GCM/NoPadding");
            box.init(Cipher.DECRYPT_MODE,wrappingKey,new GCMParameterSpec(128,b,0,12));
            code=Envelope.normalize(new String(box.doFinal(b,12,b.length-12),StandardCharsets.US_ASCII));
        }
        for(String s:prefs.getString("frames","").split(" "))if(!s.isEmpty())frames.add(s);
        for(String s:prefs.getString("pending","").split(" "))if(!s.isEmpty())pending.add(s);
        purge();save();
    }
    synchronized void change(String s)throws Exception{
        String k=Envelope.normalize(s);Cipher box=Cipher.getInstance("AES/GCM/NoPadding");
        box.init(Cipher.ENCRYPT_MODE,wrappingKey);
        byte[] iv=box.getIV(),b=box.doFinal(k.getBytes(StandardCharsets.US_ASCII));
        if(iv.length!=12)throw new IllegalStateException();
        byte[] r=Arrays.copyOf(iv,iv.length+b.length);System.arraycopy(b,0,r,iv.length,b.length);
        if(!prefs.edit().putString("key",Base64.getEncoder().encodeToString(r)).commit())throw new IllegalStateException();
        code=k;
    }
    synchronized String protect(String value)throws Exception {
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,wrappingKey);c.updateAAD(Identity.bytes("profile-v2"));
        return Identity.b64(c.getIV())+"."+Identity.b64(c.doFinal(Identity.bytes(value)));
    }
    synchronized String restore(String wrapped)throws Exception {
        String[] p=wrapped.split("[.]");Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,wrappingKey,new GCMParameterSpec(128,Identity.dec(p[0])));c.updateAAD(Identity.bytes("profile-v2"));
        return Identity.str(c.doFinal(Identity.dec(p[1])));
    }
    synchronized String code(){return code;}
    private void save(){
        if(!prefs.edit().putString("frames",String.join(" ",frames)).putString("pending",String.join(" ",pending)).commit())throw new IllegalStateException();
    }
    private void purge(){
        long now=Envelope.now();
        frames.removeIf(s->!Envelope.fresh(Bridge.whole(s),now));
        pending.removeIf(s->now-Long.parseLong(s.substring(0,s.indexOf('/')))>Envelope.LIFE);
    }
    synchronized List<String> items(){purge();return new ArrayList<>(frames);}
    synchronized List<String> pieces(){
        purge();ArrayList<String> copy=new ArrayList<>();
        for(String s:pending)copy.add(s.substring(s.indexOf('/')+1));return copy;
    }
    synchronized void clear(){frames.clear();pending.clear();save();}
    synchronized void remove(String s){
        frames.remove(s);pending.removeIf(x->x.endsWith("/"+s));save();
    }
    synchronized boolean store(byte[] b){
        purge();
        if(!Envelope.valid(b)||!Envelope.fresh(b,Envelope.now()))return false;
        String token=Bridge.export(b);
        frames.remove(token);frames.add(0,token);while(frames.size()>24)frames.remove(24);
        String id=Bridge.partId(Bridge.split(b)[0]);
        pending.removeIf(s->Bridge.partId(s.substring(s.indexOf('/')+1)).equals(id));
        save();return true;
    }
    synchronized byte[] ingest(String s){
        purge();
        if(s.startsWith(Bridge.FULL)){
            byte[] b=Bridge.whole(s);if(!store(b))throw new IllegalArgumentException();return b;
        }
        String id=Bridge.partId(s);
        for(String token:frames){
            byte[] b=Bridge.whole(token);
            if(Bridge.partId(Bridge.split(b)[0]).equals(id))return b;
        }
        for(String item:pieces())if(Bridge.partId(item).equals(id)){
            if(Bridge.index(item)==Bridge.index(s))return null;
            byte[] b=Bridge.join(item,s);if(!store(b))throw new IllegalArgumentException();return b;
        }
        pending.add(0,Envelope.now()+"/"+s);while(pending.size()>24)pending.remove(24);save();
        return null;
    }
}
