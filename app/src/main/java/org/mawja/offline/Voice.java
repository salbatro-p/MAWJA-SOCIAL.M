package org.mawja.offline;
import android.content.Context;
import android.os.*;
import org.webrtc.*;
import java.util.*;

/** Audio only. Non-trickle ICE, one encrypted offer and one encrypted answer. */
final class Voice implements PeerConnection.Observer {
    interface Callback {
        void description(boolean offer,String sdp);
        void state(String state);
        void connected();
        void fail();
    }
    private static PeerConnectionFactory factory;
    private final Callback cb;
    private final Handler main=new Handler(Looper.getMainLooper());
    private AudioSource source;
    private AudioTrack mic;
    private PeerConnection pc;
    private boolean sent=false,caller=false;
    private volatile boolean closed=false;
    Voice(Callback v){cb=v;}
    private void post(Runnable r){main.post(()->{if(!closed)r.run();});}
    void begin(Context ctx,boolean online,String offer){
        caller=offer==null;
        if(factory==null){
            PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(ctx.getApplicationContext()).createInitializationOptions());
            factory=PeerConnectionFactory.builder().createPeerConnectionFactory();
        }
        List<PeerConnection.IceServer> servers=new ArrayList<>();
        if(online)servers.add(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer());
        PeerConnection.RTCConfiguration cfg=new PeerConnection.RTCConfiguration(servers);
        cfg.sdpSemantics=PeerConnection.SdpSemantics.UNIFIED_PLAN;
        cfg.bundlePolicy=PeerConnection.BundlePolicy.MAXBUNDLE;
        cfg.tcpCandidatePolicy=PeerConnection.TcpCandidatePolicy.DISABLED;
        cfg.disableIPv6OnWifi=false;
        pc=factory.createPeerConnection(cfg,this);
        if(pc==null)throw new IllegalStateException();
        MediaConstraints audio=new MediaConstraints();
        source=factory.createAudioSource(audio);mic=factory.createAudioTrack("mawja-voice-"+System.nanoTime(),source);
        pc.addTrack(mic,Collections.singletonList("stream"));
        if(caller)pc.createOffer(new Make(),new MediaConstraints());
        else accept(offer,true);
    }
    void mute(boolean m){if(mic!=null)mic.setEnabled(!m);}
    void accept(String text,boolean offer){
        if(closed||pc==null||!text.startsWith("v=0")||!text.contains("m=audio ")||text.contains("m=video ")||text.length()>12000){cb.fail();return;}
        pc.setRemoteDescription(new Simple(){
            public void onSetSuccess(){if(offer)post(()->pc.createAnswer(new Make(),new MediaConstraints()));}
        },new SessionDescription(offer?SessionDescription.Type.OFFER:SessionDescription.Type.ANSWER,text));
    }
    void close(){
        closed=true;main.removeCallbacksAndMessages(null);
        if(pc!=null){pc.close();pc.dispose();pc=null;}
        if(mic!=null){mic.dispose();mic=null;}
        if(source!=null){source.dispose();source=null;}
    }
    private void dispatch(){
        if(sent||closed||pc==null)return;
        SessionDescription d=pc.getLocalDescription();
        if(d==null||!d.description.contains("a=candidate:"))return;
        sent=true;cb.description(caller,d.description);
    }
    private class Simple implements SdpObserver{
        public void onCreateSuccess(SessionDescription s){}
        public void onSetSuccess(){}
        public void onCreateFailure(String reason){post(cb::fail);}
        public void onSetFailure(String reason){post(cb::fail);}
    }
    private class Make extends Simple{
        public void onCreateSuccess(SessionDescription s){post(()->pc.setLocalDescription(new Simple(){
            public void onSetSuccess(){main.postDelayed(Voice.this::dispatch,6000); main.postDelayed(()->{if(!sent&&!closed)cb.fail();},9500);}
        },s));}
    }
    public void onIceGatheringChange(PeerConnection.IceGatheringState v){if(v==PeerConnection.IceGatheringState.COMPLETE)post(this::dispatch);}
    public void onConnectionChange(PeerConnection.PeerConnectionState v){
        if(v==PeerConnection.PeerConnectionState.CONNECTED)post(cb::connected);
        if(v==PeerConnection.PeerConnectionState.FAILED)post(cb::fail);
        if(v==PeerConnection.PeerConnectionState.DISCONNECTED)post(()->cb.state("انقطع الصوت، نحاول استعادة الاتصال…"));
    }
    public void onSignalingChange(PeerConnection.SignalingState s){}
    public void onIceConnectionChange(PeerConnection.IceConnectionState s){}
    public void onIceConnectionReceivingChange(boolean b){}
    public void onIceCandidate(IceCandidate c){ if(!closed)main.postDelayed(()->{if(!closed&&pc!=null&&pc.iceGatheringState()==PeerConnection.IceGatheringState.COMPLETE)dispatch();},300); }
    public void onIceCandidatesRemoved(IceCandidate[] c){}
    public void onAddStream(MediaStream s){}
    public void onRemoveStream(MediaStream s){}
    public void onDataChannel(DataChannel dc){dc.close();}
    public void onRenegotiationNeeded(){}
    public void onTrack(RtpTransceiver t){
        MediaStreamTrack tr=t.getReceiver().track();
        if(tr!=null && "audio".equals(tr.kind()))tr.setEnabled(true);
    }
}
