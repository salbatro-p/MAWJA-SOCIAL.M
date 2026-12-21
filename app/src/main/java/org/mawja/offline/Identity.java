package org.mawja.offline;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.*;
import java.security.interfaces.ECPublicKey;
import java.text.Normalizer;
import java.util.*;
import java.util.zip.*;
import javax.crypto.*;
import javax.crypto.spec.*;

/** A handle can collide. Trust is pinned to both public keys, never to the label. */
final class Identity {
    static final SecureRandom R=new SecureRandom();
    static final long WINDOW=43200;
    static final int ASK=1,ALLOW=2,TEXT=3,OFFER=4,ANSWER=5,END=6;
    static byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
    static String str(byte[] b){return new String(b,StandardCharsets.UTF_8);}
    static String b64(byte[] b){return Base64.getUrlEncoder().withoutPadding().encodeToString(b);}
    static byte[] dec(String s){return Base64.getUrlDecoder().decode(s);}
    static byte[] hash(byte[] b){
        try{return MessageDigest.getInstance("SHA-256").digest(b);}catch(Exception e){throw new IllegalStateException(e);}
    }
    static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte a:b)s.append(String.format(Locale.ROOT,"%02x",a&255));return s.toString();}
    static String hx(String s){return hex(hash(bytes(s)));}
    static String dir(String handle){return "mw2d_"+hx("mawja.directory."+handle).substring(0,40);}
    static String inbox(String id){return "mw2i_"+hx("mawja.inbox."+id).substring(0,48);}
    static byte[] random(int n){byte[] a=new byte[n];R.nextBytes(a);return a;}
    static String handle(String s){return s.trim().toLowerCase(Locale.ROOT).replaceFirst("^@","");}
    static boolean validName(String n){return n.matches("[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N} ._-]{0,28}") && n.equals(n.trim());}
    static boolean validHandle(String h){return h.matches("[a-z][a-z0-9_]{2,19}");}
    static String norm(String s){
        return Normalizer.normalize(handle(s),Normalizer.Form.NFKD).replaceAll("[\\p{M}ـ]","").replace('ى','ي').replace('ة','ه');
    }
    static final class Card {
        final String token,id,name,user;
        final PublicKey verify,agreement;
        final int icon;
        final long published;
        Card(String t)throws Exception {
            if(t==null||t.length()>760)throw new IOException();
            String[] p=t.split("\\.",-1);
            if(p.length!=8||!p[0].equals("MWC2"))throw new IOException();
            name=str(dec(p[1]));user=p[2];icon=Integer.parseInt(p[3]);published=Long.parseLong(p[4]);
            if(!validName(name)||!validHandle(user)||icon<0||icon>5||published<0||published>Envelope.now()+300)throw new IOException();
            KeyFactory k=KeyFactory.getInstance("EC");
            verify=k.generatePublic(new X509EncodedKeySpec(dec(p[5])));
            agreement=k.generatePublic(new X509EncodedKeySpec(dec(p[6])));
            if(((ECPublicKey)verify).getParams().getCurve().getField().getFieldSize()!=256||
                ((ECPublicKey)agreement).getParams().getCurve().getField().getFieldSize()!=256||
                !p[5].equals(b64(verify.getEncoded()))||!p[6].equals(b64(agreement.getEncoded())))throw new IOException();
            Signature s=Signature.getInstance("SHA256withECDSA");s.initVerify(verify);
            s.update(bytes(t.substring(0,t.lastIndexOf('.'))));
            if(!s.verify(dec(p[7])))throw new SignatureException();
            id=hx(p[5]+"."+p[6]);token=t;
        }
        String shortId(){return id.substring(0,10).toUpperCase(Locale.ROOT);}
        boolean available(long now){return published>0 && published+WINDOW>now && published<=now+300;}
        boolean matches(String q){String n=norm(q);return norm(name).contains(n)||user.contains(n)||(!n.isEmpty()&&id.startsWith(n));}
    }
    static final class Letter {
        final Card from; final int kind; final long at; final String body,serial;
        Letter(Card c,int k,long time,String message,String nonce){from=c;kind=k;at=time;body=message;serial=nonce;}
    }
    final KeyPair sign,agree;
    Identity(KeyPair a,KeyPair b){sign=a;agree=b;}
    static Identity make()throws Exception {
        KeyPairGenerator gen=KeyPairGenerator.getInstance("EC");gen.initialize(new ECGenParameterSpec("secp256r1"));
        return new Identity(gen.generateKeyPair(),gen.generateKeyPair());
    }
    String save(){return b64(sign.getPrivate().getEncoded())+"."+b64(sign.getPublic().getEncoded())+"."+b64(agree.getPrivate().getEncoded())+"."+b64(agree.getPublic().getEncoded());}
    static Identity load(String v)throws Exception{
        String[] p=v.split("\\.");KeyFactory k=KeyFactory.getInstance("EC");
        KeyPair[] a=new KeyPair[2];
        for(int i=0;i<2;i++)a[i]=new KeyPair(k.generatePublic(new X509EncodedKeySpec(dec(p[2*i+1]))),k.generatePrivate(new PKCS8EncodedKeySpec(dec(p[2*i]))));
        return new Identity(a[0],a[1]);
    }
    Card profile(String name,String user,int icon,long now)throws Exception {
        String t="MWC2."+b64(bytes(name))+"."+user+"."+icon+"."+now+"."+b64(sign.getPublic().getEncoded())+"."+b64(agree.getPublic().getEncoded());
        Signature s=Signature.getInstance("SHA256withECDSA");s.initSign(sign.getPrivate());s.update(bytes(t));
        return new Card(t+"."+b64(s.sign()));
    }
    // HKDF-SHA256, one 32-byte output block, separate direction for each pair.
    SecretKey key(Card peer,String from,String to)throws Exception {
        KeyAgreement ka=KeyAgreement.getInstance("ECDH");ka.init(agree.getPrivate());ka.doPhase(peer.agreement,true);
        Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(hash(bytes("mawja-v2-dm")),"HmacSHA256"));
        byte[] prk=mac.doFinal(ka.generateSecret());mac.init(new SecretKeySpec(prk,"HmacSHA256"));
        mac.update(bytes("chat/"+from+"/"+to));return new SecretKeySpec(mac.doFinal(new byte[]{1}),"AES");
    }
    String send(Card me,Card to,int kind,String body,long now)throws Exception{
        if(to.id.equals(me.id)||kind<ASK||kind>END||bytes(body).length>12000)throw new IOException();
        byte[] nonce=random(12);
        String prefix="MWD2~"+me.token+"~"+now+"~"+b64(nonce)+"~";
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,key(to,me.id,to.id),new GCMParameterSpec(128,nonce));c.updateAAD(bytes(prefix+to.id));
        ByteArrayOutputStream z=new ByteArrayOutputStream();
        try(DeflaterOutputStream out=new DeflaterOutputStream(z)){out.write(kind);out.write(bytes(body));}
        String packet=prefix+b64(c.doFinal(z.toByteArray()));
        if(packet.length()>3990)throw new IOException("size");
        return packet;
    }
    Letter read(Card me,String packet,long now)throws Exception{
        if(packet==null||packet.length()>3990)throw new IOException();
        String[] p=packet.split("~",-1);if(p.length!=5||!p[0].equals("MWD2"))throw new IOException();
        long at=Long.parseLong(p[2]);if(at>now+300||now-at>WINDOW)throw new IOException();
        Card from=new Card(p[1]);if(me.id.equals(from.id))throw new IOException();
        byte[] iv=dec(p[3]);if(iv.length!=12)throw new IOException();
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(from,from.id,me.id),new GCMParameterSpec(128,iv));
        c.updateAAD(bytes(packet.substring(0,packet.lastIndexOf('~')+1)+me.id));
        byte[] raw=c.doFinal(dec(p[4]));
        try(InflaterInputStream in=new InflaterInputStream(new ByteArrayInputStream(raw))){
            int kind=in.read();if(kind<ASK||kind>END)throw new IOException();
            ByteArrayOutputStream body=new ByteArrayOutputStream();byte[] buf=new byte[512];int n;
            while((n=in.read(buf))!=-1){if(body.size()+n>12000)throw new IOException();body.write(buf,0,n);}
            return new Letter(from,kind,at,str(body.toByteArray()),hx(from.id+b64(iv)));
        }
    }
}
