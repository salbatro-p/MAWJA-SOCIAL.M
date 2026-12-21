package org.mawja.offline;

import java.util.Arrays;

/** 16-FSK. PCM16 mono. No carrier generation outside the audio band. */
public final class Tones {
    public static final int RATE=48000, MAX_TEXT=160, SECONDS=50;
    private static final int[] SYNC={2,13,2,13,2,13,5,0,10,15,3,12};
    private static final int S=480, STEP=S/8, HEAD=SYNC.length+6, PAD=RATE/8;
    private static final double[] COEF=new double[16];
    static {for(int i=0;i<16;i++)COEF[i]=2*Math.cos(2*Math.PI*hz(i)/(RATE/4));}
    private static int hz(int n){return 750+n*100;}
    public static int samples(int len){return PAD*2+4*S*(HEAD+2*(len+ReedSolomon.ECC));}
    public static short[] modulate(byte[] data){
        if(data.length>Envelope.OVERHEAD+MAX_TEXT || !Envelope.valid(data)) throw new IllegalArgumentException();
        byte[] coded=ReedSolomon.encode(data);
        short[] pcm=new short[samples(data.length)];
        int at=PAD;
        for(int n:SYNC)at=emit(pcm,at,n);
        for(int i=0;i<3;i++){at=emit(pcm,at,coded.length>>4);at=emit(pcm,at,coded.length&15);}
        for(byte b:coded){at=emit(pcm,at,(b&255)>>4);at=emit(pcm,at,b&15);}
        return pcm;
    }
    private static int emit(short[] dst,int at,int sym){
        double w=2*Math.PI*hz(sym)/RATE;
        for(int i=0;i<4*S;i++){
            double gain=Math.min(1.0,Math.min(i,4*S-1-i)/120.0);
            dst[at++]=(short)Math.round(11700*gain*Math.sin(w*i));
        }
        return at;
    }
    // Online receiver, a bounded 50 s workspace, no microphone files.
    public static final class Decoder {
        private final short[] buf=new short[(SECONDS+1)*RATE/4];
        private int size,partial,sum,scan,lock=-1,length,received;
        private byte[] block;
        public boolean synced(){return lock>=0;}
        public int progress(){return lock<0?0:100*received/length;}
        public byte[] feed(short[] a,int n){
            for(int i=0;i<n;i++){
                sum+=a[i];
                if(++partial==4){if(size>=buf.length)return null;buf[size++]=(short)(sum/4);partial=sum=0;}
            }
            while(true){
                if(lock<0){
                    if(scan+(HEAD+1)*S>size)return null;
                    int here=scan;scan+=STEP;
                    if(tone(here)!=SYNC[0]||tone(here+S)!=SYNC[1])continue;
                    int good=0;
                    for(int j=2;j<SYNC.length;j++)if(tone(here+j*S)==SYNC[j])good++;
                    if(good<SYNC.length-4)continue;
                    double best=-1;
                    int start=here;
                    for(int p=Math.max(0,here-S/4);p<=here+S/2;p+=STEP/2){
                        double score=0;
                        for(int j=0;j<SYNC.length;j++)score+=energy(p+j*S,S,SYNC[j]);
                        if(score>best){best=score;start=p;}
                    }
                    int h=start+SYNC.length*S;
                    int hi=vote(tone(h),tone(h+2*S),tone(h+4*S));
                    int lo=vote(tone(h+S),tone(h+3*S),tone(h+5*S));
                    int len=hi*16+lo;
                    if(hi<0||lo<0||len<=Envelope.OVERHEAD+ReedSolomon.ECC || len>MAX_TEXT+Envelope.OVERHEAD+ReedSolomon.ECC)continue;
                    lock=start+HEAD*S;length=len;received=0;block=new byte[len];
                }
                while(received<length && lock+(received+1)*2*S<=size){
                    int offset=lock+received*2*S;
                    block[received++]=(byte)((Math.max(0,tone(offset))<<4)|Math.max(0,tone(offset+S)));
                }
                if(received<length)return null;
                byte[] b=ReedSolomon.decode(block);
                int old=lock;lock=-1;
                if(Envelope.valid(b))return b;
                scan=old-S; // Only discard the bad header. Another frame may overlap.
            }
        }
        private int vote(int a,int b,int c){return a==b||a==c?a:b==c?b:-1;}
        private int tone(int start){
            int n=-1;double best=2.0e5;
            for(int i=0;i<16;i++){
                double e=energy(start+S/8,3*S/4,i);
                if(e>best){best=e;n=i;}
            }
            return n;
        }
        private double energy(int start,int n,int i){
            double coef=COEF[i],v=0,u=0;
            for(int j=start;j<start+n;j++){double t=buf[j]+coef*v-u;u=v;v=t;}
            return v*v+u*u-coef*v*u;
        }
        public void erase(){Arrays.fill(buf,(short)0);}
    }
}
