package org.mawja.offline;
import android.media.*;
import java.io.*;
import java.util.Arrays;

final class Acoustic {
    interface Session {
        boolean active();
        void status(String s);
    }
    static void play(byte[] frame,Session s)throws Exception{
        short[] a=Tones.modulate(frame);
        int min=AudioTrack.getMinBufferSize(Tones.RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack t=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(new AudioFormat.Builder().setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .setSampleRate(Tones.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(Math.max(min,19200)).setTransferMode(AudioTrack.MODE_STREAM).build();
        try{
            if(t.getState()!=AudioTrack.STATE_INITIALIZED)throw new IOException();
            t.play();int pos=0,prev=-1;
            while(s.active() && pos<a.length){
                int written=t.write(a,pos,Math.min(4800,a.length-pos),AudioTrack.WRITE_BLOCKING);
                if(written<1)throw new IOException();pos+=written;
                int left=(a.length-pos+Tones.RATE-1)/Tones.RATE;
                if(left!=prev){s.status("يُبثّ الصوت الآن  ·  "+left+" ث");prev=left;}
            }
            long until=android.os.SystemClock.elapsedRealtime()+2500;
            while(s.active()&& t.getPlaybackHeadPosition()<pos){
                if(android.os.SystemClock.elapsedRealtime()>until)throw new IOException();Thread.sleep(25);
            }
        }finally{
            try{t.pause();t.flush();}catch(Exception ignored){}
            t.release();
        }
    }
    static byte[] record(Session s)throws Exception{
        int min=AudioRecord.getMinBufferSize(Tones.RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
        AudioRecord r=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,Tones.RATE,AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,Math.max(min,48000));
        Tones.Decoder d=new Tones.Decoder();short[] pcm=new short[4800];
        try{
            if(r.getState()!=AudioRecord.STATE_INITIALIZED)throw new IOException();
            r.startRecording();
            if(r.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException();
            int samples=0;String last="";
            while(s.active() && samples<Tones.SECONDS*Tones.RATE){
                int n=r.read(pcm,0,pcm.length);if(n<1)throw new IOException();samples+=n;
                byte[] b=d.feed(pcm,n);if(b!=null)return b;
                String state=d.synced()?"استقبال النغمات  ·  "+d.progress()+"٪":"الميكروفون يستمع  ·  "+(Tones.SECONDS-samples/Tones.RATE)+" ث";
                if(!last.equals(state)){last=state;s.status(state);}
            }
            return null;
        }finally{
            try{r.stop();}catch(Exception ignored){}r.release();d.erase();Arrays.fill(pcm,(short)0);
        }
    }
}
