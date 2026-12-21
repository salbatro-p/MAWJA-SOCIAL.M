package org.mawja.offline;
import java.net.*;
import java.io.*;
import java.util.*;
import java.nio.ByteBuffer;
import java.util.concurrent.*;
import java.security.GeneralSecurityException;
import java.util.zip.CRC32;
public class Proof {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static Random rnd=new Random(12345);
    static short[] channel(short[] a,double gain,double noise,double echo,double rate){
        int delay=100+rnd.nextInt(25000);
        short[] v=new short[delay+(int)(a.length*rate)+5000];
        for(int i=0;i<v.length;i++){
            double s=(i-delay)/rate;int z=(int)s;
            double y=0;
            if(z>=0&&z+1<a.length)y=gain*(a[z]+(s-z)*(a[z+1]-a[z]));
            if(z>=385 && z-385<a.length)y+=gain*echo*a[z-385];
            if(z>=1230 && z-1230<a.length)y+=gain*echo*.52*a[z-1230];
            v[i]=(short)Math.max(-32767,Math.min(32767,y+rnd.nextGaussian()*noise));
        }
        return v;
    }
    static byte[] listen(short[] v){
        Tones.Decoder d=new Tones.Decoder();short[] w=new short[3001];
        for(int i=0;i<v.length;){
            int count=Math.min(1+rnd.nextInt(w.length),v.length-i);
            System.arraycopy(v,i,w,0,count);i+=count;
            byte[] b=d.feed(w,count);if(b!=null)return b;
        }return null;
    }
    public static void main(String[] av)throws Exception{
        String code=Envelope.generate(),other=Envelope.generate();
        check(code.equals(Envelope.normalize(Envelope.display(code))));
        String message="سلام من سكاريا إلى المغرب 🌊";
        long now=Envelope.now();
        byte[] first=Envelope.seal(code,message,now);
        check(!Arrays.equals(first,Envelope.seal(code,message,now)));
        check(Envelope.fresh(first,now)&&!Envelope.fresh(first,now+Envelope.LIFE+1));
        check(Envelope.open(code,first).equals(message));
        try{Envelope.open(other,first);throw new AssertionError();}catch(GeneralSecurityException expected){}
        byte[] forged=first.clone();forged[20]^=33;
        CRC32 crc=new CRC32();crc.update(forged,0,forged.length-4);
        ByteBuffer.wrap(forged).putInt(forged.length-4,(int)crc.getValue());
        check(Envelope.valid(forged));
        try{Envelope.open(code,forged);throw new AssertionError();}catch(GeneralSecurityException expected){}
        System.out.println("Envelope: UTF-8, nonce, expiry, wrong key, tampering with recomputed CRC passed");
        for(int l=1;l<=2048;l++){
            byte[] b=Envelope.seal(code,"z".repeat(l),now);
            check(Arrays.equals(Bridge.whole(Bridge.export(b)),b));
            String[] parts=Bridge.split(b);
            for(int i=0;i<3;i++)check(Arrays.equals(b,Bridge.join(parts[i],parts[(i+1)%3])));
        }
        String[] p=Bridge.split(first);
        try{Bridge.join(p[0],p[0]);throw new AssertionError();}catch(IllegalArgumentException expected){}
        try{Bridge.join(p[1],Bridge.split(Envelope.seal(code,"x",now))[2]);throw new AssertionError();}catch(IllegalArgumentException expected){}
        System.out.println("Bridge: all 6144 two-of-three reconstructions passed, duplicates and mixed sets rejected");
        for(int k=0;k<1000;k++){
            byte[] data=new byte[1+rnd.nextInt(239)];rnd.nextBytes(data);byte[] wire=ReedSolomon.encode(data);
            for(int i=0;i<8;i++)wire[rnd.nextInt(wire.length)]^=(byte)(1+rnd.nextInt(255));
            check(Arrays.equals(data,ReedSolomon.decode(wire)));
        }
        System.out.println("RS: 1000 randomized blocks with up to 8 bad bytes passed");
        for(String s:new String[]{"8.8.8.8","localhost","10.0.0.999","...","127.0.0.1"})try{Lan.parse(s);throw new AssertionError();}catch(IOException expected){}
        if(!Lan.addresses().isEmpty()){
            InetAddress host=Lan.addresses().get(0);Lan rx=new Lan(),tx=new Lan();
            ExecutorService ex=Executors.newSingleThreadExecutor();
            try{
                Future<byte[]> f=ex.submit(()->rx.receive(host, b->Arrays.equals(b,first)));
                Thread.sleep(250);tx.send(host,first);
                check(Arrays.equals(f.get(5,TimeUnit.SECONDS),first));
                System.out.println("LAN: TCP transfer and ACK on local private interface passed");
            }finally{rx.close();tx.close();ex.shutdownNow();}
        }else System.out.println("LAN: no private interface, socket test skipped");
        int passed=0,total=0;
        for(String msg:new String[]{"a","سلام",message,"m".repeat(160)}){
            byte[] b=Envelope.seal(code,msg,now);short[] pcm=Tones.modulate(b);
            check(Arrays.equals(b,listen(pcm)));
            for(int j=0;j<6;j++){
                total++;if(Arrays.equals(b,listen(channel(pcm,.25,850,.45,1+(j-2.5)*.00015))))passed++;
            }
        }
        System.out.println("16-FSK: clean 4/4, simulated noise + two echoes + sampling drift "+passed+"/"+total);
        check(passed==total);
        check(listen(channel(new short[48000*3],0,3000,0,1))==null);
        System.out.println("Noise-only recording: no frame accepted");
    }
}
