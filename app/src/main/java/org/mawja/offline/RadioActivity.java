package org.mawja.offline;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

public class RadioActivity extends Activity {
    static final int BG=0xff071023, PANEL=0xff101f39, WELL=0xff09152b, MUTED=0xffb3c5e1,FG=0xfff0f8fa,
        MINT=0xff62edda, LINE=0xff284367,INK=0xff08251f, SUN=0xffffcc83,BLUE=0xff83bffe;
    static final String[] ROUTES={"جسر","نغمات","Wi-Fi"};
    static final int BRIDGE=0,AUDIO=1,WIFI=2,SEND=0,RECEIVE=1,BOX=2;
    int tab=SEND,route=BRIDGE;
    String draft="",incoming="",ip="",notice="";
    String lastText="",lastRoom="";
    byte[] lastPacket;
    byte[] resend;
    Vault vault;
    LinearLayout root;
    ScrollView scroll;
    TextView status;
    volatile Job job;
    boolean ready=false;
    int px(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void setup(Vault v)throws Exception{}
    void sharedReceived(){}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        root=column();root.setBackgroundColor(BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,i)->{
            android.graphics.Insets b=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(b.left,b.top,b.right,b.bottom);return i;});
        setContentView(root);
        TextView info=label("تجهيز المفتاح المحلي…",16,MINT,true);
        info.setGravity(Gravity.CENTER);root.addView(info,fill());
        new Thread(()->{
            try{
                Vault v=new Vault(getApplicationContext());setup(v);
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed())return;
                    vault=v;ready=true;
                    if(Intent.ACTION_SEND.equals(getIntent().getAction())){
                        String text=getIntent().getStringExtra(Intent.EXTRA_TEXT);
                        if(text!=null&&text.length()<14001){incoming=text;tab=RECEIVE;sharedReceived();}
                    }
                    render();
                });
            }catch(Exception e){runOnUiThread(()->info.setText("تعذّر فتح مخزن مفاتيح أندرويد. أعد فتح التطبيق بعد فتح قفل الهاتف."));}
        }).start();
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);setIntent(intent);
        if(!ready||!Intent.ACTION_SEND.equals(intent.getAction()))return;
        String text=intent.getStringExtra(Intent.EXTRA_TEXT);
        if(text==null||text.length()>14000||job!=null)return;
        incoming=text;tab=RECEIVE;sharedReceived();route=BRIDGE;resend=null;notice="";render();
    }
    @Override public void onStop(){super.onStop();if(job!=null)cancel();}
    @Override public void onBackPressed(){
        if(job!=null){cancel();return;}
        if(tab!=SEND||resend!=null){resend=null;go(SEND);return;}
        super.onBackPressed();
    }
    LinearLayout column(){LinearLayout x=new LinearLayout(this);x.setOrientation(LinearLayout.VERTICAL);return x;}
    LinearLayout row(){LinearLayout x=new LinearLayout(this);x.setGravity(Gravity.CENTER_VERTICAL);return x;}
    LinearLayout.LayoutParams fill(){return new LinearLayout.LayoutParams(-1,-2);}
    LinearLayout.LayoutParams share(int h){return new LinearLayout.LayoutParams(0,h<0?h:px(h),1);}
    void add(LinearLayout p,View v,int margin){
        LinearLayout.LayoutParams lp=fill();lp.topMargin=px(margin);p.addView(v,lp);
    }
    GradientDrawable shape(int bg,int rad,int stroke){
        GradientDrawable d=new GradientDrawable();d.setCornerRadius(px(rad));d.setColor(bg);
        if(stroke!=0)d.setStroke(px(1),stroke);return d;
    }
    TextView label(String s,int sp,int color,boolean bold){
        TextView v=new TextView(this);v.setText(s);v.setTextSize(sp);v.setTextColor(color);v.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        v.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG_RTL);
        v.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
        v.setLineSpacing(px(1),1f);v.setIncludeFontPadding(true);return v;
    }
    TextView button(String s,int bg,int fg,Runnable action){
        TextView v=label(s,15,fg,true);v.setGravity(Gravity.CENTER);v.setMinHeight(px(48));
        v.setPadding(px(8),px(4),px(8),px(4));v.setFocusable(true);
        v.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x4466e7c5),shape(bg,14,0),shape(-1,14,0)));
        v.setOnClickListener(a->action.run());return v;
    }
    TextView primary(String s,Runnable a){return button(s,MINT,INK,a);}
    TextView soft(String s,Runnable a){return button(s,PANEL,MINT,a);}
    LinearLayout card(){
        LinearLayout p=column();p.setBackground(shape(PANEL,21,LINE));p.setPadding(px(16),px(13),px(16),px(15));return p;
    }
    EditText field(String hint,String val,boolean latin,int min,java.util.function.Consumer<String> f){
        EditText e=new EditText(this);
        e.setTextSize(16);e.setTextColor(FG);e.setHintTextColor(0xff85a1b0);e.setHint(hint);e.setText(val);
        e.setMinLines(min);e.setMaxLines(min+2);e.setGravity(Gravity.TOP|Gravity.START);
        e.setBackground(shape(WELL,13,LINE));e.setPadding(px(12),px(11),px(12),px(11));
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(14000)});
        if(latin){e.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);e.setTextDirection(View.TEXT_DIRECTION_LTR);e.setTypeface(Typeface.MONOSPACE);e.setTextSize(14);}
        else e.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG_RTL);
        e.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){f.accept(s.toString());}
            public void afterTextChanged(Editable e){}
        });
        return e;
    }
    void toast(String t){Toast.makeText(this,t,Toast.LENGTH_LONG).show();}
    void hideKeyboard(){((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);}
    void go(int t){tab=t;notice="";if(t!=SEND)resend=null;render();}
    void radioHome(){}
    void render(){
        if(!ready||isFinishing()||isDestroyed())return;
        hideKeyboard();root.removeAllViews();
        LinearLayout header=row();header.setPadding(px(18),px(13),px(18),px(11));
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.mark);header.addView(logo,px(41),px(41));header.setOnClickListener(v->radioHome());
        TextView title=label("‹  الأدوات",19,FG,true);title.setPadding(px(8),0,px(10),0);header.addView(title,share(-2));
        TextView k=soft("مفتاح الغرفة  ‹",this::keys);k.setTextSize(14);header.addView(k,px(121),px(45));
        root.addView(header,fill());
        if(job!=null){k.setEnabled(false);k.setAlpha(.5f);}
        LinearLayout tabs=row();tabs.setPadding(px(18),0,px(18),0);
        String[] names={"إرسال","استقبال","الصندوق"};
        for(int i=0;i<3;i++){
            final int z=i;TextView t=button(names[i],i==tab?0xff193550:BG,i==tab?MINT:MUTED,()->go(z));
            t.setEnabled(job==null);tabs.addView(t,share(45));
        }
        root.addView(tabs,fill());
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout p=column();p.setPadding(px(18),px(8),px(18),px(24));scroll.addView(p,new ScrollView.LayoutParams(-1,-2));
        if(!notice.isEmpty()){
            TextView v=label(notice,14,MINT,true);v.setPadding(px(12),px(10),px(12),px(10));v.setBackground(shape(0xff133942,12,0));add(p,v,7);
        }
        if(tab==BOX){box(p);return;}
        if(job!=null){
            add(p,new Wave(this),24);status=label(job.msg,19,FG,true);status.setGravity(Gravity.CENTER);add(p,status,22);
            TextView tip=label("أبقِ التطبيق مفتوحاً حتى انتهاء العملية.",14,MUTED,false);tip.setGravity(Gravity.CENTER);add(p,tip,12);
            add(p,soft("إيقاف",this::cancel),30);return;
        }
        LinearLayout routes=row();
        for(int i=0;i<3;i++){
            final int z=i;
            TextView r=button(ROUTES[i],BG,i==route?FG:MUTED,()->{route=z;notice="";render();});
            LinearLayout seg=column();seg.addView(r,fill());View line=new View(this);line.setBackgroundColor(i==route?MINT:LINE);seg.addView(line,-1,px(2));routes.addView(seg,share(-2));
        }
        add(p,routes,2);
        String[] heads={"جسر المسافات","رسالة بالنغمات","الشبكة المحلية"};
        String[] sub=tab==SEND?new String[]{
            "مرّر رسالة مشفّرة عبر مسافر أو تطبيق آخر. يمكن للمستلم فتحها بمفتاح الغرفة المشترك.",
            "شغّل الاستقبال أولاً على الهاتف القريب. استعمل صوتاً معتدلاً وأبعد الهاتف عن أذنك.",
            "اربط الهاتفين بنفس شبكة Wi-Fi أو نقطة اتصال. أدخل عنوان الهاتف المستقبِل."}:
            new String[]{"الصق الرسالة المشفّرة أو جزءاً منها. يحتفظ الصندوق بالجزء الأول إلى أن يصل الثاني.",
            "ضع الهاتفين متقاربين في مكان هادئ. الميكروفون يعمل هنا فقط، ولا يُحفظ الصوت.",
            "اربط الهاتفين بنفس الشبكة أو نقطة اتصال، ثم أعطِ المرسل العنوان الظاهر عند الاستقبال."};
        LinearLayout banner=row();
        banner.addView(label(heads[route],21,FG,true),share(-2));banner.addView(new Wave(this),px(110),px(58));
        add(p,banner,6);add(p,label(sub[route],14,MUTED,false),0);
        if(tab==SEND)compose(p);else receive(p);
        TextView info=label("رقم الغرفة  ·  ‎"+Envelope.room(vault.code())+"‎",13,MINT,true);
        info.setGravity(Gravity.CENTER);add(p,info,16);
        TextView how=button("كيف أُعدّ الهاتفين؟",BG,MUTED,this::help);how.setTextSize(14);add(p,how,0);
    }
    void compose(LinearLayout p){
        LinearLayout panel=card();
        if(resend==null){
            TextView count=label("",12,MUTED,false);
            Runnable update=()->{
                int n=draft.trim().getBytes(StandardCharsets.UTF_8).length;
                int max=route==AUDIO?Tones.MAX_TEXT:Envelope.LIMIT;
                count.setText("\u200e"+n+" / "+max+"\u200e بايت"+(route==AUDIO?"   ·   نحو "+(Tones.samples(Envelope.OVERHEAD+n)+Tones.RATE-1)/Tones.RATE+" ث":""));
                count.setTextColor(n>max?SUN:MUTED);
            };
            LinearLayout cap=row();cap.addView(label("نص الرسالة",14,FG,true),share(-2));cap.addView(count);panel.addView(cap,fill());
            EditText msg=field("اكتب هنا…",draft,false,3,s->{draft=s;lastPacket=null;lastText=lastRoom="";update.run();});update.run();add(panel,msg,9);
        }else{
            add(panel,label("إعادة تمرير  ·  ‎"+Envelope.label(resend),17,FG,true),0);
            add(panel,label("ستُنقل الرسالة المشفّرة نفسها دون تغيير مفتاحها.",14,MUTED,false),4);
            add(panel,button("إلغاء التمرير",WELL,MINT,()->{resend=null;render();}),10);
        }
        if(route==WIFI)add(panel,field("192.168.1.20",ip,true,1,s->ip=s),10);
        add(p,panel,14);
        String[] send={"تجهيز الرسالة المشفّرة","تشغيل النغمات","إرسال محلي"};
        add(p,primary(send[route],this::send),13);
        if(route==BRIDGE)add(p,soft("تقسيم إلى ٣ أجزاء  ·  يكفي وصول ٢",()->{byte[] b=seal();if(b!=null)parts(b);}),9);
    }
    void receive(LinearLayout p){
        if(route==BRIDGE){
            add(p,field("MW1.…  /  MWP1.…",incoming,true,4,s->incoming=s),17);
            add(p,primary("استيراد إلى الصندوق",()->{
                try{
                    byte[] b=null;
                    for(String s:Bridge.parse(incoming)){byte[] a=vault.ingest(s);if(a!=null)b=a;}
                    incoming="";finishReceive(b);
                }catch(Exception e){toast("تحقّق من الرمز كاملاً ومن صلاحية الرسالة وتاريخ الهاتف.");}
            }),12);
        }else if(route==AUDIO)add(p,primary("الاستماع لمدة ٥٠ ثانية",this::listen),20);
        else add(p,primary("بدء الاستقبال لمدة دقيقة",this::wifiReceive),20);
        add(p,label("يمكنك الاحتفاظ برسالة مغلقة وتمريرها دون معرفة مفتاح المرسل.",14,MUTED,false),14);
    }
    void box(LinearLayout p){
        List<String> list=vault.items(),pending=vault.pieces();
        LinearLayout line=row();line.addView(label("صندوق الرسائل",20,FG,true),share(-2));
        if(list.size()+pending.size()>0)line.addView(button("مسح الكل",BG,SUN,()->new AlertDialog.Builder(this)
            .setMessage("حذف جميع الرسائل والأجزاء نهائياً من هذا الهاتف؟").setPositiveButton("حذف",(d,i)->{vault.clear();draft="";lastPacket=null;lastText=lastRoom="";notice="";render();}).setNegativeButton("إلغاء",null).show()));
        add(p,line,10);
        add(p,label("تُحفظ آخر ٢٤ رسالة و٢٤ جزءاً محلياً. تنتهي صلاحية الرسائل بعد سبعة أيام من إنشائها.",13,MUTED,false),5);
        if(list.isEmpty()&&pending.isEmpty()){
            add(p,new Wave(this),38);TextView t=label("لا توجد رسائل محفوظة",17,FG,true);t.setGravity(Gravity.CENTER);add(p,t,20);
            add(p,soft("استقبال رسالة",()->go(RECEIVE)),20);
        }
        for(String s:pending){
            LinearLayout a=card();
            add(a,label("بانتظار جزء آخر  ·  "+Bridge.index(s)+" من 3",16,SUN,true),0);
            add(a,label("المجموعة  ‎"+Bridge.partId(s).substring(0,8),13,MUTED,false),5);
            LinearLayout controls=row();controls.addView(button("تمرير الجزء",PANEL,MINT,()->shareToken(s)),share(48));
            controls.addView(button("حذف",PANEL,SUN,()->{vault.remove(s);notice="";render();}),share(48));add(a,controls,6);add(p,a,12);
        }
        for(String s:list){
            byte[] b=Bridge.whole(s);LinearLayout a=card();
            String msg;boolean opened;
            try{msg=Envelope.open(vault.code(),b);opened=true;}catch(Exception e){msg="رسالة مغلقة. أدخل مفتاح الغرفة لقراءتها أو مرّرها كما هي.";opened=false;}
            TextView badge=label((opened?"مفتوحة بمفتاحك":"مفتاح مختلف أو بيانات غير صالحة")+"   ·   ‎"+Envelope.label(b),12,opened?MINT:SUN,true);
            add(a,badge,0);
            TextView text=label(msg,17,FG,false);text.setMaxLines(6);text.setEllipsize(TextUtils.TruncateAt.END);
            final String full=msg;text.setOnClickListener(v->panel("الرسالة",full));add(a,text,8);
            LinearLayout controls=row();
            controls.addView(button("تمرير",PANEL,MINT,()->{resend=b;tab=SEND;route=BRIDGE;notice="";render();}),share(48));
            controls.addView(button("تقسيم",PANEL,BLUE,()->parts(b)),share(48));
            controls.addView(button("حذف",PANEL,SUN,()->{vault.remove(s);notice="";render();}),share(48));
            add(a,controls,4);add(p,a,12);
        }
    }
    void panel(String title,String body){
        TextView msg=label(body,16,FG,false);msg.setPadding(px(20),px(16),px(20),px(12));
        ScrollView sv=new ScrollView(this);sv.addView(msg);sv.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        AlertDialog a=new AlertDialog.Builder(this).setTitle(title).setView(sv).setPositiveButton("تم",null).create();show(a);
    }
    void show(AlertDialog a){
        a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        a.getWindow().setBackgroundDrawable(new android.graphics.drawable.InsetDrawable(shape(0xff101e39,22,LINE),px(10)));
        a.getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        a.show();
    }
    void help(){
        panel("ابدأ بهاتفين","١. افتح «مفتاح الغرفة» على الجهاز الأول. انقل الرمز سرّاً إلى الجهاز الثاني، ثم تأكد من تطابق رقم الغرفة. لا تعطِ المفتاح للوسيط.\n\n٢. جرّب كلمة «سلام». على الهاتف الثاني اختر استقبال ثم نغمات وابدأ الاستماع. على الأول اختر إرسال ثم نغمات وشغّلها.\n\n٣. للمسافات البعيدة اختر «جسر». مرّر الرمز المشفّر بأي وسيلة متاحة، أو وزّع الأجزاء على ثلاثة مسارات. يكفي وصول جزأين مختلفين إلى نفس الهاتف.\n\n٤. لاستعمال هاتف وسيط دون شبكة، استقبل عليه بالنغمات أو Wi-Fi، ثم اختر «تمرير» من الصندوق عندما يقترب من المستلِم.\n\nلا يوجد اتصال عالمي تلقائي. لا يثبت فتح الرسالة هوية مرسلها. هذا نموذج تجريبي للرسائل غير الحساسة.");
    }
    void keys(){
        LinearLayout body=column();body.setPadding(px(20),px(10),px(20),px(6));
        add(body,label("رقم الغرفة  ·  ‎"+Envelope.room(vault.code()),15,MINT,true),0);
        add(body,label("أعطِ الرمز للمستلم وحده عبر وسيلة خاصة. كل شخص يملكه يمكنه القراءة والإرسال.",14,MUTED,false),7);
        TextView secret=label(Envelope.display(vault.code()),17,FG,true);secret.setTypeface(Typeface.MONOSPACE);
        secret.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);secret.setTextDirection(View.TEXT_DIRECTION_LTR);secret.setGravity(Gravity.CENTER);
        secret.setVisibility(View.GONE);
        TextView reveal=soft("عرض أو إخفاء الرمز",()->secret.setVisibility(secret.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));
        add(body,reveal,12);add(body,secret,9);
        add(body,label("للانضمام، اكتب رمز الهاتف الآخر. احتفظ برمزك الحالي أولاً لفتح رسائلك القديمة.",14,MUTED,false),13);
        EditText e=field("XXXX XXXX …", "",true,2,s->{});add(body,e,8);
        ScrollView sv=new ScrollView(this);sv.addView(body);
        AlertDialog a=new AlertDialog.Builder(this).setTitle("مفتاح الغرفة").setView(sv).setNegativeButton("إغلاق",null).create();
        add(body,primary("اعتماد الرمز",()->{
            try{vault.change(e.getText().toString());lastPacket=null;lastText=lastRoom="";a.dismiss();notice="تم تغيير مفتاح الغرفة.";render();}
            catch(IllegalArgumentException bad){e.setError("تحقّق من الحروف والأرقام الـ ٢٨.");}
            catch(Exception err){toast("تعذّر حفظ المفتاح.");}
        }),12);
        add(body,soft("إنشاء مفتاح جديد",()->{
            AlertDialog confirm=new AlertDialog.Builder(this).setMessage("هل احتفظت بالرمز القديم؟ سيُستبدل ولن تفتح رسائله بدونه.")
              .setPositiveButton("إنشاء",(x,y)->{try{vault.change(Envelope.generate());lastPacket=null;lastText=lastRoom="";a.dismiss();render();keys();}catch(Exception ex){toast("تعذّر حفظ المفتاح.");}})
              .setNegativeButton("إلغاء",null).create();show(confirm);
        }),7);
        show(a);
    }
    void shareToken(String token){
        LinearLayout p=column();p.setPadding(px(20),px(6),px(20),px(12));
        add(p,label("هذا النص مشفّر. استورده في «استقبال» ثم «جسر» على الهاتف الآخر. لا ترسل المفتاح معه.",14,MUTED,false),4);
        TextView out=label(token,13,FG,false);out.setTextIsSelectable(true);out.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);out.setTextDirection(View.TEXT_DIRECTION_LTR);
        out.setTypeface(Typeface.MONOSPACE);out.setBackground(shape(WELL,10,LINE));out.setPadding(px(10),px(8),px(10),px(8));
        ScrollView sc=new ScrollView(this);sc.addView(out);p.addView(sc,-1,px(125));
        add(p,primary("مشاركة النص المشفّر",()->{
            Intent intent=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,token);
            startActivity(Intent.createChooser(intent,"تمرير الرمز المشفّر"));
        }),12);
        add(p,soft("نسخ الرمز المشفّر",()->{
            ((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Mawja",token));toast("نُسخ الرمز المشفّر.");
        }),6);
        String name=token.startsWith(Bridge.FULL)?"رسالة كاملة":"الجزء "+Bridge.index(token)+" من 3";
        ScrollView wrap=new ScrollView(this);wrap.addView(p);
        show(new AlertDialog.Builder(this).setTitle(name).setView(wrap).setNegativeButton("إغلاق",null).create());
    }
    void parts(byte[] frame){
        String[] a=Bridge.split(frame);
        LinearLayout p=column();p.setPadding(px(20),px(8),px(20),px(8));
        add(p,label("وزّع الأجزاء على مسارات منفصلة. يكفي أي جزأين مختلفين، ثم يحتاج القارئ إلى المفتاح. التقسيم يفيد عند ضياع أحد الأجزاء.",15,MUTED,false),0);
        for(int i=0;i<3;i++){
            final int j=i;
            add(p,soft("عرض ومشاركة الجزء "+(i+1),()->shareToken(a[j])),9);
        }
        add(p,label("المجموعة  ‎"+Bridge.partId(a[0]).substring(0,8),13,MINT,true),10);
        ScrollView sv=new ScrollView(this);sv.addView(p);
        show(new AlertDialog.Builder(this).setTitle("ثلاثة مسارات").setView(sv).setNegativeButton("إغلاق",null).create());
    }
    byte[] seal(){
        try{
            if(resend!=null){
                if(!Envelope.fresh(resend,Envelope.now())){toast("انتهت صلاحية الرسالة.");return null;}
                return resend;
            }
            String msg=draft.trim();int n=msg.getBytes(StandardCharsets.UTF_8).length;
            if(n==0||n>Envelope.LIMIT){toast("اكتب رسالة بين ١ و٢٠٤٨ بايت.");return null;}
            byte[] b;
            if(lastPacket!=null && lastText.equals(msg) && lastRoom.equals(vault.code()) && Envelope.fresh(lastPacket,Envelope.now()) && vault.items().contains(Bridge.export(lastPacket))){
                b=lastPacket;
            }else{
                b=Envelope.seal(vault.code(),msg,Envelope.now());
                lastPacket=b;lastText=msg;lastRoom=vault.code();
            }
            if(!vault.store(b))throw new IllegalStateException();
            return b;
        }catch(Exception e){toast("تعذّر تجهيز الرسالة.");return null;}
    }
    void send(){
        hideKeyboard();
        if(route==AUDIO){
            int n=resend==null?draft.trim().getBytes(StandardCharsets.UTF_8).length:resend.length-Envelope.OVERHEAD;
            if(n>Tones.MAX_TEXT){toast("حد النغمات ١٦٠ بايت. قصّر النص أو استعمل الجسر.");return;}
        }
        InetAddress target=null;
        if(route==WIFI){try{target=Lan.parse(ip);}catch(Exception e){toast("أدخل عنوان IPv4 محلياً من الهاتف الآخر.");return;}}
        byte[] b=seal();if(b==null)return;
        if(route==BRIDGE)shareToken(Bridge.export(b));
        else if(route==AUDIO){
            if(((android.media.AudioManager)getSystemService(AUDIO_SERVICE)).getStreamVolume(android.media.AudioManager.STREAM_MUSIC)==0){
                toast("ارفع صوت الوسائط قليلاً ثم أعد المحاولة.");return;
            }
            launch("التحضير للبث…",j->{Acoustic.play(b,j);j.end("انتهى بث النغمات. تحقّق من صندوق المستقبِل.",null);});
        }else{
            final InetAddress dest=target;
            launch("الاتصال بالهاتف…",j->{j.lan.send(dest,b);j.end("أكّد الجهاز الآخر حفظ الرسالة. لم يُؤكَّد فتحها.",null);});
        }
    }
    void listen(){
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},17);return;
        }
        launch("تهيئة الميكروفون…",j->{
            byte[] b=Acoustic.record(j);
            if(b==null)j.end("لم تصل نغمات كاملة. قرّب الهاتفين وأعد المحاولة.",null);
            else if(vault.store(b))j.end("",b);
            else j.end("رسالة قديمة أو تاريخ جهاز غير صحيح.",null);
        });
    }
    @Override public void onRequestPermissionsResult(int id,String[] p,int[] r){
        super.onRequestPermissionsResult(id,p,r);
        if(id==17&&tab==RECEIVE&&route==AUDIO){
            if(r.length>0&&r[0]==PackageManager.PERMISSION_GRANTED)listen();
            else toast("استقبال النغمات يحتاج إذن الميكروفون. بقية الخيارات تعمل بدونه.");
        }
    }
    void wifiReceive(){
        new Thread(()->{
            try{
                List<InetAddress> list=Lan.addresses();
                runOnUiThread(()->{
                    if(isFinishing()||isDestroyed()||job!=null||route!=WIFI||tab!=RECEIVE)return;
                    if(list.isEmpty()){toast("اتصل بشبكة Wi-Fi أو شغّل نقطة اتصال ثم أعد المحاولة.");return;}
                    if(list.size()==1){waitOn(list.get(0));return;}
                    String[] labels=new String[list.size()];
                    for(int i=0;i<labels.length;i++)labels[i]=list.get(i).getHostAddress();
                    show(new AlertDialog.Builder(this).setTitle("اختر عنوان شبكة Wi-Fi").setItems(labels,(d,i)->waitOn(list.get(i))).create());
                });
            }catch(Exception e){runOnUiThread(()->toast("تعذّر قراءة عنوان الشبكة."));}
        }).start();
    }
    void waitOn(InetAddress a){
        launch("بانتظار رسالة على\n‎"+a.getHostAddress()+"‎",j->{
            byte[] b=j.lan.receive(a,vault::store);j.end("",b);
        });
    }
    void finishReceive(byte[] b){
        tab=BOX;resend=null;
        if(b==null)notice="حُفظ الجزء. استورد جزءاً مختلفاً من نفس المجموعة.";
        else{
            try{Envelope.open(vault.code(),b);notice="وصلت الرسالة وفُتحت بمفتاح الغرفة.";}
            catch(Exception e){notice="وصلت رسالة مغلقة. يمكنك تمريرها أو تغيير المفتاح.";}
        }
        render();
    }
    interface Operation{void run(Job j)throws Exception;}
    void launch(String msg,Operation task){
        if(job!=null)return;notice="";
        Job j=new Job();j.msg=msg;job=j;root.setKeepScreenOn(true);render();
        new Thread(()->{
            try{task.run(j);}catch(Exception e){
                j.end(route==AUDIO?"تعذّر استخدام الصوت. تأكد من الإذن وتوفّر الميكروفون.":"تعذّر النقل. راجع العنوان، واتصال الهاتفين، ووقت الاستقبال.",null);
            }
        }).start();
    }
    void cancel(){
        Job j=job;if(j==null)return;job=null;root.setKeepScreenOn(false);
        new Thread(j.lan::close).start();notice="توقّف النقل.";render();
    }
    final class Job implements Acoustic.Session{
        final Lan lan=new Lan();String msg;
        public boolean active(){return job==this;}
        public void status(String s){runOnUiThread(()->{if(active()){msg=s;status.setText(s);}});}
        void end(String text,byte[] result){
            lan.close();
            runOnUiThread(()->{
                if(!active())return;job=null;root.setKeepScreenOn(false);
                if(result!=null)finishReceive(result);else{notice=text;render();}
            });
        }
    }
    final class Wave extends View{
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Wave(Context c){super(c);setMinimumHeight(px(82));}
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight(),mid=h*.5f;
            paint.setStrokeCap(Paint.Cap.ROUND);
            int n=Math.max(22,(int)(w/px(4)));
            paint.setStrokeWidth(Math.max(2f,w/n*.55f));
            for(int i=0;i<n;i++){
                double x=(i+.5)/n;
                double mod=job==null?0:SystemClock.uptimeMillis()*.004;
                double burst=Math.pow(Math.sin(Math.PI*x),1.2)*(.42+.58*Math.cos(9*x+mod)*Math.cos(9*x+mod));
                float y=(float)(h*(.024+.37*burst*(.7+.3*Math.cos(51*x-mod))));
                paint.setColor(i<n*.54?MINT:BLUE);paint.setAlpha((int)(100+155*Math.sin(Math.PI*x)));
                c.drawLine((float)(x*w),mid-y,(float)(x*w),mid+y,paint);
            }
            if(job!=null)postInvalidateDelayed(55);
        }
    }
}
