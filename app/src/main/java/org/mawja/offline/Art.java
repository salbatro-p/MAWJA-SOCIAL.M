package org.mawja.offline;
import android.content.*;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import java.util.Random;

/** Original vector landscape, drawn at screen resolution and cached per scene. */
final class Art extends View {
    static final int[] COLORS={0xff66f3dc,0xffffc584,0xff89bbff,0xffe2abff,0xffff938b,0xffb1e784};
    static final String[] NAMES={"الشراع","النجم","الموج","البرق","المدار","الجبال"};
    static final int SCENE=-1,HOME=6,FIND=7,CHAT=8,RADIO=9,PERSON=10,PHONE=11,SEND=12,PLUS=13,SHIELD=14,COMPASS=15,BACK=16,SHARE=17;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final int type,tint;Bitmap sea;
    final Random random=new Random(31);
    Art(Context ctx,int type,int color){super(ctx);this.type=type;tint=color;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    int c(int color){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(color);return color;}
    void line(Canvas a,int col,float width,float... v){
        c(col);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);
        Path path=new Path();path.moveTo(v[0],v[1]);for(int i=2;i<v.length;i+=2)path.lineTo(v[i],v[i+1]);a.drawPath(path,p);
    }
    void poly(Canvas a,int col,float... v){
        c(col);Path x=new Path();x.moveTo(v[0],v[1]);for(int i=2;i<v.length;i+=2)x.lineTo(v[i],v[i+1]);x.close();a.drawPath(x,p);
    }
    void rect(Canvas a,int col,float x,float y,float w,float h){c(col);a.drawRect(x,y,x+w,y+h,p);}
    void ring(Canvas a,int col,float w,float x,float y,float r){c(col);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(w);a.drawCircle(x,y,r,p);}
    void disk(Canvas a,int col,float x,float y,float r){c(col);a.drawCircle(x,y,r,p);}
    void glow(Canvas a,int color,float x,float y,float size){
        c(-1);p.setShader(new RadialGradient(x,y,size,color,color&0xffffff,Shader.TileMode.CLAMP));a.drawCircle(x,y,size,p);
    }
    void sky(Canvas a,float y,float end,int...rgb){
        c(-1);p.setShader(new LinearGradient(0,y,0,end,rgb,null,Shader.TileMode.CLAMP));a.drawRect(0,y,400,end,p);
    }
    void tree(Canvas a,int color,float x,float y,float h){
        rect(a,color,x-.018f*h,y-h,h*.036f,h);
        for(int i=0;i<4;i++){
            float b=y-h*(.66f-.18f*i),w=h*(.064f+.023f*i);
            poly(a,color,x-w,b,x,b-h*.35f,x+w,b,x+.07f*w,b-h*.035f);
        }
    }
    void star(Canvas a,int col,float x,float y,float r){
        poly(a,col,x,y-r,x+r*.17f,y-r*.14f,x+r*.68f,y,x+r*.15f,y+r*.12f,x,y+r,x-r*.15f,y+r*.12f,x-r*.7f,y,x-r*.15f,y-r*.14f);
    }
    void landscape(Canvas a){
        random.setSeed(89);
        sky(a,0,112,0xff071436,0xff134584,0xff2b91ac,0xffffbb94);
        for(int i=0;i<92;i++) {
            float x=random.nextFloat()*330,y=random.nextFloat()*85,r=random.nextFloat();
            if(r>.95)star(a,0xbff6f9ff,x,y,2.6f);else disk(a,0x99d4ffff,x,y,.28f+r*.48f);
        }
        for(int i=0;i<29;i++){
            float y=14+i*1.25f;
            Path path=new Path();path.moveTo(-20,y+15);path.cubicTo(55,y-30,95,y+18,167,y-4);path.cubicTo(212,y-17,236,y-46,315,y-26);
            c(Color.argb(38-i,75,244,231));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);a.drawPath(path,p);
        }
        glow(a,0xff8dfef3,132,58,53);glow(a,0x77f7ffde,132,58,35);
        disk(a,0xfffff2ce,132,58,22);
        ring(a,0x558afaff,0.55f,132,58,29);ring(a,0x338afaff,.6f,132,58,36);
        for(int i=0;i<13;i++){float x=50+random.nextFloat()*133,y=60+random.nextFloat()*19;line(a,0x71fff2ce,.6f,x,y,x+random.nextFloat()*45,y);}
        poly(a,0xff41809d,0,90,32,64,54,79,82,71,113,92,136,86,157,92,188,60,197,69,208,58,250,79,292,52,364,80,400,90,400,114,0,114);
        poly(a,0xffa1dce0,159,91,188,60,180,74,179,71,170,86);
        poly(a,0xff84cdcf,196,71,208,58,214,69,207,64);
        poly(a,0xff23577b,0,70,19,74,49,93,78,77,113,100,130,106,175,93,190,89,205,76,222,87,230,72,267,57,301,90,400,62,400,114,0,114);
        poly(a,0xff123256,129,112,164,105,180,97,195,95,220,72,227,77,253,64,307,70,400,48,400,114);
        for(int i=0;i<38;i++){float x=168+random.nextFloat()*90;tree(a,0xff123256,x,107-(x-168)*.4f,3+random.nextFloat()*9);}
        sky(a,110,168,0xff408da5,0xff1e6380,0xff102d58,0xff08182d);
        for(int i=0;i<230;i++){
            float y=110+random.nextFloat()*52,x=random.nextFloat()*254;
            line(a,i%3==0?0x66adf5e9:0x7716325c,.3f+random.nextFloat()*1.2f,x,y,x+random.nextFloat()*19,y);
        }
        for(int i=0;i<60;i++){
            float y=110+random.nextFloat()*45,x=132+(random.nextFloat()-.5f)*(10+(y-110)*.91f);
            line(a,Color.argb((int)(236-4*(y-110)),255,224,164),.35f+random.nextFloat(),x,y,x+random.nextFloat()*10,y);
        }
        poly(a,0xff071a35,0,66,14,68,34,82,62,95,80,93,87,98,98,100,106,109,118,116,103,120,63,120,45,133,0,147);
        poly(a,0xff164463,53,97,78,94,97,100,105,110,92,104,84,106,65,103);
        poly(a,0xff1f5273,74,106,88,107,80,112,98,112,95,117,50,113);
        poly(a,0xff081427,0,119,14,122,44,119,66,130,86,134,100,145,88,151,112,155,119,168,0,168);
        for(int i=0;i<20;i++){float x=random.nextFloat()*60;tree(a,0xff081830,x,74+x*.49f,8+random.nextFloat()*30);}
        tree(a,0xff050e21,3,96,72);tree(a,0xff060e21,20,104,53);tree(a,0xff071631,33,98,36);
        // Lantern house and keeper's cottage.
        rect(a,0xff132b44,54,87,16,9);rect(a,0xffed9a68,57,89,3,3);
        poly(a,0xffa15051,50,87,57,81,68,81,72,87);
        poly(a,0xffd8eae3,66,96,70,52,78,52,82,96);
        poly(a,0xff376082,65,96,69,51,74,53,72,96);
        poly(a,0xffffa374,76,52,78,52,82,96,78,96);
        poly(a,0xffae4a50,68,65,79,61,80,69,67,74);
        poly(a,0xffd86b53,67,81,80,76,81,84,66,90);
        rect(a,0xff112944,66,51,16,3);rect(a,0xff0b203b,68,41,12,10);rect(a,0xffffcf79,70,42,8,8);
        poly(a,0xff0b1a36,65,41,74,34,83,41);line(a,0xff172547,1,74,36,74,30);
        poly(a,0x5dfff4b2,74,45,215,12,224,46,74,48);
        glow(a,0xbaffab53,74,46,20);glow(a,0xffffce78,74,46,9);disk(a,0xfffffff1,74,46,2.8f);
        for(int i=0;i<3;i++){float x=99+8*i,y=43-i*4;line(a,0xff17314e,.9f,x-3,y-2,x,y,x+3,y-1.5f);}
        for(int i=0;i<35;i++){float x=random.nextFloat()*90,y=120+random.nextFloat()*45;disk(a,0x99ffbc74,x,y,random.nextFloat()*.8f);}
        c(-1);p.setShader(new LinearGradient(134,0,328,0,new int[]{0x0007122a,0xe609172d,0xff0a1b36},new float[]{0,.52f,1},Shader.TileMode.CLAMP));a.drawRect(0,0,400,168,p);
    }
    @Override protected void onDraw(Canvas a){
        int w=getWidth(),h=getHeight();if(w<1||h<1)return;
        if(type==SCENE){
            if(sea==null||sea.getWidth()!=w||sea.getHeight()!=h){
                sea=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas b=new Canvas(sea);b.scale(w/400f,h/168f);landscape(b);
            }
            a.drawBitmap(sea,0,0,null);float f=SystemClock.uptimeMillis()%3300/3300f;
            for(int i=0;i<2;i++){float z=(f+i*.5f)%1;ring(a,Color.argb((int)(130*(1-z)),244,255,192),w*.0018f,.185f*w,.274f*h,w*(.026f+.071f*z));}
            if(isShown())postInvalidateDelayed(75);return;
        }
        a.translate((w-h)*.5f,0);a.scale(h/32f,h/32f);
        int col=tint;
        if(type<6){
            col=COLORS[type];disk(a,0xff142d47,16,16,15.4f);glow(a,(col&0xffffff)|0x55000000,16,18,13);
            ring(a,(col&0xffffff)|0xbb000000,.75f,16,16,14.6f);a.translate(3.2f,3.2f);a.scale(.8f,.8f);
        }
        switch(type){
          case 0:poly(a,col,15,3,15,20,5,20);poly(a,col,18,8,26,20,18,20);poly(a,col,3,22,29,22,24,27,9,27);break;
          case 1:star(a,col,16,16,15);star(a,col,25,8,4);star(a,col,6,23,4);break;
          case 2:case RADIO:
            for(int i=0;i<6;i++){float n=new int[]{4,11,21,14,8,3}[i];line(a,col,2.6f,5+i*4.4f,16-n*.5f,5+i*4.4f,16+n*.5f);}break;
          case 3:poly(a,col,20,2,6,19,14,19,11,30,27,13,18,13);break;
          case 4:ring(a,col,2,16,16,9);a.rotate(-27,16,16);a.drawOval(1,13,31,19,p);disk(a,col,25,9,2);break;
          case 5:line(a,col,2.1f,3,24,13,7,23,24,3,24);line(a,col,2.1f,17,14,21,10,29,24,20,24);break;
          case HOME:line(a,col,2.2f,4,14,16,4,28,14,26,14,26,27,19,27,19,19,13,19,13,27,6,27,6,14,4,14);break;
          case FIND:ring(a,col,2.4f,14,14,9);line(a,col,2.4f,21,21,28,28);break;
          case CHAT:ring(a,col,2.2f,16,15,11);line(a,col,2.2f,7,22,5,28,13,25);for(int i=0;i<3;i++)disk(a,col,11+i*5,15,1.45f);break;
          case PERSON:ring(a,col,2.2f,16,10,5.7f);a.drawArc(6,19,26,34,183,174,false,p);break;
          case PHONE:line(a,col,2.4f,4,8,9,4,14,11,11,15,17,21,22,18,28,23,24,28,18,27,11,22,6,15,4,8);break;
          case SEND:line(a,col,2.2f,28,4,3,16,14,20,18,28,28,4,14,20);break;
          case PLUS:line(a,col,2.4f,16,5,16,27);line(a,col,2.4f,5,16,27,16);break;
          case SHIELD:line(a,col,2.1f,5,7,16,3,27,7,25,20,16,29,7,20,5,7);line(a,col,2,11,15,15,19,22,12);break;
          case BACK:line(a,col,2.4f,12,6,22,16,12,26);break;
          case SHARE:line(a,col,2,24,6,7,16,24,26);disk(a,col,24,6,4);disk(a,col,7,16,4);disk(a,col,24,26,4);break;
          default:ring(a,col,2,16,16,12);poly(a,col,9,23,13,13,23,9,19,19);disk(a,0xff112436,16,16,2);
        }
    }
}
