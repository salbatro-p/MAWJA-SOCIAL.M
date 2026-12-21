package org.mawja.offline;
import java.util.*;
import java.util.concurrent.*;
import java.net.*;

public class AndroidCheck {
    public static void main(String[] args)throws Exception {
        String key=Envelope.generate();
        byte[] f=Envelope.seal(key,"سلام",Envelope.now());
        String[] p=Bridge.split(f);
        if(!"سلام".equals(Envelope.open(key,Bridge.join(p[2],p[0]))))throw new AssertionError();
        System.out.println("Android AES-GCM + bridge recovery PASS");
        short[] audio=Tones.modulate(f);
        if(!Arrays.equals(f,new Tones.Decoder().feed(audio,audio.length)))throw new AssertionError();
        System.out.println("Android offline PCM round trip PASS");
        InetAddress ip=Lan.addresses().get(0);
        Lan r=new Lan(),w=new Lan();
        ExecutorService ex=Executors.newSingleThreadExecutor();
        try {
            Future<byte[]> task=ex.submit(()->r.receive(ip,b->Arrays.equals(f,b)));
            Thread.sleep(600);
            w.send(ip,f);
            if(!Arrays.equals(task.get(5,TimeUnit.SECONDS),f))throw new AssertionError();
            System.out.println("Android TCP single-emulator private-interface transfer and ACK PASS");
        }finally{r.close();w.close();ex.shutdownNow();}
        System.out.println("PART1="+p[0]);System.out.println("PART3="+p[2]);
        System.out.println("TESTKEY="+key);
    }
}
