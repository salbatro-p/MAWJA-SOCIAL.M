package org.mawja.offline;
import java.io.*;
import java.net.*;
import java.util.*;

/** Direct private IPv4 only. No name resolution, discovery, accounts, or WAN destinations. */
public final class Lan implements Closeable {
    public static final int PORT=37461;
    private volatile Socket socket;
    private volatile ServerSocket server;
    private volatile boolean closed;
    public static boolean local(InetAddress a){
        return a instanceof Inet4Address && !a.isLoopbackAddress() && (a.isSiteLocalAddress()||a.isLinkLocalAddress());
    }
    public static List<InetAddress> addresses() throws IOException{
        ArrayList<InetAddress> a=new ArrayList<>();
        Enumeration<NetworkInterface> it=NetworkInterface.getNetworkInterfaces();
        if(it!=null)while(it.hasMoreElements()){
            NetworkInterface nic=it.nextElement();
            String name=nic.getName().toLowerCase(Locale.ROOT);
            if(!nic.isUp()||nic.isLoopback()||name.startsWith("rmnet")||name.startsWith("tun")||name.startsWith("ccmni")||name.startsWith("pdp"))continue;
            for(InetAddress ip:Collections.list(nic.getInetAddresses()))if(local(ip))a.add(ip);
        }
        return a;
    }
    public static InetAddress parse(String text)throws IOException{
        String[] pieces=text.trim().split("\\.",-1);
        byte[] b=new byte[4];
        if(pieces.length!=4)throw new IOException();
        for(int i=0;i<4;i++){
            if(!pieces[i].matches("[0-9]{1,3}"))throw new IOException();
            int n=Integer.parseInt(pieces[i]); if(n>255)throw new IOException(); b[i]=(byte)n;
        }
        InetAddress a=InetAddress.getByAddress(b); if(!local(a))throw new IOException(); return a;
    }
    public void send(InetAddress dest,byte[] b)throws IOException{
        if(!local(dest))throw new IOException();
        try(Socket s=new Socket()){
            socket=s;if(closed)throw new IOException();
            s.connect(new InetSocketAddress(dest,PORT),5500);s.setSoTimeout(8000);
            Envelope.write(s.getOutputStream(),b);
            if(s.getInputStream().read()!=6)throw new IOException();
        }
    }
    public interface Receiver {boolean save(byte[] frame);}
    public byte[] receive(InetAddress host,Receiver receiver)throws IOException{
        if(!local(host))throw new IOException();
        try(ServerSocket ss=new ServerSocket()){
            server=ss;if(closed)throw new IOException();
            ss.setReuseAddress(true);ss.bind(new InetSocketAddress(host,PORT),2);ss.setSoTimeout(60000);
            try(Socket s=ss.accept()){
                socket=s;
                if(closed||!local(s.getInetAddress()))throw new IOException();
                s.setSoTimeout(5000);
                byte[] b=Envelope.read(s.getInputStream());
                if(closed||!receiver.save(b))throw new IOException();
                s.getOutputStream().write(6);s.getOutputStream().flush();return b;
            }
        }
    }
    public void close(){
        closed=true;
        try{if(server!=null)server.close();}catch(IOException ignored){}
        try{if(socket!=null)socket.close();}catch(IOException ignored){}
    }
}
