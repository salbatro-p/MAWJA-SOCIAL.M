package org.mawja.offline;

import java.util.Arrays;

/** Shortened systematic RS over GF(256). Roots alpha^0 through alpha^15. */
final class ReedSolomon {
    static final int ECC=16;
    private static final int[] exp=new int[510],log=new int[256],gen=new int[ECC+1];
    static {
        int x=1;
        for(int i=0;i<255;i++){exp[i]=exp[i+255]=x; log[x]=i; x<<=1; if(x>=256)x^=0x11d;}
        gen[0]=1;
        for(int i=0;i<ECC;i++) for(int j=i+1;j>0;j--) gen[j]^=mul(gen[j-1],exp[i]);
    }
    private static int mul(int x,int y){return (x==0||y==0)?0:exp[log[x]+log[y]];}
    private static int inv(int x){if(x==0)throw new IllegalArgumentException();return exp[255-log[x]];}
    static byte[] encode(byte[] msg) {
        if(msg.length>255-ECC)throw new IllegalArgumentException();
        byte[] b=Arrays.copyOf(msg,msg.length+ECC);
        for(int i=0;i<msg.length;i++) {
            int a=b[i]&255;
            for(int j=1;j<=ECC;j++) b[i+j]^=(byte)mul(a,gen[j]);
        }
        System.arraycopy(msg,0,b,0,msg.length);
        return b;
    }
    private static int[] syndromes(byte[] data){
        int[] s=new int[ECC]; boolean clean=true;
        for(int i=0;i<ECC;i++){
            int a=0;
            for(byte v:data)a=mul(a,exp[i])^(v&255);
            s[i]=a; clean&=a==0;
        }
        return clean?null:s;
    }
    static byte[] decode(byte[] bytes){
        if(bytes.length>255||bytes.length<=ECC)return null;
        byte[] b=bytes.clone(); int[] s=syndromes(b);
        if(s==null)return Arrays.copyOf(b,b.length-ECC);
        // Berlekamp-Massey, locator coefficients in ascending order.
        int[] loc=new int[ECC+1], prev=new int[ECC+1]; loc[0]=prev[0]=1;
        int degree=0,shift=1,last=1;
        for(int n=0;n<ECC;n++) {
            int d=s[n];
            for(int j=1;j<=degree;j++)d^=mul(loc[j],s[n-j]);
            if(d==0){shift++;continue;}
            int[] old=loc.clone(); int k=mul(d,inv(last));
            for(int j=shift;j<=ECC;j++)loc[j]^=mul(k,prev[j-shift]);
            if(2*degree<=n){degree=n+1-degree;prev=old;last=d;shift=1;}else shift++;
        }
        if(degree<1||degree>ECC/2)return null;
        int[] pos=new int[degree]; int count=0;
        for(int i=0;i<b.length;i++){
            int u=exp[255-i],x=0;
            for(int j=degree;j>=0;j--) x=mul(x,u)^loc[j];
            if(x==0){if(count==degree)return null;pos[count++]=i;}
        }
        if(count!=degree)return null;
        // Solve the first syndromes for error magnitudes over the same field.
        int[][] a=new int[degree][degree+1];
        for(int r=0;r<degree;r++){
            for(int j=0;j<degree;j++)a[r][j]=exp[(pos[j]*r)%255];
            a[r][degree]=s[r];
        }
        for(int i=0;i<degree;i++){
            int p=i;
            while(p<degree && a[p][i]==0)p++;
            if(p==degree)return null;
            int[] tmp=a[p];a[p]=a[i];a[i]=tmp;
            int f=inv(a[i][i]);
            for(int j=i;j<=degree;j++)a[i][j]=mul(a[i][j],f);
            for(int r=0;r<degree;r++)if(r!=i){
                f=a[r][i];for(int j=i;j<=degree;j++)a[r][j]^=mul(a[i][j],f);
            }
        }
        for(int i=0;i<degree;i++)b[b.length-1-pos[i]]^=(byte)a[i][degree];
        return syndromes(b)==null?Arrays.copyOf(b,b.length-ECC):null;
    }
}
