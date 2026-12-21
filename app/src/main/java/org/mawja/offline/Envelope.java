package org.mawja.offline;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.zip.CRC32;
import javax.crypto.*;
import javax.crypto.spec.*;

/** The same sealed frame travels over either transport. No destination or name. */
public final class Envelope {
    private static final SecureRandom RNG = new SecureRandom();
    private static final String ABC = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
    private static final byte[] MAGIC = {77,87,1};
    public static final int OVERHEAD = 3+4+12+16+4, LIMIT = 2048;
    public static final long LIFE = 7*86400L;
    private static byte[] digest(byte[] b) {
        try {return MessageDigest.getInstance("SHA-256").digest(b);}
        catch(Exception e) {throw new IllegalStateException(e);}
    }
    private static String checksum(String s) {
        byte[] h=digest(("MW1:check:"+s).getBytes(StandardCharsets.US_ASCII));
        return ""+ABC.charAt(h[0]&31)+ABC.charAt(h[1]&31);
    }
    public static String generate(){
        StringBuilder s=new StringBuilder();
        for(int i=0;i<26;i++) s.append(ABC.charAt(RNG.nextInt(32)));
        return s.toString()+checksum(s.toString());
    }
    public static String normalize(String s){
        s=s.toUpperCase(Locale.ROOT).replaceAll("[\\s-]","").replace('O','0').replace('I','1').replace('L','1');
        if(s.length()!=28 || !s.endsWith(checksum(s.substring(0,26)))) throw new IllegalArgumentException();
        for(int i=0;i<s.length();i++) if(ABC.indexOf(s.charAt(i))<0)throw new IllegalArgumentException();
        return s;
    }
    public static String display(String s){return s.replaceAll("(.{4})(?!$)","$1 ");}
    private static SecretKey key(String code) {
        return new SecretKeySpec(digest(("MW1:room:"+normalize(code)).getBytes(StandardCharsets.US_ASCII)),"AES");
    }
    private static String id(byte[] b){
        StringBuilder sb=new StringBuilder();
        for(int i=0;i<4;i++)sb.append(String.format(Locale.ROOT,"%02X",b[i]&255));
        return sb.toString();
    }
    public static String room(String code){return id(digest(key(code).getEncoded()));}
    public static String label(byte[] blob){return id(digest(blob));}
    public static long now(){return System.currentTimeMillis()/1000;}
    public static long created(byte[] b){return ByteBuffer.wrap(b).getInt(3)&0xffffffffL;}
    public static boolean fresh(byte[] b,long at){
        long age=at-created(b);
        return age>=-900 && age<=LIFE;
    }
    private static int crc(byte[] b){
        CRC32 c=new CRC32(); c.update(b,0,b.length-4); return (int)c.getValue();
    }
    public static boolean valid(byte[] b){
        return b!=null && b.length>OVERHEAD && b.length<=OVERHEAD+LIMIT &&
            b[0]==MAGIC[0] && b[1]==MAGIC[1] && b[2]==MAGIC[2] &&
            ByteBuffer.wrap(b).getInt(b.length-4)==crc(b);
    }
    public static byte[] seal(String code,String message,long at) throws GeneralSecurityException {
        byte[] text=message.getBytes(StandardCharsets.UTF_8);
        if(text.length==0 || text.length>LIMIT)throw new IllegalArgumentException();
        byte[] nonce=new byte[12]; RNG.nextBytes(nonce);
        ByteBuffer out=ByteBuffer.allocate(OVERHEAD+text.length);
        out.put(MAGIC).putInt((int)at).put(nonce);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,key(code),new GCMParameterSpec(128,nonce));
        c.updateAAD(out.array(),0,7);
        out.put(c.doFinal(text)); out.putInt(crc(out.array()));
        return out.array();
    }
    public static String open(String code,byte[] b) throws GeneralSecurityException {
        if(!valid(b))throw new GeneralSecurityException("frame");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(code),new GCMParameterSpec(128,b,7,12));
        c.updateAAD(b,0,7);
        return new String(c.doFinal(b,19,b.length-23),StandardCharsets.UTF_8);
    }
    public static void write(OutputStream out,byte[] b)throws IOException {
        if(!valid(b))throw new IOException();
        DataOutputStream d=new DataOutputStream(out);
        d.writeShort(b.length); d.write(b); d.flush();
    }
    public static byte[] read(InputStream in)throws IOException {
        DataInputStream d=new DataInputStream(in);
        int n=d.readUnsignedShort();
        if(n<=OVERHEAD || n>OVERHEAD+LIMIT)throw new IOException();
        byte[] b=new byte[n]; d.readFully(b);
        if(!valid(b))throw new IOException();
        return b;
    }
}
