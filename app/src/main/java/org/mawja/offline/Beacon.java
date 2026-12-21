package org.mawja.offline;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** Only on opt-in while visible. Responds to this protocol's discovery packets. */
final class Beacon implements Closeable {
    static final int DISC=38489,CHAT=38490;
    static final String FIND="MAWJA2-NEARBY";
    interface Listener {
        void arrived(String packet,InetAddress ip);
        void discovered(Identity.Card card,InetAddress ip);
        void failure();
    }
    final Listener listener;
    final Identity.Card card;
    volatile boolean closed;
    volatile DatagramSocket udp;
    volatile ServerSocket server;
    Beacon(Identity.Card id,Listener l){card=id;listener=l;}
    void run(){
        new Thread(()->{
            try(DatagramSocket sock=new DatagramSocket(DISC)){
                udp=sock;if(closed)return;
                byte[] buf=new byte[1024];
                while(!closed){
                    DatagramPacket p=new DatagramPacket(buf,buf.length);sock.receive(p);
                    if(!Lan.local(p.getAddress()))continue;
                    if(FIND.equals(new String(p.getData(),0,p.getLength(),"UTF-8"))){
                        byte[] b=Identity.bytes(card.token);
                        sock.send(new DatagramPacket(b,b.length,p.getAddress(),p.getPort()));
                    }
                }
            }catch(Exception e){if(!closed)listener.failure();}
        },"mw-presence").start();
        new Thread(()->{
            try(ServerSocket svc=new ServerSocket()){
                server=svc;if(closed)return;
                svc.setReuseAddress(true);svc.bind(new InetSocketAddress(CHAT),5);
                while(!closed){
                    try(Socket s=svc.accept()){
                        if(!Lan.local(s.getInetAddress()))continue;
                        s.setSoTimeout(2200);
                        DataInputStream in=new DataInputStream(s.getInputStream());
                        int n=in.readUnsignedShort();if(n<6||n>3990)continue;
                        byte[] raw=new byte[n];in.readFully(raw);String token=Identity.str(raw);
                        if(!closed&&token.startsWith("MWD2~")){listener.arrived(token,s.getInetAddress());s.getOutputStream().write(6);}
                    }catch(IOException bad){if(closed)return;}
                }
            }catch(Exception e){if(!closed)listener.failure();}
        },"mw-private").start();
    }
    void discover()throws Exception{
        try(DatagramSocket sock=new DatagramSocket()){
            sock.setBroadcast(true);
            Set<InetAddress> targets=new HashSet<>();
            for(NetworkInterface nic:Collections.list(NetworkInterface.getNetworkInterfaces())){
                String name=nic.getName().toLowerCase(Locale.ROOT);
                if(!nic.isUp()||nic.isLoopback()||!(name.startsWith("wlan")||name.startsWith("ap")||name.startsWith("swlan")||name.startsWith("wifi")||name.startsWith("eth")))continue;
                for(InterfaceAddress i:nic.getInterfaceAddresses())if(Lan.local(i.getAddress())&&i.getBroadcast()!=null)targets.add(i.getBroadcast());
            }
            if(targets.isEmpty()&&!Lan.addresses().isEmpty())targets.add(InetAddress.getByAddress(new byte[]{-1,-1,-1,-1}));
            if(targets.isEmpty())throw new IOException();
            byte[] q=Identity.bytes(FIND),buf=new byte[1024];
            for(InetAddress host:targets)if(!closed)sock.send(new DatagramPacket(q,q.length,host,DISC));
            long end=System.nanoTime()+2400000000L;int count=0;
            while(!closed&&System.nanoTime()<end&&count++<64){
                DatagramPacket p=new DatagramPacket(buf,buf.length);
                sock.setSoTimeout(450);
                try{sock.receive(p);}catch(SocketTimeoutException ex){continue;}
                if(!Lan.local(p.getAddress()))continue;
                try{Identity.Card c=new Identity.Card(new String(buf,0,p.getLength(),"UTF-8"));
                    if(!card.id.equals(c.id))listener.discovered(c,p.getAddress());
                }catch(Exception ignored){}
            }
        }
    }
    static void send(String token,InetAddress ip)throws Exception{
        if(!Lan.local(ip)||token.length()>3990)throw new IOException();
        try(Socket s=new Socket()){
            s.connect(new InetSocketAddress(ip,CHAT),3300);s.setSoTimeout(3200);
            DataOutputStream out=new DataOutputStream(s.getOutputStream());byte[] b=Identity.bytes(token);
            out.writeShort(b.length);out.write(b);out.flush();if(s.getInputStream().read()!=6)throw new IOException();
        }
    }
    public void close(){closed=true;if(udp!=null)udp.close();try{if(server!=null)server.close();}catch(Exception ignored){}}
}
