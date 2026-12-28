package com.lauraapps.quranlargefont;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class MainActivity extends androidx.activity.ComponentActivity {
    SharedPreferences prefs;
    TestAds ads;
    ReaderTools tools;
    Typeface quranFont;
    TextView dailyStatus;
    int goal=10;
    int activeJuz=-1;
    LinearLayout chrome;
    int gold=0xFFCBA965;
    final ArrayList<ArrayList<String>> verses=new ArrayList<>();
    JSONArray names,juz;
    boolean ar,loaded=false;
    int mode,size,surah=1,ayah=1,bg,fg,card,accent,muted;
    int readingOffset=0;
    boolean restoringReading=false;
    int readerGeneration=0;
    String screen="home";
    LinearLayout root;
    ListView list;
    TextView readingStatus;
    String language="en"; UiLanguage ui; int menuExtra=0;
    String tr(String en,String arabic){return ui==null?en:ui.get(en,arabic);}
    boolean rtl(){return UiLanguage.rtl(language);}
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getOnBackPressedDispatcher().addCallback(this,new androidx.activity.OnBackPressedCallback(true){
            @Override public void handleOnBackPressed(){
                if(loaded&&!screen.equals("home")){captureReadingPosition();save();goBack();}
                else {setEnabled(false);getOnBackPressedDispatcher().onBackPressed();}
            }
        });
        prefs=getSharedPreferences("reader",0);
        ads=new TestAds(this);
        language=UiLanguage.selected(this);ui=new UiLanguage(this,language);ar="ar".equals(language);menuExtra=Math.max(0,Math.min(6,prefs.getInt("menuExtra",0)));
        goal=Math.max(1,Math.min(200,prefs.getInt("dailyGoal",10)));
        try{quranFont=Typeface.createFromAsset(getAssets(),"fonts/AmiriQuran.ttf");}catch(RuntimeException e){quranFont=Typeface.create("serif",Typeface.NORMAL);android.util.Log.e("QuranReader","Bundled font could not be loaded",e);}
        mode=Math.max(0,Math.min(2,prefs.getInt("mode",0)));
        size=Math.max(24,Math.min(96,prefs.getInt("size",44)));
        surah=prefs.getInt("sura",1); ayah=prefs.getInt("aya",1);
        readingOffset=Math.min(0,prefs.getInt("readingOffset",0));
        if(b!=null){readerOrigin=b.getString("readerOrigin","home");activeJuz=b.getInt("activeJuz",-1);surah=b.getInt("sura",surah);ayah=b.getInt("aya",ayah);readingOffset=Math.min(0,b.getInt("readingOffset",readingOffset));}
        try{load();loaded=true;if(b!=null && "reader".equals(b.getString("screen"))){restoringReading=true;reader(surah,ayah,readingOffset);}else if(b==null && ads!=null && ads.launchAllowed()){screen="startup";base();block(heading(tr("The Holy Quran","القرآن الكريم"),28));block(label(tr("Preparing your reading…","جارٍ تجهيز القراءة…"),18,muted));ads.startCold(this::home);}else home();}
        catch(Exception e){base();block(label(tr("Verified Quran data could not be loaded. Please reinstall a verified build.","تعذر تحميل نص القرآن الموثق. يرجى تثبيت نسخة موثقة."),20,fg));}
    }
    void load() throws Exception {
        for(int i=0;i<114;i++)verses.add(new ArrayList<>());
        try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open("quran-uthmani.txt"),StandardCharsets.UTF_8))){
            String line; while((line=r.readLine())!=null){
                if(line.startsWith("\uFEFF"))line=line.substring(1);
                if(line.trim().isEmpty()||line.startsWith("#"))continue;
                String[] a=line.split("\\|",3);
                if(a.length!=3)throw new IOException("Invalid verse record");
                int s=Integer.parseInt(a[0]),v=Integer.parseInt(a[1]);
                if(s<1||s>114||v!=verses.get(s-1).size()+1||a[2].trim().isEmpty())throw new IOException("Invalid sequence");
                verses.get(s-1).add(a[2]);
            }
        }
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(InputStream in=getAssets().open("metadata.json")){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}
        JSONObject data=new JSONObject(out.toString("UTF-8"));
        names=data.getJSONArray("surahs");juz=data.getJSONArray("juz");
        int total=0;if(names.length()!=114)throw new IOException("Invalid chapter count");
        for(int i=0;i<114;i++){int c=verses.get(i).size();if(c!=names.getJSONObject(i).getInt("count")||c==0)throw new IOException("Invalid verse count");total+=c;}
        if(total!=6236||juz.length()!=30)throw new IOException("Invalid data");
        surah=Math.max(1,Math.min(114,surah));ayah=Math.max(1,Math.min(verses.get(surah-1).size(),ayah));
    }
    String name(int n){JSONObject o=names.optJSONObject(n-1);return o==null?String.valueOf(n):o.optString(ar?"ar":"en",String.valueOf(n));}
    String arabicName(int n){JSONObject o=names.optJSONObject(n-1);return o==null?"":o.optString("ar");}
    String num(int n){String x=String.valueOf(n);if(ar)for(int i=0;i<10;i++)x=x.replace((char)('0'+i),(char)('٠'+i));return x;}
    void palette(){
        bg=Color.parseColor(mode==1?"#101F1D":mode==2?"#F1E3C8":"#F6F5EE");
        fg=Color.parseColor(mode==1?"#F6F0DD":"#173E34");
        card=Color.parseColor(mode==1?"#20362F":mode==2?"#FAEFD9":"#FFFFFF");
        accent=Color.parseColor(mode==1?"#9ED9B8":"#12694E");
        muted=Color.parseColor(mode==1?"#B9CEC3":"#536B60");
    }
    GradientDrawable round(int c,int radius){GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(dp(radius));return g;}
    LinearLayout vertical(){LinearLayout x=new LinearLayout(this);x.setOrientation(LinearLayout.VERTICAL);return x;}
    LinearLayout horizontal(){LinearLayout x=new LinearLayout(this);x.setOrientation(LinearLayout.HORIZONTAL);x.setGravity(Gravity.CENTER_VERTICAL);return x;}
    void base(){
        if(tools!=null){
            tools.reset(!"reader".equals(screen));
            if(!"reader".equals(screen))tools=null;
        }
        if(ads!=null)ads.clearScreen();
        palette();getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(mode==1?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|(android.os.Build.VERSION.SDK_INT>=26?View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0));
        root=vertical();root.setBackgroundColor(bg);root.setLayoutDirection(rtl()?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        root.setPadding(dp(16),dp(8),dp(16),dp(8));
        root.setFocusableInTouchMode(true);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            if(android.os.Build.VERSION.SDK_INT>=35){
                android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(dp(16)+i.left,dp(8)+i.top,dp(16)+i.right,dp(8)+i.bottom);
            }return insets;
        });
        setContentView(root);root.requestApplyInsets();
    }
    TextView label(String s,float sp,int c){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp+menuExtra);t.setTextColor(c);t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);t.setPadding(dp(3),dp(4),dp(3),dp(4));return t;}
    TextView heading(String s,int sp){TextView t=label(s,sp,fg);t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
    GradientDrawable outlined(int color,int stroke,int radius){GradientDrawable d=round(color,radius);d.setStroke(dp(1),stroke);return d;}
    int border(){return mode==1?0xFF38554B:mode==2?0xFFDECDAE:0xFFDFE8E1;}
    TextView primary(String s,Runnable action){TextView v=button(s,action);v.setBackground(round(accent,16));v.setTextColor(mode==1?0xFF10251C:Color.WHITE);v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return v;}
    TextView button(String s,Runnable r){TextView t=label(s,18,accent);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(56));t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));t.setPadding(dp(10),dp(8),dp(10),dp(8));t.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x2212694E),outlined(card,border(),14),null));t.setFocusable(true);t.setOnClickListener(v->r.run());return t;}
    void weighted(LinearLayout r,View v){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),0,dp(3),0);r.addView(v,lp);}
    void block(View v){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(4),0,dp(4));root.addView(v,lp);}
    void goBack(){
        if(tools!=null&&tools.back())return;
        if("reader".equals(screen)&&activeJuz>=0){captureReadingPosition();save();activeJuz=-1;planPage();}
        else if("reader".equals(screen)&&"catalog".equals(readerOrigin)){catalogPage();}
        else if("reader".equals(screen)&&"bookmarks".equals(readerOrigin)){captureReadingPosition();save();bookmarks();}
        else if("reader".equals(screen)&&"juz".equals(readerOrigin)){captureReadingPosition();save();juzPage();}
        else home();
    }
    String readerOrigin="home";
    void header(String title,boolean back){
        LinearLayout h=horizontal();h.setPadding(0,dp(2),0,dp(2));
        if(back){TextView v=primary(tr("← Back","رجوع →"),this::goBack);v.setTextSize(20+menuExtra);v.setMinHeight(dp(60));v.setMinWidth(dp(110));v.setContentDescription(tr("Go back","العودة إلى الشاشة السابقة"));h.addView(v);}
        else {TextView brand=heading(tr("Quran","القرآن"),22);h.addView(brand);}
        h.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
        TextView gear=button(tr("⚙ Settings","الإعدادات ⚙"),this::settings);gear.setTextSize(18+menuExtra);gear.setMinHeight(dp(60));gear.setContentDescription(tr("Settings","الإعدادات"));h.addView(gear);block(h);
        TextView titleView=heading(title,24);titleView.setPadding(dp(4),dp(2),dp(4),dp(2));block(titleView);
    }
    void bottomNav(){
        LinearLayout nav=vertical();nav.setPadding(0,dp(2),0,0);
        String[] en={"Home","Quran","Plan","Progress"},aa={"الرئيسية","المصحف","الخطة","تقدمي"},keys={"home","catalog","plan","progress"};
        String[] symbols={"⌂","▤","▦","▥"};
        Runnable[] actions={this::home,this::catalogPage,this::planPage,this::progressPage};
        for(int row=0;row<2;row++){
            LinearLayout line=horizontal();
            for(int i=row*2;i<row*2+2;i++){final int index=i;Runnable navAction=()->{if(keys[index].equals(screen))return;if(ads!=null)ads.transition(actions[index]);else actions[index].run();};TextView v=keys[i].equals(screen)?primary(symbols[i]+"  "+tr(en[i],aa[i]),navAction):button(symbols[i]+"  "+tr(en[i],aa[i]),navAction);v.setTextSize(18+menuExtra);v.setMinHeight(dp(56));v.setPadding(dp(4),dp(6),dp(4),dp(6));v.setContentDescription(tr(en[i],aa[i])+(keys[i].equals(screen)?tr(", selected","، محدد"):""));weighted(line,v);}
            nav.addView(line);
        }block(nav);
    }
    ListView makeList(){ListView l=new ListView(this);l.setDivider(null);root.addView(l,new LinearLayout.LayoutParams(-1,0,1));return l;}
    View item(String n,String title,String sub){
        LinearLayout outer=vertical();outer.setPadding(0,dp(3),0,dp(3));
        LinearLayout r=horizontal();r.setPadding(dp(12),dp(8),dp(12),dp(8));r.setBackground(outlined(card,border(),18));
        TextView number=label(n,16,accent);number.setGravity(Gravity.CENTER);number.setMinWidth(dp(44));number.setMinHeight(dp(44));number.setBackground(round(mode==1?0xFF314D43:0xFFE8F2EB,14));r.addView(number);
        LinearLayout texts=vertical();texts.setPadding(dp(12),0,dp(6),0);texts.addView(heading(title,18));texts.addView(label(sub,13,muted));r.addView(texts,new LinearLayout.LayoutParams(0,-2,1));outer.addView(r);return outer;
    }
    abstract class Items extends BaseAdapter {public Object getItem(int i){return i;}public long getItemId(int i){return i;}}
    String normalize(String s){
        String x=java.text.Normalizer.normalize(s.toLowerCase(Locale.ROOT),java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").replace("أ","ا").replace("إ","ا").replace("آ","ا").replace("ـ","").trim();
        for(int i=0;i<10;i++)x=x.replace((char)('٠'+i),(char)('0'+i)).replace((char)('۰'+i),(char)('0'+i));return x;
    }
    String languageName(){for(int i=0;i<UiLanguage.CODES.length;i++)if(language.equals(UiLanguage.CODES[i]))return UiLanguage.NAMES[i];return "English";}
    void chooseLanguage(){
        LinearLayout panel=vertical();panel.setPadding(dp(12),dp(8),dp(12),dp(8));
        ScrollView scroll=new ScrollView(this);scroll.addView(panel);
        AlertDialog dialog=new AlertDialog.Builder(this,dialogTheme()).setTitle(tr("Language","اللغة")).setView(scroll).setNegativeButton(tr("Cancel","إلغاء"),null).create();
        for(int i=0;i<UiLanguage.CODES.length;i++){final int index=i;panel.addView(button(UiLanguage.NAMES[i]+(language.equals(UiLanguage.CODES[i])?" ✓":""),()->{
            captureReadingPosition();save();language=UiLanguage.CODES[index];ar="ar".equals(language);ui=new UiLanguage(this,language);prefs.edit().putString("uiLanguage",language).putBoolean("arabic",ar).apply();dialog.dismiss();refresh();
        }));}dialog.show();
    }
    void chooseMenuSize(){
        String[] choices={tr("Standard","عادي"),tr("Large","كبير"),tr("Extra large","كبير جداً")};
        int[] extras={0,3,6};int selected=menuExtra>=6?2:menuExtra>=3?1:0;
        new AlertDialog.Builder(this,dialogTheme()).setTitle(tr("Menu size","حجم خط القوائم")).setSingleChoiceItems(choices,selected,(d,w)->{menuExtra=extras[w];prefs.edit().putInt("menuExtra",menuExtra).apply();d.dismiss();refresh();}).setNegativeButton(tr("Cancel","إلغاء"),null).show();
    }
    View fontCard(){
        LinearLayout panel=vertical();panel.setPadding(dp(12),dp(8),dp(12),dp(10));panel.setBackground(outlined(card,border(),18));
        panel.addView(heading(tr("Font size","حجم الخط"),22));
        LinearLayout controls=horizontal();
        TextView value=heading(num(size),24);value.setGravity(Gravity.CENTER);
        TextView sample=label(verses.get(0).get(0),size,fg);sample.setTextSize(size);sample.setTypeface(quranFont);sample.setTextDirection(View.TEXT_DIRECTION_RTL);sample.setGravity(Gravity.CENTER);sample.setLineSpacing(dp(8),1.2f);
        SeekBar slider=new SeekBar(this);slider.setMax(18);slider.setProgress((size-24)/4);slider.setContentDescription(tr("Reading font size","حجم خط القراءة"));
        TextView minus=button(tr("A−","خط −"),()->slider.setProgress(slider.getProgress()-1));minus.setContentDescription(tr("Decrease text size","تصغير الخط"));weighted(controls,minus);
        weighted(controls,value);TextView plus=primary(tr("A+","خط +"),()->slider.setProgress(slider.getProgress()+1));plus.setContentDescription(tr("Increase text size","تكبير الخط"));weighted(controls,plus);panel.addView(controls);panel.addView(slider);panel.addView(sample);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean user){size=24+p*4;value.setText(num(size));sample.setTextSize(size);prefs.edit().putInt("size",size).apply();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        panel.addView(button(tr("Menu size","حجم خط القوائم"),this::chooseMenuSize));return panel;
    }
    void home(){
        captureReadingPosition();save();readerGeneration++;restoringReading=false;
        activeJuz=-1;screen="home";base();header(tr("The Holy Quran","القرآن الكريم"),false);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout outer=root;root=vertical();scroll.addView(root);
        LinearLayout resume=vertical();resume.setBackground(round(accent,20));resume.setPadding(dp(16),dp(15),dp(16),dp(15));
        int on=mode==1?Color.parseColor("#10251C"):Color.WHITE;
        resume.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{mode==1?0xFF9ED9B8:0xFF0B513E,mode==1?0xFFBEE8CF:0xFF168060}));
        ((GradientDrawable)resume.getBackground()).setCornerRadius(dp(22));
        resume.addView(label(tr("CONTINUE READING","تابع القراءة"),13,on));
        TextView t=label(name(surah),26,on);t.setTypeface(null,Typeface.BOLD);resume.addView(t);resume.addView(label(tr("Verse ","الآية ")+num(ayah),16,on));
        resume.setFocusable(true);resume.setOnClickListener(v->reader(surah,ayah,readingOffset));block(resume);
        block(button("🌐 "+tr("Language","اللغة")+" · "+languageName(),this::chooseLanguage));
        block(fontCard());
        block(label(tr("Comfortable reading • Always offline","قراءة مريحة • دون إنترنت"),15,muted));
        if(ads!=null)ads.attachNative(root);
        block(planHero());
        block(goalCard());
        LinearLayout nav=horizontal();weighted(nav,button(tr("Juz","الأجزاء"),()->{if(ads!=null)ads.transition(this::juzPage);else juzPage();}));weighted(nav,button(tr("Bookmarks","العلامات"),()->{if(ads!=null)ads.transition(this::bookmarks);else bookmarks();}));block(nav);
        block(primary(tr("Browse all 114 surahs","تصفح سور القرآن"),()->{if(ads!=null)ads.transition(this::catalogPage);else catalogPage();}));
        root=outer;bottomNav();if(ads!=null)ads.attachBanner(root);
    }
    void catalogPage(){
        captureReadingPosition();save();readerGeneration++;restoringReading=false;activeJuz=-1;screen="catalog";base();header(tr("Surahs","سور القرآن"),true);
        EditText search=new EditText(this);search.setSingleLine();search.setTextColor(fg);search.setHintTextColor(muted);search.setTextSize(16);search.setHint(tr("Search surah or number","ابحث عن سورة أو رقم"));search.setPadding(dp(14),dp(9),dp(14),dp(9));search.setBackground(round(card,14));block(search);
        list=makeList();ArrayList<Integer> ids=new ArrayList<>();for(int i=1;i<=114;i++)ids.add(i);
        Items ad=new Items(){public int getCount(){return ids.size();}public View getView(int i,View v,ViewGroup g){int s=ids.get(i);return item(num(s),name(s),ar?"عدد الآيات "+num(verses.get(s-1).size()):arabicName(s)+" • "+num(verses.get(s-1).size())+tr(" verses"," آيات"));}};
        list.setAdapter(ad);list.setOnItemClickListener((x,v,i,id)->reader(ids.get(i),1));
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int c){ids.clear();String q=normalize(s.toString());for(int i=1;i<=114;i++){JSONObject o=names.optJSONObject(i-1);if(normalize(o.optString("en")+" "+o.optString("ar")+" "+i).contains(q))ids.add(i);}ad.notifyDataSetChanged();}public void afterTextChanged(Editable e){}});
        bottomNav();if(ads!=null)ads.attachBanner(root);
    }
    void reader(int s,int a){reader(s,a,0);}
    void reader(int s,int a,int offset){
        if(!loaded||s<1||s>114||a<1||a>verses.get(s-1).size())return;
        if(activeJuz>=0&&(ordinal(s,a)<juzStart(activeJuz)||ordinal(s,a)>=juzStart(activeJuz+1)))return;
        if(tools==null)tools=new ReaderTools(this);
        tools.stop();
        if(!"reader".equals(screen)&&!restoringReading)readerOrigin=screen;
        surah=s;ayah=a;readingOffset=Math.min(0,offset);screen="reader";restoringReading=true;final int generation=++readerGeneration;save();base();tools.header();
        list=makeList();
        final ReaderTools currentTools=tools;
        final boolean quiet=tools.focused();
        final ListView readingList=list;
        final int firstVerse=activeJuz>=0?Math.max(1,juzStart(activeJuz)-ordinal(s,1)+1):1;
        final int lastVerse=activeJuz>=0?Math.min(verses.get(s-1).size(),juzStart(activeJuz+1)-ordinal(s,1)):verses.get(s-1).size();
        // Allow even the final verse to be placed at the top without ListView backfilling earlier verses.
        View tail=new View(this);
        tail.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tail.setLayoutParams(new AbsListView.LayoutParams(-1,Math.max(dp(1),getResources().getDisplayMetrics().heightPixels)));
        readingList.addFooterView(tail,null,false);
        readingList.setAdapter(new Items(){public int getCount(){return lastVerse-firstVerse+1;}public View getView(int i,View old,ViewGroup g){
            int av=firstVerse+i;LinearLayout box=vertical();box.setPadding(dp(14),dp(12),dp(14),dp(14));box.setBackground(outlined(currentTools.paper(),border(),20));
            LinearLayout top=horizontal();top.addView(label(tr("Verse ","الآية ")+num(av),14,muted),new LinearLayout.LayoutParams(0,-2,1));
            TextView mark=button(isMarked(s,av)?tr("Saved","محفوظة"):tr("Save","حفظ"),()->{});
            mark.setOnClickListener(v->{if(toggle(s,av)){mark.setText(isMarked(s,av)?tr("Saved","محفوظة"):tr("Save","حفظ"));}});
            if(!quiet)top.addView(mark);box.addView(top);
            TextView text=label(verses.get(s-1).get(av-1),size,fg);text.setTextSize(size);text.setTypeface(quranFont);text.setTextDirection(View.TEXT_DIRECTION_RTL);text.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);text.setGravity(Gravity.RIGHT);
            text.setIncludeFontPadding(true);text.setTag("verseText");currentTools.style(text);text.setPadding(dp(5),dp(14),dp(5),dp(14));box.addView(text);
            TextView read=button(readToday(s,av)?tr("✓ Read today","✓ قرأت اليوم"):tr("Mark as read","تحديد كمقروءة"),()->{});
            read.setOnClickListener(v->{if(toggleRead(s,av)){read.setText(readToday(s,av)?tr("✓ Read today","✓ قرأت اليوم"):tr("Mark as read","تحديد كمقروءة"));updateDailyStatus();}});if(!quiet)box.addView(read);
            LinearLayout wrap=vertical();wrap.setPadding(0,dp(4),0,dp(4));wrap.addView(box);return wrap;
        }});
        final int requestedOffset=readingOffset;
        final int anchor=nextAnchor;
        nextAnchor=-1;
        readingList.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(b-t!=ob-ot&&b>t){
                tail.getLayoutParams().height=Math.max(dp(1),b-t-dp(48));tail.post(tail::requestLayout);
            }
        });
        readingList.setOnScrollListener(new AbsListView.OnScrollListener(){
            public void onScrollStateChanged(AbsListView v,int state){
                if(v!=list||generation!=readerGeneration||restoringReading)return;
                if(state==SCROLL_STATE_IDLE){captureReadingPosition();save();}
            }
            public void onScroll(AbsListView v,int first,int visible,int total){
                if(v==list&&generation==readerGeneration&&!restoringReading&&visible>0){captureReadingPosition();}
            }
        });
        readingList.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener(){
            public void onGlobalLayout(){
                if(readingList.getHeight()<=0)return;
                readingList.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                if(generation!=readerGeneration||readingList!=list)return;
                tail.getLayoutParams().height=Math.max(dp(1),readingList.getHeight()-dp(48));tail.requestLayout();
                readingList.setSelectionFromTop(a-firstVerse,requestedOffset);
                readingList.post(()->{
                    if(generation!=readerGeneration||readingList!=list)return;
                    readingList.setSelectionFromTop(a-firstVerse,requestedOffset);
                    readingList.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener(){
                        public void onGlobalLayout(){
                            readingList.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                            if(generation!=readerGeneration||readingList!=list)return;
                            if(anchor>=0&&readingList.getChildCount()>0){
                                int row=a-firstVerse-readingList.getFirstVisiblePosition();
                                View child=readingList.getChildAt(row);
                                TextView text=child==null?null:child.findViewWithTag("verseText");
                                if(text!=null&&text.getLayout()!=null){
                                    int line=text.getLayout().getLineForOffset(Math.min(anchor,text.length()));
                                    int y=verseTop(text,child)+text.getLayout().getLineTop(line);
                                    readingList.setSelectionFromTop(a-firstVerse,-Math.max(0,y-dp(8)));
                                }
                            }
                            restoringReading=false;captureReadingPosition();save();
                        }
                    });
                    readingList.requestLayout();
                });
            }
        });
        LinearLayout foot=horizontal();
        if(activeJuz>=0){
            final int j=activeJuz;boolean hasNext=ordinal(s,lastVerse)+1<juzStart(j+1);
            if(ordinal(s,firstVerse)>juzStart(j)){int ps=s-1;int pa=Math.max(1,juzStart(j)-ordinal(ps,1)+1);weighted(foot,button(tr("Previous","السابق"),()->reader(ps,pa)));}
            if(hasNext)weighted(foot,primary(tr("Next →","← التالي"),()->reader(s+1,1)));
            else weighted(foot,primary(tr("Complete Juz","إتمام الجزء"),()->confirmJuz(j)));
        }else {if(s>1)weighted(foot,button(tr("← Previous","السابق →"),()->reader(s-1,1)));if(s<114)weighted(foot,button(tr("Next →","← التالي"),()->reader(s+1,1)));}
        tools.footer(foot);
        // Preserve the distraction-free reader and space for verses on compact displays.
        if(!quiet && ads!=null && getResources().getConfiguration().screenHeightDp>=600)ads.attachBanner(root);
    }
    void captureReadingPosition(){
        if(!loaded||restoringReading||!"reader".equals(screen)||list==null||list.getChildCount()==0)return;
        int first=list.getFirstVisiblePosition(),count=verses.get(surah-1).size();
        int start=activeJuz>=0?Math.max(1,juzStart(activeJuz)-ordinal(surah,1)+1):1;
        int end=activeJuz>=0?Math.min(count,juzStart(activeJuz+1)-ordinal(surah,1)):count;
        if(first<0||first>=end-start+1)return;
        ayah=first+start;readingOffset=Math.min(0,list.getChildAt(0).getTop()-list.getPaddingTop());
        if(tools!=null&&readingStatus!=null)tools.status();
    }
    int nextAnchor=-1;
    int verseTop(TextView text,View row){
        int top=text.getTotalPaddingTop();
        for(View child=text;child!=row;child=(View)child.getParent())top+=child.getTop();
        return top;
    }
    void changeSize(int d){
        tools.stop();captureReadingPosition();
        View row=list.getChildAt(0);
        if(!restoringReading&&row!=null){
            TextView text=row.findViewWithTag("verseText");
            if(text!=null&&text.getLayout()!=null){
                int y=-readingOffset-verseTop(text,row);
                if(y>0)nextAnchor=text.getLayout().getLineStart(text.getLayout().getLineForVertical(y));
            }
        }
        size=Math.max(24,Math.min(96,size+d));prefs.edit().putInt("size",size).apply();
        reader(surah,ayah,0);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        if(tools!=null&&event.getActionMasked()==MotionEvent.ACTION_DOWN&&list!=null){
            android.graphics.Rect bounds=new android.graphics.Rect();
            int[] origin=new int[2];
            list.getLocationOnScreen(origin);
            bounds.set(origin[0],origin[1],origin[0]+list.getWidth(),origin[1]+list.getHeight());
            if(bounds.contains((int)event.getRawX(),(int)event.getRawY()))tools.stop();
        }
        return super.dispatchTouchEvent(event);
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(!focused&&tools!=null)tools.stop();
        if(focused&&ads!=null)ads.windowReady();
    }
    void jump(){
        tools.stop();
        EditText e=new EditText(this);e.setInputType(InputType.TYPE_CLASS_NUMBER);e.setHint("1 – "+verses.get(surah-1).size());
        new AlertDialog.Builder(this,dialogTheme()).setTitle(tr("Go to verse","انتقل إلى آية")).setView(e).setPositiveButton(tr("Go","انتقال"),(d,w)->{try{int a=Integer.parseInt(normalize(e.getText().toString()));if(a>=1&&a<=verses.get(surah-1).size()&&(activeJuz<0||(ordinal(surah,a)>=juzStart(activeJuz)&&ordinal(surah,a)<juzStart(activeJuz+1)))){reader(surah,a);return;}}catch(Exception ignored){}Toast.makeText(this,tr("Invalid verse","رقم آية غير صالح"),Toast.LENGTH_SHORT).show();}).setNegativeButton(tr("Cancel","إلغاء"),null).show();
    }
    Set<String> marks(){return new HashSet<>(prefs.getStringSet("marks",Collections.emptySet()));}
    boolean isMarked(int s,int a){return marks().contains(s+":"+a);}
    boolean toggle(int s,int a){
        Set<String> before=marks(),m=new HashSet<>(before);String k=s+":"+a;boolean added=m.add(k);if(!added)m.remove(k);
        if(!prefs.edit().putStringSet("marks",m).commit()){
            prefs.edit().putStringSet("marks",before).apply();
            Toast.makeText(this,tr("Could not save bookmark. Please try again.","تعذر حفظ العلامة. حاول مرة أخرى."),Toast.LENGTH_SHORT).show();return false;
        }
        Toast.makeText(this,added?tr("Bookmark saved","تم حفظ العلامة"):tr("Bookmark removed","تم حذف العلامة"),Toast.LENGTH_SHORT).show();return true;
    }
    void bookmarks(){
        activeJuz=-1;screen="bookmarks";base();header(tr("Bookmarks","العلامات"),true);
        ArrayList<String> m=new ArrayList<>(marks());Collections.sort(m,(left,right)->{String[] l=left.split(":"),r=right.split(":");return Integer.compare(Integer.parseInt(l[0])*1000+Integer.parseInt(l[1]),Integer.parseInt(r[0])*1000+Integer.parseInt(r[1]));});
        if(m.isEmpty()){block(label(tr("Save a verse while reading to find it here.","احفظ آية أثناء القراءة لتجدها هنا."),18,muted));return;}
        list=makeList();list.setAdapter(new Items(){public int getCount(){return m.size();}public View getView(int i,View v,ViewGroup g){String[] k=m.get(i).split(":");return item(num(Integer.parseInt(k[0])),name(Integer.parseInt(k[0])),tr("Verse ","الآية ")+num(Integer.parseInt(k[1])));}});
        list.setOnItemClickListener((x,v,i,id)->{String[] k=m.get(i).split(":");reader(Integer.parseInt(k[0]),Integer.parseInt(k[1]));});
        if(ads!=null)ads.attachBanner(root);
    }
    void juzPage(){
        activeJuz=-1;screen="juz";base();header(tr("30 Juz","الأجزاء الثلاثون"),true);list=makeList();
        list.setAdapter(new Items(){public int getCount(){return 30;}public View getView(int i,View v,ViewGroup g){JSONArray a=juz.optJSONArray(i);return item(num(i+1),tr("Juz ","الجزء ")+num(i+1),name(a.optInt(0))+" • "+num(a.optInt(1)));}});
        list.setOnItemClickListener((x,v,i,id)->{JSONArray a=juz.optJSONArray(i);reader(a.optInt(0),a.optInt(1));});
        if(ads!=null)ads.attachBanner(root);
    }
    int dialogTheme(){return mode==1?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert;}
    void refresh(){switch(screen){case "reader":reader(surah,ayah,readingOffset);break;case "juz":juzPage();break;case "bookmarks":bookmarks();break;case "plan":planPage();break;case "progress":progressPage();break;case "catalog":catalogPage();break;default:home();}}
    AlertDialog activeDialog;
    void settings(){
        if(tools!=null)tools.stop();
        captureReadingPosition();save();LinearLayout panel=vertical();panel.setPadding(dp(18),dp(10),dp(18),dp(10));
        panel.addView(label(tr("Appearance","المظهر"),18,fg));
        String[] themes={tr("Light","فاتح"),tr("Dark","داكن"),tr("Sepia","بني هادئ")};
        for(int i=0;i<3;i++){final int n=i;panel.addView(button(themes[i]+(mode==i?" ✓":""),()->{mode=n;prefs.edit().putInt("mode",mode).apply();activeDialog.dismiss();refresh();}));}
        panel.addView(label(tr("Reading size","حجم خط القراءة")+" • "+num(size),18,fg));
        SeekBar seek=new SeekBar(this);seek.setMax(18);seek.setProgress((size-24)/4);seek.setContentDescription(tr("Reading font size","حجم خط القراءة"));panel.addView(seek);
        TextView preview=label(verses.get(surah-1).get(ayah-1),size,fg);preview.setTextSize(size);preview.setTypeface(quranFont);preview.setMaxLines(3);preview.setTextDirection(View.TEXT_DIRECTION_RTL);panel.addView(preview);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean user){size=24+p*4;preview.setTextSize(size);prefs.edit().putInt("size",size).apply();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        panel.addView(button(tr("Daily reminder","تذكير يومي"),()->{activeDialog.dismiss();reminderSettings();}));
        if(BuildConfig.DEBUG&&ads!=null)panel.addView(button("Test Ads status",()->new AlertDialog.Builder(this,dialogTheme()).setTitle("Test Ads status").setMessage(ads.diagnostics()).setPositiveButton("OK",null).setNeutralButton("Retry loads",(d,w)->ads.retryVisible()).show()));
        panel.addView(button(tr("Privacy Policy","سياسة الخصوصية"),()->{
            android.webkit.WebView web=new android.webkit.WebView(this);
            web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);
            web.loadUrl("file:///android_asset/privacy-policy.html");
            new AlertDialog.Builder(this,dialogTheme()).setTitle(tr("Privacy Policy","سياسة الخصوصية")).setView(web).setPositiveButton(tr("Close","إغلاق"),null).show();
        }));
        if(ads!=null&&ads.privacyRequired())panel.addView(button(tr("Advertising privacy choices","خيارات خصوصية الإعلانات"),()->{activeDialog.dismiss();ads.privacyOptions();}));
        panel.addView(button(tr("Language","اللغة")+" · "+languageName(),()->{activeDialog.dismiss();chooseLanguage();}));
        panel.addView(button(tr("Menu size","حجم خط القوائم")+" · "+menuExtra,()->{activeDialog.dismiss();chooseMenuSize();}));
        panel.addView(button(tr("Text source & license","مصدر النص والترخيص"),()->new AlertDialog.Builder(this,dialogTheme()).setTitle("Tanzil Project").setMessage(tr("Quran text: Tanzil Project, CC BY 3.0. Verbatim text. Original copyright notice included in the bundled source. https://tanzil.net/docs/text_license","نص القرآن: مشروع تنزيل، CC BY 3.0. النص دون تغيير. إشعار حقوق النشر مرفق مع النص الأصلي. https://tanzil.net/docs/text_license")).setPositiveButton(tr("Close","إغلاق"),null).setNeutralButton("tanzil.net",(d,w)->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://tanzil.net/docs/text_license")));}catch(Exception ignored){}}).show()));
        ScrollView scroll=new ScrollView(this);scroll.addView(panel);
        activeDialog=new AlertDialog.Builder(this,dialogTheme()).setTitle(tr("Reading settings","إعدادات القراءة")).setView(scroll).setPositiveButton(tr("Done","تم"),(d,w)->refresh()).create();
        activeDialog.show();
    }
    String dayKey(){return "read_"+new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date());}
    Set<String> todayReads(){return new HashSet<>(prefs.getStringSet(dayKey(),Collections.emptySet()));}
    boolean readToday(int s,int a){return todayReads().contains(s+":"+a);}
    boolean toggleRead(int s,int a){
        String day=dayKey();Set<String> before=new HashSet<>(prefs.getStringSet(day,Collections.emptySet()));
        Set<String> next=new HashSet<>(before);String k=s+":"+a;boolean added=next.add(k);if(!added)next.remove(k);
        if(!prefs.edit().putStringSet(day,next).commit()){prefs.edit().putStringSet(day,before).apply();Toast.makeText(this,tr("Could not save progress","تعذر حفظ التقدم"),Toast.LENGTH_SHORT).show();return false;}
        if(added&&before.size()<goal&&next.size()>=goal)Toast.makeText(this,tr("Daily reading goal completed!","أتممت وردك اليومي، بارك الله فيك"),Toast.LENGTH_LONG).show();
        return true;
    }
    Set<String> allRead(boolean planOnly){
        Set<String> result=new HashSet<>();String start=prefs.getString("planStart","");
        for(Map.Entry<String,?> e:prefs.getAll().entrySet()){
            String key=e.getKey();if(!key.matches("read_\\d{4}-\\d{2}-\\d{2}")||!(e.getValue() instanceof Set))continue;
            if(planOnly&&(start.isEmpty()||key.substring(5).compareTo(start)<0))continue;
            for(Object raw:(Set<?>)e.getValue())if(raw instanceof String){
                String k=(String)raw;String[] v=k.split(":");try{int s=Integer.parseInt(v[0]),a=Integer.parseInt(v[1]);if(s>=1&&s<=114&&a>=1&&a<=verses.get(s-1).size())result.add(s+":"+a);}catch(Exception ignored){}
            }
        }return result;
    }
    int ordinal(int s,int a){int n=a-1;for(int i=1;i<s;i++)n+=verses.get(i-1).size();return n;}
    int juzStart(int j){if(j==30)return 6236;JSONArray a=juz.optJSONArray(j);return ordinal(a.optInt(0),a.optInt(1));}
    int[] juzCounts(Set<String> marked){
        int[] out=new int[30];for(String k:marked){String[] v=k.split(":");int n=ordinal(Integer.parseInt(v[0]),Integer.parseInt(v[1]));for(int j=29;j>=0;j--)if(n>=juzStart(j)){out[j]++;break;}}return out;
    }
    int planDay(){
        String start=prefs.getString("planStart","");if(start.isEmpty())return 1;
        try{java.text.SimpleDateFormat d=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US);d.setTimeZone(TimeZone.getTimeZone("UTC"));long days=(d.parse(dayKey().substring(5)).getTime()-d.parse(start).getTime())/86400000L;return (int)Math.max(1,Math.min(30,days+1));}catch(Exception e){return 1;}
    }
    int nextJuz(){
        int[] counts=juzCounts(allRead(true));for(int j=0;j<30;j++)if(counts[j]<juzStart(j+1)-juzStart(j))return j;return -1;
    }
    int completedJuz(){int[] counts=juzCounts(allRead(true));int done=0;for(int j=0;j<30;j++)if(counts[j]==juzStart(j+1)-juzStart(j))done++;return done;}
    View planHero(){
        LinearLayout panel=vertical();panel.setPadding(dp(16),dp(12),dp(16),dp(12));panel.setBackground(outlined(card,border(),22));
        panel.addView(label(tr("YOUR KHATMA","ختمة القرآن"),12,accent));panel.addView(heading(tr("Quran in 30 days","ختم القرآن في ٣٠ يوماً"),21));
        boolean started=prefs.contains("planStart");int next=started?nextJuz():0;int done=started?completedJuz():0;
        panel.addView(label(started?num(done)+" / "+num(30)+tr(" Juz complete"," أجزاء مكتملة"):tr("One Juz per day · Read at your pace","جزء واحد يومياً · اقرأ على مهل"),15,muted));
        ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(30);progress.setProgress(done);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));panel.addView(progress,new LinearLayout.LayoutParams(-1,dp(10)));
        panel.addView(primary(!started?tr("Start my plan","ابدأ ختمتي"):next<0?tr("View completed plan","عرض الختمة المكتملة"):tr("Continue Juz ","تابع الجزء ")+num(next+1),()->{if(!prefs.contains("planStart"))startPlan();else if(nextJuz()<0)planPage();else openJuz(nextJuz());}));
        return panel;
    }
    void startPlan(){
        if(!prefs.edit().putString("planStart",dayKey().substring(5)).remove("planResumeJuz").remove("planResumeS").remove("planResumeA").commit()){Toast.makeText(this,tr("Could not save","تعذر الحفظ"),Toast.LENGTH_SHORT).show();return;}
        int next=nextJuz();if(next<0)planPage();else openJuz(next);
    }
    void openJuz(int j){
        if(j<0||j>=30)return;
        activeJuz=j;int begin=juzStart(j),end=juzStart(j+1);
        if(prefs.getInt("planResumeJuz",-1)==j){
            int s=prefs.getInt("planResumeS",1),a=prefs.getInt("planResumeA",1);
            if(s>=1&&s<=114&&a>=1&&a<=verses.get(s-1).size()&&ordinal(s,a)>=begin&&ordinal(s,a)<end){reader(s,a,prefs.getInt("planResumeOffset",0));return;}
        }
        Set<String> seen=allRead(true);int n=0;
        for(int s=1;s<=114;s++)for(int a=1;a<=verses.get(s-1).size();a++,n++)if(n>=begin&&n<end&&!seen.contains(s+":"+a)){reader(s,a);return;}
        JSONArray start=juz.optJSONArray(j);reader(start.optInt(0),start.optInt(1));
    }
    void confirmJuz(int j){
        if(j<0||j>=30)return;
        new AlertDialog.Builder(this,dialogTheme()).setTitle(tr("Complete Juz ","إتمام الجزء ")+num(j+1))
            .setMessage(tr("Have you read this entire Juz? Confirm only after finishing it. All its verses will count toward your reading progress.","هل أتممت قراءة هذا الجزء كاملاً؟ أكد فقط بعد إتمامه. ستُحتسب جميع آياته ضمن تقدمك."))
            .setNegativeButton(tr("Keep reading","متابعة القراءة"),null).setPositiveButton(tr("Yes, completed","نعم، أتممت القراءة"),(d,w)->{
                Set<String> before=todayReads(),after=new HashSet<>(before);int n=0,begin=juzStart(j),end=juzStart(j+1);
                for(int s=1;s<=114;s++)for(int a=1;a<=verses.get(s-1).size();a++,n++)if(n>=begin&&n<end)after.add(s+":"+a);
                if(!prefs.edit().putStringSet(dayKey(),after).remove("planResumeJuz").commit()){Toast.makeText(this,tr("Could not save progress","تعذر حفظ التقدم"),Toast.LENGTH_SHORT).show();return;}
                activeJuz=-1;Toast.makeText(this,tr("Juz completed","تم إتمام الجزء، بارك الله فيك"),Toast.LENGTH_LONG).show();planPage();
            }).show();
    }
    void planPage(){
        captureReadingPosition();save();readerGeneration++;restoringReading=false;activeJuz=-1;screen="plan";base();header(tr("30-day reading plan","خطة الختمة"),true);
        block(planHero());
        boolean started=prefs.contains("planStart");int[] counts=juzCounts(allRead(true));
        if(started)block(label(tr("Scheduled day ","اليوم المقرر ")+num(planDay())+" / "+num(30)+" · "+tr("Continue any unfinished Juz","تابع أي جزء غير مكتمل"),13,muted));
        if(started)block(button(tr("Restart plan","إعادة بدء الختمة"),()->new AlertDialog.Builder(this,dialogTheme()).setMessage(tr("Start a new plan today? Previous history remains; today's readings count in the new plan.","هل تبدأ ختمة جديدة اليوم؟ يبقى سجل قراءتك وتُحتسب قراءة اليوم.")).setNegativeButton(tr("Cancel","إلغاء"),null).setPositiveButton(tr("Start","ابدأ"),(d,w)->startPlan()).show()));
        list=makeList();list.setAdapter(new Items(){public int getCount(){return 30;}public View getView(int i,View v,ViewGroup g){JSONArray a=juz.optJSONArray(i);int total=juzStart(i+1)-juzStart(i);return item(counts[i]==total?"✓":num(i+1),tr("Day ","اليوم ")+num(i+1)+" · "+tr("Juz ","الجزء ")+num(i+1),name(a.optInt(0))+" · "+num(counts[i])+"/"+num(total)+tr(" verses"," آيات"));}});
        list.setOnItemClickListener((x,v,i,id)->{if(!started){startPlan();return;}openJuz(i);});bottomNav();if(ads!=null)ads.attachBanner(root);
    }
    void progressPage(){
        captureReadingPosition();save();readerGeneration++;restoringReading=false;screen="progress";base();header(tr("My reading progress","تقدم القراءة"),true);
        Set<String> seen=allRead(false);int total=seen.size();int[] counts=juzCounts(seen);int completed=0;for(int j=0;j<30;j++)if(counts[j]==juzStart(j+1)-juzStart(j))completed++;
        ScrollView scroll=new ScrollView(this);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout outer=root;root=vertical();scroll.addView(root);
        block(heading(num(total*100/6236)+"% · "+num(total)+" / "+num(6236)+tr(" verses"," آيات"),24));
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(6236);bar.setProgress(total);bar.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));block(bar);
        block(label(num(completed)+" / "+num(30)+tr(" Juz completed"," أجزاء مكتملة"),16,accent));
        block(label(tr("Unique verses marked read, across all days.","الآيات المختلفة التي علّمتها كمقروءة عبر جميع الأيام."),14,muted));
        block(heading(tr("Last 7 days","آخر ٧ أيام"),18));
        Calendar day=Calendar.getInstance();java.text.SimpleDateFormat fmt=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US);
        for(int i=0;i<7;i++){String date=fmt.format(day.getTime());int count=prefs.getStringSet("read_"+date,Collections.emptySet()).size();block(item(num(count),i==0?tr("Today","اليوم"):date,tr("Verses marked read","الآيات المقروءة")));day.add(Calendar.DAY_OF_YEAR,-1);}
        root=outer;bottomNav();if(ads!=null)ads.attachBanner(root);
    }
    void reminderSettings(){
        LinearLayout panel=vertical();panel.setPadding(dp(16),dp(8),dp(16),dp(8));
        Switch enabled=new Switch(this);enabled.setText(tr("Enable daily reminder","تفعيل التذكير اليومي"));enabled.setChecked(prefs.getBoolean("reminderOn",false));panel.addView(enabled);
        TimePicker picker=new TimePicker(this);picker.setIs24HourView(android.text.format.DateFormat.is24HourFormat(this));picker.setHour(prefs.getInt("reminderHour",19));picker.setMinute(prefs.getInt("reminderMinute",0));panel.addView(picker);
        panel.addView(label(tr("Notifications are optional and may arrive later due to battery settings.","التنبيهات اختيارية وقد تتأخر بسبب إعدادات البطارية."),13,muted));
        ScrollView scroll=new ScrollView(this);scroll.addView(panel);
        new AlertDialog.Builder(this,dialogTheme()).setTitle(tr("Daily reminder","التذكير اليومي")).setView(scroll).setNegativeButton(tr("Cancel","إلغاء"),null).setPositiveButton(tr("Save","حفظ"),(d,w)->{
            if(!prefs.edit().putBoolean("reminderOn",enabled.isChecked()).putInt("reminderHour",picker.getHour()).putInt("reminderMinute",picker.getMinute()).commit()){Toast.makeText(this,tr("Could not save","تعذر الحفظ"),Toast.LENGTH_SHORT).show();return;}
            if(enabled.isChecked()&&android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},402);
            else {ReadingReminder.schedule(this);if(enabled.isChecked()&&!ReadingReminder.allowed(this))Toast.makeText(this,tr("Allow notifications in Android settings","اسمح بالتنبيهات في إعدادات أندرويد"),Toast.LENGTH_LONG).show();}
        }).show();
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==402){if(results.length==0||results[0]!=android.content.pm.PackageManager.PERMISSION_GRANTED){prefs.edit().putBoolean("reminderOn",false).apply();Toast.makeText(this,tr("Reminder disabled: permission not granted","تم إيقاف التذكير لعدم منح الإذن"),Toast.LENGTH_SHORT).show();}ReadingReminder.schedule(this);}}
    String progressText(){return tr("Today: ","اليوم: ")+num(todayReads().size())+" / "+num(goal)+tr(" verses"," آيات");}
    void updateDailyStatus(){if(dailyStatus!=null)dailyStatus.setText(progressText());}
    View goalCard(){
        LinearLayout panel=vertical();panel.setPadding(dp(14),dp(8),dp(14),dp(8));panel.setBackground(round(card,18));
        LinearLayout title=horizontal();title.addView(heading(tr("Daily reading goal","الورد اليومي"),18),new LinearLayout.LayoutParams(0,-2,1));title.addView(button(tr("Edit","تعديل"),this::editGoal));panel.addView(title);
        panel.addView(label(progressText(),15,accent));ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(goal);bar.setProgress(Math.min(goal,todayReads().size()));bar.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));panel.addView(bar,new LinearLayout.LayoutParams(-1,dp(8)));
        panel.addView(label(todayReads().size()>=goal?tr("Goal complete","تم إكمال الورد"):tr("Mark verses as read to track your progress.","علّم الآيات بعد قراءتها لمتابعة تقدمك."),12,muted));return panel;
    }
    void editGoal(){
        EditText e=new EditText(this);e.setInputType(InputType.TYPE_CLASS_NUMBER);e.setText(String.valueOf(goal));e.setSelectAllOnFocus(true);
        AlertDialog d=new AlertDialog.Builder(this,dialogTheme()).setTitle(tr("Daily verses (1–200)","عدد الآيات يومياً (١–٢٠٠)")).setView(e).setNegativeButton(tr("Cancel","إلغاء"),null).setPositiveButton(tr("Save","حفظ"),null).create();
        d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{try{int n=Integer.parseInt(normalize(e.getText().toString()));if(n<1||n>200)throw new Exception();if(!prefs.edit().putInt("dailyGoal",n).commit())throw new Exception();goal=n;d.dismiss();home();}catch(Exception ex){e.setError(tr("Enter 1–200 and try again","أدخل عدداً من ١ إلى ٢٠٠ وحاول مجدداً"));}}));d.show();
    }
    @Override protected void onResume(){super.onResume();if(ads!=null){ads.resume();if(ads.isShowing()||ads.isStarting())return;}if(loaded){ReadingReminder.schedule(this);if("home".equals(screen)){/* Preserve ad placements on resume. */}else if("reader".equals(screen)){updateDailyStatus();if(list!=null&&list.getAdapter()!=null){android.widget.ListAdapter a=list.getAdapter();if(a instanceof HeaderViewListAdapter)a=((HeaderViewListAdapter)a).getWrappedAdapter();if(a instanceof BaseAdapter)((BaseAdapter)a).notifyDataSetChanged();}}}}
    void save(){if(loaded){SharedPreferences.Editor e=prefs.edit().putInt("sura",surah).putInt("aya",ayah).putInt("readingOffset",readingOffset);
        if(activeJuz>=0&&ordinal(surah,ayah)>=juzStart(activeJuz)&&ordinal(surah,ayah)<juzStart(activeJuz+1))e.putInt("planResumeJuz",activeJuz).putInt("planResumeS",surah).putInt("planResumeA",ayah).putInt("planResumeOffset",readingOffset);
        e.apply();}}
    @Override protected void onSaveInstanceState(Bundle b){
        captureReadingPosition();save();b.putString("readerOrigin",readerOrigin);b.putInt("activeJuz",activeJuz);b.putString("screen",screen);b.putInt("sura",surah);b.putInt("aya",ayah);b.putInt("readingOffset",readingOffset);super.onSaveInstanceState(b);
    }
    @Override protected void onUserLeaveHint(){
        super.onUserLeaveHint();
        if(ads!=null)ads.leavingHome();
    }
    @Override protected void onNewIntent(android.content.Intent intent){
        super.onNewIntent(intent);
        if(ads!=null)ads.cancelReturn();
    }
    @Override public void onUserInteraction(){
        super.onUserInteraction();
        if(ads!=null)ads.cancelReturn();
    }
    @Override protected void onStop(){
        if(ads!=null)ads.stopped();
        super.onStop();
    }
    @Override protected void onPause(){
        if(tools!=null)tools.stop();
        if(ads!=null)ads.pause();
        captureReadingPosition();save();
        if(loaded)prefs.edit().putInt("sura",surah).putInt("aya",ayah).putInt("readingOffset",readingOffset).commit();
        super.onPause();
    }
    @Override protected void onDestroy(){if(ads!=null)ads.destroy();super.onDestroy();}

}
