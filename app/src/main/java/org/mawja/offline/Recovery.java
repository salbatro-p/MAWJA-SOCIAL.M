package org.mawja.offline;

import java.io.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

/** Encrypted account transfer, intentionally separate from public contact cards. */
final class Recovery {
    static final int MAX=360000;
    static byte[] read(InputStream in)throws IOException{
        ByteArrayOutputStream a=new ByteArrayOutputStream();int n;byte[] b=new byte[4096];
        while((n=in.read(b))>=0){if(a.size()+n>MAX)throw new IOException();a.write(b,0,n);}return a.toByteArray();
    }
    static Cipher init(int mode,String code,byte[] iv)throws Exception{
        String seed="mawja/recovery/v2/"+Envelope.normalize(code);
        SecretKey key=new SecretKeySpec(Identity.hash(Identity.bytes(seed)),"AES");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(mode,key,new GCMParameterSpec(128,iv));
        c.updateAAD(Identity.bytes("MW-ACCOUNT-2"));return c;
    }
    static byte[] pack(String data,String code)throws Exception{
        byte[] iv=Identity.random(12);Cipher c=init(Cipher.ENCRYPT_MODE,code,iv);
        byte[] out=Identity.bytes("MWA2."+Identity.b64(iv)+"."+Identity.b64(c.doFinal(Identity.bytes(data))));
        if(out.length>MAX)throw new IOException();return out;
    }
    static String open(byte[] input,String code)throws Exception{
        if(input.length>MAX)throw new IOException();
        String[] fields=Identity.str(input).split("[.]",-1);
        if(fields.length!=3||!fields[0].equals("MWA2"))throw new IOException();
        byte[] iv=Identity.dec(fields[1]);if(iv.length!=12)throw new IOException();
        return Identity.str(init(Cipher.DECRYPT_MODE,code,iv).doFinal(Identity.dec(fields[2])));
    }
}
