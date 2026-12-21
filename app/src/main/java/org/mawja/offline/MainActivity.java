package org.mawja.offline;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.AudioManager;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import org.json.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.text.SimpleDateFormat;

public final class MainActivity extends RadioActivity {
    static final int START=0,HOME=1,SEARCH=2,FRIENDS=3,PROFILE=4,TOOLS=5,CHAT=6,CALL=7,EDIT=8;
    static final int HOT=0xffff9b98,GOLD=0xffffce86;
    final Handler ui=new Handler(Looper.getMainLooper());
    final ExecutorService pool=Executors.newFixedThreadPool(3);
    final Map<String,Identity.Card> results=new LinkedHashMap<>();
    final Map<String,InetAddress> nearby=new ConcurrentHashMap<>();
    final Map<String,String> drafts=new HashMap<>();
    final Relay relay=new Relay(new Relay.PublicEndpoint());
    int page=START,avatar=0;
    String pendingCard="",username="",nickname="",query="",searchInfo="",alert="",info="",callText="",callId="",offer="";
    Typeface normal,heavy;Book book;LinearLayout body,matches,conversation;
    EditText chatInput;TextView feedback,number;Book.User target;
    Beacon beacon;
    boolean active,searching,busy,polling,netFail,sending,muted,loud,ringing,joined,allowAudio;
    long lastPoll=0,connectedTime;
    int failures;
    Voice voice;
    AudioManager audio;
    int previousAudio;boolean previousSpeaker,changedAudio;
    @Override public void onCreate(Bundle b){
        normal=Typeface.createFromAsset(getAssets(),"IBMPlexSansArabic-Medium.ttf");
        heavy=Typeface.createFromAsset(getAssets(),"IBMPlexSansArabic-Bold.ttf");
        super.onCreate(b);audio=(AudioManager)getSystemService(AUDIO_SERVICE);
    }
    @Override void setup(Vault v)throws Exception{
        book=new Book(getApplicationContext(),v);
        if(book.me!=null)page=HOME;
    }
    @Override void sharedReceived(){
        if(page==CALL)return;
        if(incoming.startsWith("MWC2.")){
            pendingCard=incoming.trim();incoming="";
            if(book.me!=null){query=pendingCard;pendingCard="";page=SEARCH;}
            return;
        }
        page=TOOLS;
    }
    @Override protected void onStart(){super.onStart();active=true;if(ready)connect();}
    @Override public void onStop(){
        active=false;ui.removeCallbacks(sync);
        if(page==CALL&&!isChangingConfigurations())hang("توقفت المكالمة عند مغادرة التطبيق.",true);
        stopLocal();super.onStop();
    }
    @Override protected void onDestroy(){ui.removeCallbacksAndMessages(null);pool.shutdown();super.onDestroy();}
    @Override public void onBackPressed(){
        if(job!=null){cancel();return;}
        if(page==CALL){hang("انتهت المكالمة.",true);return;}
        if(page==TOOLS&&resend!=null){resend=null;render();return;}
        if(page==START||page==HOME){finish();return;}
        nav(page==CHAT?FRIENDS:page==EDIT?PROFILE:book.me==null?START:HOME);
    }
    @Override void radioHome(){if(job==null)nav(book.me==null?START:HOME);}
    @Override TextView label(String s,int sp,int col,boolean bold){
        TextView t=super.label(s,sp,col,bold);t.setTypeface(bold?heavy:normal);t.setIncludeFontPadding(false);t.setLineSpacing(px(1),1.04f);return t;
    }
    @Override TextView primary(String title,Runnable r){
        TextView t=button(title,MINT,0xff042b2b,r);
        GradientDrawable g=shape(MINT,15,0);g.setColors(new int[]{0xff64d4f6,0xff74f3ce});g.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        t.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x55ffffff),g,null));
        t.setMinHeight(px(51));t.setTextSize(16);return t;
    }
    @Override EditText field(String h,String v,boolean latin,int n,java.util.function.Consumer<String> f){
        EditText e=super.field(h,v,latin,n,f);e.setTypeface(normal);e.setMinHeight(px(51));e.setTextSize(16);
        if(n==1){e.setSingleLine(true);e.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);}
        e.setOnFocusChangeListener((a,on)->a.setBackground(shape(WELL,14,on?MINT:LINE)));
        return e;
    }
    void nav(int p){page=p;alert="";info="";notice="";if(p==SEARCH){query="";searchInfo="";results.clear();}
        if(p==EDIT){nickname=book.me.name;username=book.me.user;avatar=book.me.icon;}
        if(p==TOOLS){tab=SEND;route=BRIDGE;resend=null;}
        render();
    }
    void chip(LinearLayout p,String text,int col,int gap){
        TextView t=label(text,13,col,false);t.setPadding(px(12),px(10),px(12),px(10));t.setBackground(shape(0xff152d42,14,0));
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);add(p,t,gap);
    }
    void click(View v,String hint,Runnable fn){v.setFocusable(true);v.setClickable(true);v.setContentDescription(hint);v.setOnClickListener(x->fn.run());}
    void pad(View v,int x,int y){v.setPadding(px(x),px(y),px(x),px(y));}
    View symbol(int i,int col){return new Art(this,i,col);}
    View roundIcon(int i,int col,String desc,Runnable fn){
        FrameLayout f=new FrameLayout(this);f.setBackground(shape(PANEL,17,LINE));
        f.addView(symbol(i,col),new FrameLayout.LayoutParams(px(25),px(25),Gravity.CENTER));click(f,desc,fn);return f;
    }
    LinearLayout.LayoutParams fixed(int a,int b){return new LinearLayout.LayoutParams(px(a),px(b));}
    LinearLayout.LayoutParams gap(int w,int h,int start){LinearLayout.LayoutParams lp=fixed(w,h);lp.setMarginStart(px(start));return lp;}
    void hero(String title,String subtitle,boolean small){
        FrameLayout box=new FrameLayout(this);box.setBackground(shape(PANEL,22,0));box.setClipToOutline(true);
        box.addView(symbol(Art.SCENE,0),new FrameLayout.LayoutParams(-1,-1));
        LinearLayout words=column();words.setGravity(Gravity.CENTER_VERTICAL);pad(words,15,6);
        TextView a=label(title,small?21:24,FG,true);a.setMaxLines(2);a.setEllipsize(TextUtils.TruncateAt.END);words.addView(a,fill());
        TextView b=label(subtitle,13,0xffc6e2ee,false);b.setMaxLines(3);b.setEllipsize(TextUtils.TruncateAt.END);add(words,b,3);
        FrameLayout.LayoutParams side=new FrameLayout.LayoutParams((int)((getResources().getDisplayMetrics().widthPixels-px(36))*.55f),-1,Gravity.RIGHT);
        box.addView(words,side);LinearLayout.LayoutParams size=fill();size.height=px(small?115:143);size.topMargin=px(5);body.addView(box,size);
    }
    void section(String title){add(body,label(title,18,FG,true),17);}
    void showFeedback(){feedback=label(info,14,GOLD,false);feedback.setVisibility(info.isEmpty()?View.GONE:View.VISIBLE);feedback.setAccessibilityLiveRegion(1);add(body,feedback,8);}
    void tell(String s){info=s;if(feedback!=null){feedback.setText(s);feedback.setVisibility(s.isEmpty()?View.GONE:View.VISIBLE);}else toast(s);}
    LinearLayout content(){
        scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.setFillViewport(true);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout b=column();b.setPadding(px(18),px(3),px(18),px(22));scroll.addView(b,new ScrollView.LayoutParams(-1,-2));return b;
    }
    void top(){
        LinearLayout line=row();pad(line,18,11);
        if(page==CHAT||page==EDIT||page==CALL){
            line.addView(roundIcon(Art.BACK,FG,"رجوع",this::onBackPressed),fixed(46,46));
            TextView a=label(page==EDIT?"تعديل الحساب":page==CALL?"مكالمة صوتية":target.card.name,19,FG,true);
            a.setMaxLines(1);a.setEllipsize(TextUtils.TruncateAt.END);pad(a,10,0);line.addView(a,share(-2));
            if(page==CHAT)line.addView(roundIcon(Art.PHONE,MINT,"بدء مكالمة صوتية",this::placeCall),fixed(48,48));
        }else{
            ImageView mark=new ImageView(this);mark.setImageResource(R.drawable.mark);line.addView(mark,fixed(40,40));
            TextView brand=label("موجة",23,FG,true);pad(brand,9,0);line.addView(brand,share(-2));
            if(page==START){TextView guest=button("دخول كضيف",PANEL,MINT,()->nav(TOOLS));guest.setTextSize(13);line.addView(guest,fixed(107,46));}
            else{
                String s=!book.network?(book.local?"قريب":"على الجهاز"):netFail?"تعذّر الربط":book.me.available(Envelope.now())?"ظاهر بالبحث":"الإنترنت مفعّل";
                TextView mode=label(s,12,netFail?GOLD:MINT,true);pad(mode,9,6);mode.setBackground(shape(0xff123140,16,0));click(mode,s+"، إعدادات الاتصال",()->nav(PROFILE));line.addView(mode);
                View av=symbol(book.me.icon,MINT);click(av,"حسابي",()->nav(PROFILE));line.addView(av,gap(44,44,10));
            }
        }root.addView(line,fill());
    }
    void bottom(){
        LinearLayout bar=row();bar.setBackgroundColor(0xff0c1930);bar.setPadding(px(4),px(7),px(4),px(7));
        int[] pages={HOME,SEARCH,FRIENDS,TOOLS,PROFILE};int[] icons={Art.HOME,Art.FIND,Art.CHAT,Art.RADIO,Art.PERSON};
        String[] titles={"الرئيسية","بحث","الرسائل","الأدوات","حسابي"};
        for(int i=0;i<5;i++){
            final int id=pages[i];LinearLayout item=column();item.setGravity(Gravity.CENTER);int col=page==id?MINT:MUTED;
            if(page==id)item.setBackground(shape(0xff15344b,16,0));
            item.addView(symbol(icons[i],col),fixed(24,24));
            String title=titles[i]+(id==FRIENDS&&book.unread()>0?" "+book.unread():"");
            TextView text=label(title,12,col,true);text.setGravity(Gravity.CENTER);text.setMaxLines(1);item.addView(text,fill());
            click(item,title,()->nav(id));item.setSelected(page==id);bar.addView(item,share(55));
        }root.addView(bar,fill());
    }
    boolean initialized=false;
    @Override void render(){
        if(!ready||isFinishing()||isDestroyed())return;
        if(!initialized){initialized=true;connect();}
        feedback=null;chatInput=null;matches=null;conversation=null;
        if(page==TOOLS){super.render();if(book.me!=null&&job==null)bottom();return;}
        hideKeyboard();root.removeAllViews();top();body=content();
        if(!alert.isEmpty())chip(body,alert,MINT,6);
        switch(page){
            case START:case EDIT:registration();break;
            case HOME:home();break;
            case SEARCH:search();break;
            case FRIENDS:friends();break;
            case PROFILE:profile();break;
            case CHAT:chat();break;
            case CALL:callPage();break;
        }
        if(page>=HOME&&page<=PROFILE)bottom();
        body.setAlpha(.7f);body.animate().alpha(1).setDuration(160).start();
    }
    void registration(){
        if(page==START)hero("مرحباً بك","أنشئ هويتك بلا رقم هاتف أو بريد.",false);
        section("اختر شارتك");
        LinearLayout icons=row();View[] badges=new View[6];
        for(int i=0;i<6;i++){
            int idx=i;FrameLayout box=new FrameLayout(this);badges[i]=box;
            box.addView(symbol(i,MINT),new FrameLayout.LayoutParams(px(38),px(38),Gravity.CENTER));
            click(box,Art.NAMES[i],()->{avatar=idx;highlight(badges);});icons.addView(box,share(50));
        }
        highlight(badges);add(body,icons,7);
        add(body,label("اسم العرض",14,FG,true),12);
        EditText first=field("مثلاً، أنس",nickname,false,1,s->nickname=s);add(body,first,5);
        add(body,label("اسم المستخدم",14,FG,true),10);
        EditText second=field("@anas_wave",username,true,1,s->username=s);add(body,second,5);
        second.setEnabled(page==START);
        first.setImeOptions(EditorInfo.IME_ACTION_NEXT);first.setOnEditorActionListener((v,i,e)->{second.requestFocus();return true;});
        add(body,label(page==EDIT?"يبقى اسم المستخدم والبصمة ثابتين.":"من 3 إلى 20 حرفاً إنجليزياً أو رقماً أو _ ويبدأ بحرف.",12,MUTED,false),5);
        showFeedback();add(body,primary(page==START?"إنشاء حسابي":"حفظ التغييرات",this::register),14);
        if(page==START)add(body,soft("استرجاع حساب محفوظ",this::restoreFile),7);
        add(body,label("حسابك على هذا الجهاز. احفظ نسخة استرجاع قبل حذف التطبيق. الظهور للعامة اختياري.",13,MUTED,false),10);
    }
    void highlight(View[] buttons){
        for(int i=0;i<6;i++){buttons[i].setSelected(avatar==i);buttons[i].setBackground(avatar==i?shape(PANEL,15,MINT):null);}
    }
    void register(){
        if(busy)return;
        final String name=nickname.trim(),h=Identity.handle(username);final int icon=avatar;final boolean edit=book.me!=null;
        if(!Identity.validName(name)){tell("اكتب اسماً من 1 إلى 29 حرفاً دون رموز خاصة.");return;}
        if(!Identity.validHandle(h)){tell("جرّب اسماً مثل anas_wave. استعمل حروفاً إنجليزية وابدأ بحرف.");return;}
        hideKeyboard();busy=true;tell("جارٍ حفظ الحساب على الهاتف…");
        pool.execute(()->{
            try{
                Identity pair=edit?book.identity:Identity.make();Identity.Card card=pair.profile(name,h,icon,0);
                ui.post(()->{if(isDestroyed())return;busy=false;book.identity=pair;book.me=card;book.renew=false;book.save();
                    page=edit?PROFILE:HOME;info="";alert=edit?"حُفظ التعديل. أعد نشر بطاقتك إذا رغبت في تحديث البحث.":"حسابك جاهز. اختر من يستطيع العثور عليك.";
                    if(!pendingCard.isEmpty()){query=pendingCard;pendingCard="";page=SEARCH;}
                    stopLocal();connect();render();});
            }catch(Exception e){ui.post(()->{busy=false;tell("تعذّر إعداد الحساب. حاول مجدداً.");});}
        });
    }
    void option(LinearLayout p,int icon,String title,String desc,Runnable action){
        LinearLayout box=row();pad(box,13,13);box.setBackground(shape(PANEL,18,LINE));
        FrameLayout iconBox=new FrameLayout(this);iconBox.setBackground(shape(0xff19354f,14,0));iconBox.addView(symbol(icon,MINT),new FrameLayout.LayoutParams(px(25),px(25),Gravity.CENTER));box.addView(iconBox,fixed(43,43));
        LinearLayout words=column();pad(words,10,0);add(words,label(title,16,FG,true),0);add(words,label(desc,13,MUTED,false),2);box.addView(words,share(-2));
        View arrow=symbol(Art.BACK,MUTED);arrow.setScaleX(-1);box.addView(arrow,fixed(17,17));click(box,title+"، "+desc,action);add(p,box,10);
    }
    void home(){
        hero("أهلاً، "+book.me.name,"‎@"+book.me.user+"‎",false);
        TextView searchBox=button("ابحث عن شخص بالاسم",PANEL,MINT,()->nav(SEARCH));searchBox.setBackground(shape(PANEL,16,LINE));add(body,searchBox,13);
        if(book.unread()>0)option(body,Art.CHAT,"لديك "+book.unread()+" من التنبيهات","راجع الطلبات والرسائل",()->nav(FRIENDS));
        section("ابدأ التواصل");
        if(!book.me.available(Envelope.now())||!book.network)option(body,Art.COMPASS,"الظهور في البحث","شارك اسمك لمدة تصل إلى 12 ساعة",this::publish);
        option(body,Art.FIND,"اكتشف القريبين","على شبكة Wi-Fi نفسها، دون إنترنت",()->{nav(SEARCH);near();});
        option(body,Art.SHARE,"شارك بطاقتك","أضف شخصاً بالبطاقة دون نشر اسمك",this::shareCard);
        option(body,Art.RADIO,"أدوات موجة","النغمات والجسر وصندوق الرسائل المشفّرة",()->nav(TOOLS));
    }
    void profile(){
        LinearLayout card=card(),line=row();
        line.addView(symbol(book.me.icon,0),fixed(62,62));LinearLayout names=column();pad(names,12,0);
        add(names,label(book.me.name,20,FG,true),0);add(names,label("‎@"+book.me.user,15,MINT,true),3);line.addView(names,share(-2));
        card.addView(line,fill());add(card,label("بصمتك  ·  ‎"+book.me.shortId(),13,MUTED,false),8);
        LinearLayout pair=row();pair.addView(button("تعديل",WELL,FG,()->nav(EDIT)),share(48));pair.addView(button("مشاركة البطاقة",PANEL,MINT,this::shareCard),share(48));add(card,pair,10);add(body,card,8);
        section("من يستطيع الوصول إليك؟");
        String when=book.me.available(Envelope.now())?"تنتهي البطاقة نحو "+stamp(book.me.published+Identity.WINDOW):"متاح اختيارياً لمدة 12 ساعة";
        option(body,Art.COMPASS,"نشر بطاقة البحث",when,this::publish);
        if(book.renew)option(body,Art.COMPASS,"إيقاف التجديد التلقائي","تبقى البطاقة السابقة حتى انتهاء مدتها",()->{book.renew=false;book.save();render();});
        option(body,Art.CHAT,book.network?"إيقاف اتصال الإنترنت":"تفعيل اتصال الإنترنت","لتلقّي طلبات ورسائل الإنترنت والتطبيق مفتوح",this::toggleNetwork);
        option(body,Art.RADIO,book.local?"إيقاف الظهور القريب":"تفعيل الظهور القريب","يعرض بطاقتك لمن على نفس شبكة Wi-Fi",this::toggleLocal);
        option(body,Art.SHIELD,"حفظ نسخة استرجاع","انقل هويتك وأصدقاءك بملف مشفّر ورمز منفصل",this::backup);
        option(body,Art.SHIELD,"الأمان وحدود الاستخدام","الخصوصية، تكلفة الخدمة، المكالمات والتراخيص",this::safety);
        for(Book.User u:book.users.values())if(u.state==Book.BLOCKED)option(body,Art.PERSON,"رفع الحظر عن @"+u.card.user,u.card.shortId(),()->{book.users.remove(u.card.id);book.save();render();});
        showFeedback();
    }
    void safety(){panel("بياناتك واتصالك","تُحمى بيانات الحساب ومحتوى المحادثات بمفتاح على الجهاز. تحقق من البصمة عبر وسيلة موثوقة قبل قبول أي شخص، فالاسم قابل للتكرار.\n\nالبحث البعيد مؤقت عبر ntfy.sh، ويمكن تخمين اسم البحث. يستطيع من يراقب القناة رؤية بيانات البطاقة والتوقيت والاتصال، وقد تُنسخ البطاقة العامة. لا يعني إيقاف الإنترنت حذف المنشورات السابقة.\n\nيمكن أن تتغير حدود الخدمة المجانية. تتطلب مكالمة الإنترنت اتصالاً مباشراً وتستعمل خادم STUN من Google، وقد تكشف عنوان الشبكة للطرف الآخر. لا يوجد خادم TURN مدفوع. لا تستخدم النموذج للطوارئ أو الأسرار.\n\nتراخيص WebRTC وIBM Plex متاحة في مجلد assets داخل الحزمة.");}
    void confirm(String heading,String bodyText,String yes,Runnable accept){
        TextView t=label(bodyText,15,FG,false);pad(t,21,15);ScrollView sc=new ScrollView(this);sc.addView(t);
        show(new AlertDialog.Builder(this).setTitle(heading).setView(sc).setPositiveButton(yes,(d,i)->accept.run()).setNegativeButton("إلغاء",null).create());
    }
    void shareCard(){
        String token=book.me.token;
        confirm("بطاقة التواصل","تحتوي على اسمك وشارتك ومفاتيحك العامة. أرسلها لمن تسمح له بطلب التواصل. يستطيع المستلم لصقها في البحث. لا تتضمن مفاتيحك الخاصة.","مشاركة",()->{
            Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,token);
            startActivity(Intent.createChooser(i,"مشاركة بطاقة موجة"));
        });
    }
    void search(){
        hero("اعثر على شخص","باسم المستخدم الكامل أو ببطاقة موجة.",true);
        EditText q=field("اسم المستخدم أو بطاقة موجة",query,false,1,s->{query=s;searchInfo="";updateMatches();});
        q.setImeOptions(EditorInfo.IME_ACTION_SEARCH);q.setOnEditorActionListener((v,i,e)->{onlineLookup();return true;});
        add(body,q,12);
        LinearLayout line=row();line.addView(primary("بحث بالاسم",this::onlineLookup),share(51));View gap=new View(this);line.addView(gap,px(9),1);
        line.addView(soft("قريب منّي",this::near),share(51));add(body,line,10);
        showFeedback();matches=column();add(body,matches,2);updateMatches();
        if(query.startsWith("MWC2."))ui.post(()->{if(page==SEARCH&&query.startsWith("MWC2."))onlineLookup();});
    }
    void updateMatches(){
        if(matches==null||page!=SEARCH)return;matches.removeAllViews();
        LinkedHashMap<String,Identity.Card> all=new LinkedHashMap<>(results);
        for(Book.User u:book.users.values())if(u.state!=Book.BLOCKED)all.put(u.card.id,u.card);
        if(!searchInfo.isEmpty())chip(matches,searchInfo,MINT,9);
        int count=0;
        for(Identity.Card c:all.values()){
            if(c.id.equals(book.me.id)||!c.matches(query)||book.get(c).state==Book.BLOCKED)continue;
            if(count++>=40)break;
            contact(matches,book.get(c));
        }
        if(count==0&&searchInfo.isEmpty())add(matches,label(query.isEmpty()?"ابحث محلياً أثناء الكتابة. للبحث عبر الإنترنت اكتب اسم المستخدم كاملاً واضغط «بحث بالاسم».":"لا يوجد تطابق محفوظ. جرّب البحث عبر الإنترنت أو الأجهزة القريبة.",14,MUTED,false),15);
    }
    void onlineLookup(){
        if(searching)return;hideKeyboard();
        String term=query.trim();
        if(term.startsWith("MWC2.")){
            try{
                Identity.Card c=new Identity.Card(term);if(c.id.equals(book.me.id)){tell("هذه بطاقتك أنت.");return;}
                results.put(c.id,c);query=c.user;info="";render();
            }catch(Exception e){tell("هذه البطاقة غير مكتملة أو لم يصح توقيعها.");}return;
        }
        final String h=Identity.handle(term);
        if(!Identity.validHandle(h)){tell("أدخل اسم المستخدم كاملاً مثل @anas_wave.");return;}
        if(!book.network){askNetwork(this::onlineLookup);return;}
        searching=true;tell("جارٍ البحث عبر الإنترنت…");
        pool.execute(()->{
            try{
                List<Identity.Card> cards=relay.find(h);
                ui.post(()->{
                    searching=false;if(isDestroyed()||page!=SEARCH||!book.network||!Identity.handle(query).equals(h))return;
                    tell("");results.clear();for(Identity.Card c:cards)if(!c.id.equals(book.me.id))results.put(c.id,c);
                    searchInfo=results.isEmpty()?"لم نجد بطاقة عامة نشطة لهذا الاسم. اطلب من صاحبها نشرها أو مشاركتها معك.":"تحقّق من بصمة صاحب الحساب. الأسماء قد تتكرر.";updateMatches();
                });
            }catch(Exception e){ui.post(()->{searching=false;if(page==SEARCH)tell(error(e));});}
        });
    }
    void contact(LinearLayout p,Book.User user){
        Identity.Card c=user.card;LinearLayout cell=card(),r=row();r.addView(symbol(c.icon,MINT),fixed(46,46));LinearLayout names=column();pad(names,9,0);
        add(names,label(c.name,16,FG,true),0);add(names,label("‎@"+c.user,14,MINT,false),2);r.addView(names,share(-2));
        TextView t=label(user.unread>0?""+user.unread:nearby.containsKey(c.id)?"قريب":"",13,GOLD,true);r.addView(t);
        cell.addView(r,fill());add(cell,label("بصمة  ‎"+c.shortId(),12,MUTED,false),6);
        LinearLayout actions=row();
        if(user.state==Book.FRIEND){
            actions.addView(button("محادثة",WELL,MINT,()->openChat(user)),share(48));
            actions.addView(button("اتصال صوتي",PANEL,BLUE,()->{target=user;placeCall();}),share(48));
        }else if(user.state==Book.REQUEST){
            actions.addView(button("قبول الطلب",WELL,MINT,()->accept(user)),share(48));
            actions.addView(button("حظر",PANEL,HOT,()->block(user)),share(48));
        }else if(user.state==Book.SENT){
            actions.addView(button("بانتظار الموافقة",WELL,MUTED,()->toast("ألغِ الطلب محلياً إن أردت إعادة المحاولة.")),share(48));
            actions.addView(button("إلغاء محلي",PANEL,GOLD,()->{book.users.remove(user.card.id);book.save();render();}),share(48));
        }else actions.addView(button("طلب تواصل",WELL,MINT,()->invite(user)),share(48));
        add(cell,actions,9);add(p,cell,11);
    }
    void invite(Book.User u){
        confirm("طلب تواصل مع "+u.card.name,"تحقّق من البصمة ‎"+u.card.shortId()+"‎ قبل المتابعة. تصل بطاقتك لهذا الشخص مع الطلب. انتظر موافقته قبل إرسال الرسائل أو الاتصال.","إرسال الطلب",()->{
            if(u.state!=Book.NONE)return;
            transmit(u,Identity.ASK,"",()->{book.set(u,Book.SENT);alert="أُرسل الطلب. بانتظار موافقة الطرف الآخر.";render();});
        });
    }
    void accept(Book.User u){
        confirm("تأكيد البصمة","توافق على تلقّي رسائل ومكالمات من الحساب ذي البصمة ‎"+u.card.shortId()+"‎. قارنها مع صاحبها قبل القبول.","قبول",()->{
            transmit(u,Identity.ALLOW,"",()->{book.set(u,Book.FRIEND);openChat(u);});
        });
    }
    void block(Book.User u){
        confirm("حظر الحساب","ستتجاهل موجة الرسائل والطلبات الواردة من هذه البصمة. يمكنك إلغاء الحظر من حسابي.","حظر",()->{
            u.unread=0;book.set(u,Book.BLOCKED);nav(FRIENDS);
        });
    }
    void friends(){
        hero("الرسائل","طلبات التواصل ومحادثاتك الخاصة",true);
        showFeedback();
        List<Book.User> users=new ArrayList<>(book.users.values());
        users.sort((a,b)->Long.compare(b.touched,a.touched));
        int shown=0;
        for(int state:new int[]{Book.REQUEST,Book.FRIEND,Book.SENT}){
            int n=0;
            for(Book.User u:users)if(u.state==state){
                if(n++==0)section(state==Book.REQUEST?"طلبات واردة":state==Book.SENT?"طلبات مرسلة":"أصدقاؤك");
                shown++;contact(body,u);
            }
        }
        if(shown==0)chip(body,"هنا ستظهر الطلبات الجديدة. ابحث عن صديق وأرسل له طلب تواصل.",MUTED,14);
        add(body,primary("البحث عن صديق",()->nav(SEARCH)),14);
        if(book.network)add(body,soft("تحديث الوارد",()->{lastPoll=0;poll();tell("يتم فحص الوارد أثناء فتح التطبيق.");}),10);
    }
    String stamp(long sec){return new SimpleDateFormat("HH:mm",Locale.ROOT).format(new Date(sec*1000L));}
    void openChat(Book.User u){
        target=u;u.unread=0;book.save();nav(CHAT);
    }
    void chat(){
        Identity.Card c=target.card;
        TextView sub=label("‎@"+c.user+"   ·   "+c.shortId()+"   ·   "+(nearby.containsKey(c.id)?"Wi-Fi":"عبر الإنترنت"),13,MINT,true);
        pad(sub,4,6);add(body,sub,0);
        add(body,button("خيارات المحادثة",PANEL,MUTED,()->{
            Book.User current=target;
            show(new AlertDialog.Builder(this).setTitle("المحادثة").setItems(new String[]{"عرض البصمة الكاملة","حذف الرسائل من هاتفي","حظر"},(d,i)->{
                if(i==0)panel("قارن البصمة الكاملة",current.card.id);
                if(i==1)confirm("مسح السجل","سيُحذف سجل هذه المحادثة على هذا الهاتف.","حذف",()->{current.lines=new JSONArray();book.save();render();});
                if(i==2)block(current);
            }).create());
        }),4);
        conversation=column();add(body,conversation,11);showFeedback();
        LinearLayout bottom=row();pad(bottom,12,9);bottom.setBackgroundColor(PANEL);
        chatInput=field("اكتب رسالة…",drafts.getOrDefault(c.id,""),false,1,s->drafts.put(c.id,s));
        chatInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1000)});
        chatInput.setImeOptions(EditorInfo.IME_ACTION_SEND);chatInput.setOnEditorActionListener((v,i,e)->{sendChat();return true;});
        bottom.addView(chatInput,share(-2));bottom.addView(roundIcon(Art.SEND,MINT,"إرسال الرسالة",this::sendChat),gap(52,52,7));root.addView(bottom,fill());
        messages();
    }
    void messages(){
        if(page!=CHAT||conversation==null)return;conversation.removeAllViews();
        if(target.lines.length()==0)chip(conversation,"أنتما الآن على اتصال. تبقى آخر 80 رسالة على جهازك. افتحا موجة معاً للمكالمات.",MUTED,4);
        for(int i=0;i<target.lines.length();i++){
            JSONObject j=target.lines.optJSONObject(i);
            boolean mine=j.optBoolean("mine");
            LinearLayout bubble=column();pad(bubble,13,8);bubble.setBackground(shape(mine?0xff14494f:PANEL,17,0));
            TextView msg=label(j.optString("msg"),16,FG,false);msg.setTextIsSelectable(true);
            add(bubble,msg,0);add(bubble,label(stamp(j.optLong("at"))+(mine?"  ·  أُرسلت":""),12,mine?MINT:MUTED,false),3);
            LinearLayout.LayoutParams params=fill();params.topMargin=px(7);
            if(mine)params.setMarginEnd(px(45));else params.setMarginStart(px(45));conversation.addView(bubble,params);
        }
        scroll.post(()->{if(page==CHAT)scroll.fullScroll(View.FOCUS_DOWN);});
    }
    void sendChat(){
        if(sending||target==null||chatInput==null)return;
        final String msg=chatInput.getText().toString().trim();if(msg.isEmpty())return;
        if(Identity.bytes(msg).length>1800){tell("الرسالة طويلة. قصّر النص وأعد المحاولة.");return;}
        final Book.User u=target;
        transmit(u,Identity.TEXT,msg,()->{
            u.line(true,msg,Envelope.now());book.save();
            if(drafts.getOrDefault(u.card.id,"").trim().equals(msg)){
                drafts.remove(u.card.id);if(page==CHAT&&target==u&&chatInput!=null)chatInput.setText("");
            }
            if(page==CHAT&&target==u){tell("");messages();}
        });
    }
    void askNetwork(Runnable after){
        confirm("الاتصال عبر الإنترنت","تستخدم موجة خدمة ntfy.sh العامة لفحص الوارد وطلبات البحث. اسم البحث قابل للتخمين. قد تظهر بطاقة المرسل والتوقيت للخدمة، ومحتوى المحادثة مشفّر. لا تُنشر بطاقتك في البحث إلا بإذنك. توجد حدود مجانية وتكلفة بياناتك المعتادة.","تفعيل",()->{
            book.network=true;book.save();connect();after.run();
        });
    }
    void toggleNetwork(){
        if(book.network){
            book.network=false;book.renew=false;book.save();netFail=false;ui.removeCallbacks(sync);results.clear();
            alert="توقّف الاتصال بالإنترنت. قد تبقى البطاقة المنشورة متاحة حتى انتهاء المدة.";render();
        }else askNetwork(this::render);
    }
    long renewAttempt;
    void publish(){
        if(busy)return;
        LinearLayout content=column();pad(content,20,14);
        add(content,label("سيُنشر اسم العرض واسم المستخدم والشارة والمفاتيح العامة عبر ntfy.sh. تسمح بذلك بتلقّي الطلبات وتشغيل الإنترنت. قد تُنسخ البطاقة ولا يمكن سحب النسخ السابقة. مدة الظهور تصل إلى 12 ساعة.",15,FG,false),0);
        CheckBox auto=new CheckBox(this);auto.setChecked(book.renew);auto.setText("تجديد الظهور تلقائياً أثناء فتح التطبيق بعد مرور 10 ساعات");auto.setTextSize(14);auto.setTextColor(MINT);auto.setTypeface(normal);auto.setMinHeight(px(48));add(content,auto,12);
        ScrollView wrapper=new ScrollView(this);wrapper.addView(content);
        show(new AlertDialog.Builder(this).setTitle("الظهور في دليل عام").setView(wrapper).setNegativeButton("إلغاء",null)
            .setPositiveButton("نشر بطاقتي",(d,i)->publishNow(auto.isChecked(),false)).create());
    }
    void publishNow(boolean renew,boolean automatic){
        if(busy||!active)return;
        busy=true;renewAttempt=Envelope.now();Identity.Card old=book.me;if(!automatic)toast("جارٍ نشر البطاقة…");
        pool.execute(()->{
            try{
                Identity.Card publicId=book.identity.profile(old.name,old.user,old.icon,Envelope.now());relay.announce(publicId);
                ui.post(()->{busy=false;if(isDestroyed()||book.me!=old)return;
                    if(automatic&&(!book.network||!book.renew))return;
                    book.me=publicId;book.network=true;book.renew=renew;book.save();
                    if(!automatic){
                        connect();alert="نُشرت بطاقة ‎@"+book.me.user+"‎. يمكن العثور عليها بالاسم الكامل.";
                        if(page!=CHAT&&page!=CALL&&job==null)render();
                    }
                });
            }catch(Exception e){ui.post(()->{busy=false;if(!automatic)toast(error(e));});}
        });
    }
    void toggleLocal(){
        if(book.local){book.local=false;book.save();stopLocal();render();}
        else confirm("السماح بالاكتشاف","يستطيع مستخدمو التطبيق على شبكة Wi-Fi نفسها طلب بطاقتك أثناء فتح موجة. يمكنهم رؤية اسمك وشارتك ومفاتيحك العامة.","إظهار على الشبكة",()->{book.local=true;book.save();connect();render();});
    }
    void near(){
        if(searching)return;
        if(!book.local){confirm("اكتشاف القريبين","لتبادل الطلبات محلياً فعّل الظهور على الشبكة. ستظهر بطاقتك لأجهزة موجة القريبة أثناء فتح التطبيق. فعّل الخيار على الهاتفين.","تفعيل وبحث",()->{book.local=true;book.save();connect();near();});return;}
        connect();if(beacon==null)return;final Beacon current=beacon;searching=true;results.clear();nearby.clear();tell("نبحث على شبكة Wi-Fi…");
        pool.execute(()->{
            try{
                current.discover();ui.post(()->{searching=false;if(page!=SEARCH||current!=beacon)return;tell("");searchInfo=results.isEmpty()?"لم نجد أجهزة. تأكد من فتح موجة وتفعيل الظهور القريب على الهاتف الآخر.":"ظهرت أجهزة على شبكتك.";updateMatches();});
            }catch(Exception e){ui.post(()->{searching=false;if(page==SEARCH)tell("راجع شبكة Wi-Fi. قد تمنع الشبكة اكتشاف الأجهزة.");});}
        });
    }
    void stopLocal(){Beacon b=beacon;beacon=null;if(b!=null)b.close();nearby.clear();}
    void connect(){
        if(!active||book==null||book.me==null||isDestroyed())return;
        if(book.local&&beacon==null){
            beacon=new Beacon(book.me,new Beacon.Listener(){
                public void arrived(String packet,InetAddress ip){if(!pool.isShutdown())pool.execute(()->{try{
                    Identity.Letter m=book.identity.read(book.me,packet,Envelope.now());
                    ui.post(()->{if(active&&book.local){nearby.put(m.from.id,ip);incomingLetter(m);book.save();}});
                }catch(Exception ignored){}});}
                public void discovered(Identity.Card c,InetAddress ip){ui.post(()->{
                    if(!active||!book.local)return;nearby.put(c.id,ip);results.put(c.id,c);updateMatches();
                });}
                public void failure(){ui.post(()->{if(active&&beacon!=null){stopLocal();toast("تعذّر تشغيل الاكتشاف القريب. أعد تفعيله.");}});}
            });beacon.run();
        }
        ui.removeCallbacks(sync);
        if(book.network)ui.post(sync);
    }
    final Runnable sync=new Runnable(){public void run(){
        if(!active||book==null||!book.network||isDestroyed())return;
        if(book.renew&&book.me!=null&&book.me.published>0&&Envelope.now()-book.me.published>=36000&&Envelope.now()-renewAttempt>=1800)publishNow(true,true);
        poll();ui.postDelayed(this,2500);
    }};
    String error(Exception e){return "limit".equals(e.getMessage())?"بلغت حد الخدمة. انتظر أو استخدم الشبكة المحلية.":"تعذّر الوصول للخدمة. تحقّق من الإنترنت أو جرّب لاحقاً.";}
    void poll(){
        if(polling||!book.network||!active)return;
        long interval=failures>0?Math.min(120000L,15000L*failures):(page==CHAT||page==CALL?6000:11000);
        if(lastPoll>0&&SystemClock.elapsedRealtime()-lastPoll<interval)return;
        polling=true;lastPoll=SystemClock.elapsedRealtime();
        Identity.Card me=book.me;Identity keys=book.identity;
        long since=Math.max(Envelope.now()-Identity.WINDOW,book.cursor-8);
        pool.execute(()->{
            try{
                List<Identity.Letter> list=new ArrayList<>();
                for(String s:relay.collect(me,since))try{list.add(keys.read(me,s,Envelope.now()));}catch(Exception ignored){}
                ui.post(()->{
                    polling=false;if(!book.network||!active||isDestroyed())return;
                    netFail=false;failures=0;boolean changed=false;
                    for(Identity.Letter m:list){
                        book.cursor=Math.max(book.cursor,Math.min(m.at,Envelope.now()));
                        if(incomingLetter(m))changed=true;
                    }
                    if(changed)book.save();
                });
            }catch(Exception e){ui.post(()->{polling=false;if(!book.network)return;netFail=true;failures++;if(failures==1)toast(error(e));});}
        });
    }
    boolean incomingLetter(Identity.Letter m){
        if(!book.remember(m.serial))return false;
        Book.User u=book.get(m.from);if(u.state==Book.BLOCKED)return true;
        if(m.kind==Identity.ASK){
            if(u.state==Book.NONE||u.state==Book.SENT){
                if(u.state==Book.NONE&&!book.users.containsKey(u.card.id)&&book.users.size()>=160)return true;
                u.state=Book.REQUEST;u.touched=m.at;book.users.put(u.card.id,u);
                toast("طلب تواصل من ‎@"+u.card.user);refreshList();
            }return true;
        }
        if(m.kind==Identity.ALLOW&&(u.state==Book.SENT||u.state==Book.REQUEST)){
            u.state=Book.FRIEND;u.touched=m.at;toast("تم قبول التواصل مع ‎@"+u.card.user);refreshList();return true;
        }
        if(u.state!=Book.FRIEND)return true;
        if(m.kind==Identity.TEXT){
            if(Identity.bytes(m.body).length>1800||m.body.trim().isEmpty())return true;
            u.line(false,m.body,m.at);
            if(page==CHAT&&target==u)messages();else{u.unread++;toast("رسالة من ‎@"+u.card.user);refreshList();}
        }else if(Envelope.now()-m.at<=65&&m.at<=Envelope.now()+30){
            int delim=m.body.indexOf('|');if(delim!=16)return true;
            String id=m.body.substring(0,16),payload=m.body.substring(17);
            if(m.kind==Identity.OFFER&&page!=CALL&&job==null&&payload.startsWith("v=0")){
                target=u;callId=id;offer=payload;ringing=true;callText="مكالمة واردة";page=CALL;alert="";render();
                ui.postDelayed(()->{if(page==CALL&&ringing&&callId.equals(id))hang("مكالمة فائتة.",false);},45000);
            }else if(page==CALL&&target==u&&callId.equals(id)){
                if(m.kind==Identity.END)hang("انتهت المكالمة.",false);
                else if(m.kind==Identity.ANSWER&&voice!=null&&!joined&&offer.isEmpty())voice.accept(payload,false);
            }
        }
        return true;
    }
    void refreshList(){if(page==HOME||page==FRIENDS)render();else if(page==SEARCH)updateMatches();}
    void transmit(Book.User u,int kind,String payload,Runnable ok){
        boolean control=kind>=Identity.OFFER;
        if(!control&&sending)return;
        if(kind<Identity.OFFER && !book.users.containsKey(u.card.id)&&book.users.size()>=160){
            tell("امتلأ دفتر التواصل. احذف جهات غير مستخدمة أولاً.");return;
        }
        InetAddress ip=nearby.get(u.card.id);
        if(ip==null&&!book.network){
            if(!control)askNetwork(()->transmit(u,kind,payload,ok));else if(page==CALL)hang("لا يوجد مسار للاتصال.",false);
            return;
        }
        if(!control){sending=true;tell("جارٍ الإرسال…");}
        Identity.Card me=book.me;Identity keys=book.identity;Identity.Card dest=u.card;
        pool.execute(()->{
            try{
                String packet=keys.send(me,dest,kind,payload,Envelope.now());
                if(ip!=null)Beacon.send(packet,ip);else relay.deliver(dest,packet);
                ui.post(()->{if(isDestroyed())return;if(!control){sending=false;if(feedback!=null)tell("");}ok.run();});
            }catch(Exception e){
                ui.post(()->{
                    if(isDestroyed())return;
                    String message=ip!=null?"تعذّر الربط المحلي. أعد البحث على الهاتفين.":error(e);
                    if(ip!=null)nearby.remove(dest.id);
                    if(!control){sending=false;tell(message);}
                    else if(page==CALL&&kind!=Identity.END)hang(message,false);
                });
            }
        });
    }
    String transferCode;
    void backup(){
        transferCode=Envelope.generate();
        LinearLayout content=column();pad(content,20,14);
        add(content,label("اكتب رمز الاسترجاع واحتفظ به بعيداً عن الملف.",16,FG,true),0);
        TextView secret=label(Envelope.display(transferCode),19,MINT,true);secret.setTypeface(Typeface.MONOSPACE);secret.setTextDirection(View.TEXT_DIRECTION_LTR);secret.setGravity(Gravity.CENTER);add(content,secret,13);
        add(content,label("النسخة تنقل الهوية والأصدقاء وقائمة الحظر فقط. من يملك الملف والرمز يستطيع استخدام حسابك. لا تشاركهما.",14,MUTED,false),14);
        ScrollView wrap=new ScrollView(this);wrap.addView(content);
        show(new AlertDialog.Builder(this).setTitle("رمز استرجاع خاص").setView(wrap).setPositiveButton("دوّنت الرمز، حفظ الملف",(d,i)->{
            try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,"Mawja-"+book.me.user+".mwa"),81);}
            catch(Exception e){transferCode=null;toast("تعذّر فتح مدير الملفات.");}
        }).setNegativeButton("إلغاء",(d,i)->transferCode=null).setOnCancelListener(d->transferCode=null).create());
    }
    void restoreFile(){
        if(book.me!=null||busy)return;
        try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),82);}
        catch(Exception e){toast("تعذّر فتح مدير الملفات.");}
    }
    @Override protected void onActivityResult(int id,int result,Intent data){
        super.onActivityResult(id,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null){transferCode=null;return;}
        android.net.Uri uri=data.getData();
        if(!"content".equals(uri.getScheme())){toast("اختر الملف من مدير الملفات.");return;}
        if(id==81&&transferCode!=null&&book.me!=null){
            String code=transferCode;transferCode=null;
            try{
                JSONObject backup=new JSONObject().put("private",book.identity.save()).put("card",book.me.token);
                JSONArray list=new JSONArray();
                for(Book.User u:book.users.values())if(u.state==Book.FRIEND||u.state==Book.BLOCKED)
                    list.put(new JSONObject().put("card",u.card.token).put("state",u.state));
                String json=backup.put("contacts",list).toString();
                pool.execute(()->{
                    try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                        out.write(Recovery.pack(json,code));out.flush();
                    }catch(Exception e){ui.post(()->toast("تعذّر حفظ النسخة."));return;}
                    ui.post(()->toast("حُفظت النسخة المشفّرة. احتفظ بالرمز منفصلاً."));
                });
            }catch(Exception e){toast("تعذّر إنشاء النسخة.");}
        }else if(id==82&&book.me==null){
            LinearLayout body=column();pad(body,18,14);EditText e=field("XXXX XXXX …","",true,2,s->{});add(body,e,0);
            add(body,label("استخدم الرمز الخاص بملفك، ولا تُدخل رمزاً أرسله شخص آخر.",14,MUTED,false),9);
            show(new AlertDialog.Builder(this).setView(body).setTitle("استرجاع الحساب").setNegativeButton("إلغاء",null).setPositiveButton("استرجاع",(d,i)->{
                if(book.me!=null||busy)return;busy=true;String code=e.getText().toString();
                pool.execute(()->{
                    try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
                        JSONObject o=new JSONObject(Recovery.open(Recovery.read(in),code));
                        Identity pair=Identity.load(o.getString("private"));Identity.Card old=new Identity.Card(o.getString("card"));
                        Identity.Card me=pair.profile(old.name,old.user,old.icon,0);
                        if(!old.id.equals(me.id))throw new java.io.IOException();
                        JSONArray entries=o.getJSONArray("contacts");List<Book.User> saved=new ArrayList<>();
                        if(entries.length()>200)throw new java.io.IOException();
                        for(int k=0;k<entries.length();k++){
                            JSONObject entry=entries.getJSONObject(k);
                            Book.User u=new Book.User(new Identity.Card(entry.getString("card")));u.state=entry.getInt("state");
                            if(u.state==Book.FRIEND||u.state==Book.BLOCKED)saved.add(u);
                        }
                        ui.post(()->{
                            busy=false;if(isDestroyed()||book.me!=null)return;
                            book.identity=pair;book.me=me;book.cursor=Envelope.now();
                            for(Book.User u:saved)book.users.put(u.card.id,u);
                            book.save();page=HOME;alert="عادت هويتك. الظهور والإنترنت متوقفان حتى تختار تفعيلهما.";render();
                        });
                    }catch(Exception ex){ui.post(()->{busy=false;tell("لم تُفتح النسخة. راجع ملف الاسترجاع والرمز.");});}
                });
            }).create());
        }
    }
    void placeCall(){
        if(target==null||target.state!=Book.FRIEND)return;
        if(!nearby.containsKey(target.card.id)&&!book.network){askNetwork(this::placeCall);return;}
        confirm("اتصال صوتي","يجب أن يفتح الطرفان موجة. قد يرى الطرف الآخر عنوان شبكتك. تستعمل مكالمة الإنترنت خادم STUN من Google. قد تمنع بعض الشبكات الاتصال المباشر.","اتصال",()->{
            callId=Identity.b64(Identity.random(12));offer="";ringing=false;callText="جارٍ إعداد الصوت…";page=CALL;alert="";render();mic();
        });
    }
    void mic(){
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},42);return;
        }
        beginVoice();
    }
    @Override public void onRequestPermissionsResult(int id,String[] p,int[] r){
        super.onRequestPermissionsResult(id,p,r);
        if(id==42&&page==CALL){if(r.length>0&&r[0]==PackageManager.PERMISSION_GRANTED)beginVoice();else hang("تحتاج المكالمة إلى إذن الميكروفون.",true);}
    }
    void beginVoice(){
        if(voice!=null||page!=CALL)return;
        final String session=callId;ringing=false;muted=loud=joined=false;
        try{
            previousAudio=audio.getMode();previousSpeaker=audio.isSpeakerphoneOn();changedAudio=true;
            audio.setMode(AudioManager.MODE_IN_COMMUNICATION);audio.setSpeakerphoneOn(false);
            callText="جارٍ إعداد الاتصال…";root.setKeepScreenOn(true);render();
            voice=new Voice(new Voice.Callback(){
                boolean live(){return page==CALL&&session.equals(callId)&&voice!=null;}
                public void description(boolean start,String desc){
                    if(!live())return;
                    transmit(target,start?Identity.OFFER:Identity.ANSWER,session+"|"+desc,()->{
                        if(live()&&!joined){callText=start?"بانتظار الرد…":"جارٍ الربط…";render();}
                    });
                }
                public void state(String s){if(live()){callText=s;joined=false;render();}}
                public void connected(){if(live()){joined=true;callText="متصل";connectedTime=SystemClock.elapsedRealtime();render();}}
                public void fail(){if(live())hang("تعذّر الاتصال المباشر. حاول من شبكة أخرى.",true);}
            });
            voice.begin(getApplicationContext(),!nearby.containsKey(target.card.id),offer.isEmpty()?null:offer);
            ui.postDelayed(()->{if(session.equals(callId)&&page==CALL&&!joined)hang("انتهت مهلة الاتصال.",true);},65000);
        }catch(Throwable e){hang("تعذّر تشغيل مكوّن الصوت على هذا الجهاز.",true);}
    }
    void callPage(){
        LinearLayout center=column();center.setGravity(Gravity.CENTER);pad(center,12,24);center.setBackground(shape(PANEL,26,LINE));
        center.addView(symbol(target.card.icon,MINT),fixed(105,105));
        TextView name=label(target.card.name,25,FG,true);name.setGravity(Gravity.CENTER);add(center,name,14);
        TextView state=label(callText,17,MINT,true);state.setGravity(Gravity.CENTER);add(center,state,10);
        if(joined){Chronometer clock=new Chronometer(this);clock.setBase(connectedTime);clock.setGravity(Gravity.CENTER);clock.setTextColor(FG);clock.setTextSize(18);clock.start();add(center,clock,4);}
        add(center,new Wave(this),12);add(body,center,15);
        if(ringing){
            chip(body,"عند الرد سيُشغّل الميكروفون وقد يرى الطرف الآخر عنوان شبكتك.",MUTED,13);
            add(body,primary("ردّ على المكالمة",this::mic),16);
        }else{
            LinearLayout options=row();
            options.addView(soft(muted?"تشغيل الميكروفون":"كتم الصوت",()->{if(voice!=null){muted=!muted;voice.mute(muted);render();}}),share(52));
            options.addView(soft(loud?"سماعة الأذن":"مكبّر الصوت",()->{if(voice!=null){loud=!loud;audio.setSpeakerphoneOn(loud);render();}}),share(52));
            add(body,options,13);
        }
        add(body,button(ringing?"رفض":"إنهاء المكالمة",0xff592434,0xffffced4,()->hang("انتهت المكالمة.",true)),14);
    }
    void hang(String msg,boolean notify){
        String id=callId;Book.User u=target;callId="";ringing=false;joined=false;root.setKeepScreenOn(false);
        Voice v=voice;voice=null;if(v!=null)try{v.close();}catch(Throwable ignored){}
        if(changedAudio){audio.setSpeakerphoneOn(previousSpeaker);audio.setMode(previousAudio);changedAudio=false;}
        page=CHAT;alert=msg;info="";
        if(notify&&u!=null&&!id.isEmpty()&&(book.network||nearby.containsKey(u.card.id)))transmit(u,Identity.END,id+"|",()->{});
        render();
    }
}
