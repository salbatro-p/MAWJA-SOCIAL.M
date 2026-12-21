package org.mawja.offline;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.CRC32;

/** Transport text is ciphertext. Any two distinct parts reconstruct the ciphertext.
 *  This is erasure coding for availability, not secret sharing. */
public final class Bridge {
    public static final String FULL="MW1.", PART="MWP1.";
    private static byte[] hash(byte[] b){
        try{return Arrays.copyOf(MessageDigest.getInstance("SHA-256").digest(b),12);}
        catch(Exception e){throw new IllegalStateException(e);}
    }
    private static String encode(byte[] a){return Base64.getUrlEncoder().withoutPadding().encodeToString(a);}
    private static int crc(byte[] b){CRC32 c=new CRC32(); c.update(b,0,b.length-4);return (int)c.getValue();}
    public static String export(byte[] a){if(!Envelope.valid(a))throw new IllegalArgumentException();return FULL+encode(a);}
    public static String[] split(byte[] a){
        if(!Envelope.valid(a))throw new IllegalArgumentException();
        int n=(a.length+1)/2;
        byte[] left=Arrays.copyOf(a,n),right=Arrays.copyOfRange(a,n,2*n),parity=new byte[n];
        for(int i=0;i<n;i++)parity[i]=(byte)(left[i]^right[i]);
        byte[][] all={left,right,parity};String[] r=new String[3];
        for(int i=0;i<3;i++){
            ByteBuffer b=ByteBuffer.allocate(19+n);
            b.put(hash(a)).put((byte)i).putShort((short)a.length).put(all[i]);b.putInt(crc(b.array()));
            r[i]=PART+encode(b.array());
        }
        return r;
    }
    public static List<String> parse(String text){
        if(text==null||text.length()>14000)throw new IllegalArgumentException();
        String[] items=text.trim().split("\\s+");
        if(items.length>3)throw new IllegalArgumentException();
        for(String token:items)check(token);
        return Arrays.asList(items);
    }
    private static byte[] check(String s){
        boolean whole=s.startsWith(FULL);
        if(!whole && !s.startsWith(PART))throw new IllegalArgumentException();
        String token=s.substring(whole?FULL.length():PART.length());
        if(token.length()>3000)throw new IllegalArgumentException();
        byte[] b=Base64.getUrlDecoder().decode(token);
        if(!encode(b).equals(token))throw new IllegalArgumentException();
        if(whole){if(!Envelope.valid(b))throw new IllegalArgumentException();}
        else {
            if(b.length<19||b[12]<0||b[12]>2||ByteBuffer.wrap(b).getInt(b.length-4)!=crc(b))throw new IllegalArgumentException();
            int len=ByteBuffer.wrap(b).getShort(13)&65535;
            if(len<=Envelope.OVERHEAD||len>Envelope.OVERHEAD+Envelope.LIMIT||b.length!=19+(len+1)/2)throw new IllegalArgumentException();
        }
        return b;
    }
    public static String partId(String s){
        byte[] b=check(s);
        return encode(Arrays.copyOf(b,12));
    }
    public static int index(String s){return check(s)[12]+1;}
    public static byte[] whole(String s){if(!s.startsWith(FULL))throw new IllegalArgumentException();return check(s);}
    public static byte[] join(String a,String b){
        if(!a.startsWith(PART)||!b.startsWith(PART))throw new IllegalArgumentException();
        byte[] x=check(a),y=check(b);
        int len=ByteBuffer.wrap(x).getShort(13)&65535,n=(len+1)/2;
        if(x[12]==y[12]||x[13]!=y[13]||x[14]!=y[14]||!partId(a).equals(partId(b)))throw new IllegalArgumentException();
        byte[] r=new byte[2*n];
        for(int j=0;j<n;j++){
            byte u=x[j+15],v=y[j+15],z=(byte)(u^v);
            r[j]=x[12]==0?u:y[12]==0?v:z;
            r[j+n]=x[12]==1?u:y[12]==1?v:z;
        }
        r=Arrays.copyOf(r,len);
        if(!Envelope.valid(r)||!Arrays.equals(hash(r),Arrays.copyOf(x,12)))throw new IllegalArgumentException();
        return r;
    }
}
