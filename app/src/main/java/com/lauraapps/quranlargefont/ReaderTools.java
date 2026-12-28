package com.lauraapps.quranlargefont;

import android.app.AlertDialog;
import android.graphics.Color;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.Arrays;

final class ReaderTools {
    private final MainActivity a;
    private int lang;
    private TextView play, expand;
    private LinearLayout top, bottom, bar;
    private boolean running, focus;
    private int speed, spacing;
    private boolean contrast;
    private long previous;
    private float remainder;
    private static final int[] RATES={8,14,22,32,46};
    private static final float[] LINES={1.15f,1.35f,1.55f};
    ReaderTools(MainActivity host){
        a=host;
        lang=Math.max(0,Arrays.asList(UiLanguage.CODES).indexOf(a.language));
        speed=Math.max(0,Math.min(4,a.prefs.getInt("flowSpeed",1)));
        spacing=Math.max(0,Math.min(2,a.prefs.getInt("lineGap",1)));
        contrast=a.prefs.getBoolean("readerContrast",false);
    }
    private String word(String strings){return strings.split("\\|")[lang];}
    private String auto(){return word("تمرير تلقائي|Auto-scroll|خودکار اسکرول|Gulir otomatis|Otomatik kaydır|স্বয়ংক্রিয় স্ক্রল|Défilement auto|Tatal automatik|پیمایش خودکار|Automatisch scrollen");}
    private String pause(){return word("إيقاف مؤقت|Pause|روکیں|Jeda|Duraklat|বিরতি|Pause|Jeda|مکث|Pause");}
    private String full(){return word("ملء الشاشة|Full screen|پوری اسکرین|Layar penuh|Tam ekran|পূর্ণ পর্দা|Plein écran|Skrin penuh|تمام صفحه|Vollbild");}
    private String exit(){return word("خروج من ملء الشاشة|Exit full screen|پوری اسکرین سے نکلیں|Keluar layar penuh|Tam ekrandan çık|পূর্ণ পর্দা থেকে বের হন|Quitter le plein écran|Keluar skrin penuh|خروج از تمام صفحه|Vollbild beenden");}
    private String gap(){return word("تباعد الأسطر|Line spacing|سطروں کا فاصلہ|Jarak baris|Satır aralığı|লাইনের ব্যবধান|Interligne|Jarak baris|فاصله خطوط|Zeilenabstand");}
    private String high(){return word("تباين عالٍ|High contrast|زیادہ تضاد|Kontras tinggi|Yüksek kontrast|উচ্চ কনট্রাস্ট|Contraste élevé|Kontras tinggi|کنتراست بالا|Hoher Kontrast");}
    private String easy(){return word("خط كبير وتباين عالٍ|Large text and high contrast|بڑا متن اور زیادہ تضاد|Teks besar dan kontras tinggi|Büyük yazı ve yüksek kontrast|বড় লেখা ও উচ্চ কনট্রাস্ট|Grand texte et contraste élevé|Teks besar dan kontras tinggi|متن درشت و کنتراست بالا|Große Schrift und hoher Kontrast");}
    private String settings(){return a.tr("Reading settings","إعدادات القراءة");}
    private TextView control(String symbol,String label,Runnable action){
        TextView b=a.button(symbol,action);
        b.setTextSize(19);b.setMinHeight(a.dp(48));b.setMinWidth(a.dp(48));
        b.setPadding(a.dp(3),0,a.dp(3),0);b.setContentDescription(label);
        if(android.os.Build.VERSION.SDK_INT>=26)b.setTooltipText(label);
        return b;
    }
    private void line(TextView t){
        t.setSingleLine(true);t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER);t.setPadding(0,0,0,0);
    }
    void header(){
        lang=Math.max(0,Arrays.asList(UiLanguage.CODES).indexOf(a.language));
        top=a.horizontal();
        top.addView(control(a.rtl()?"→":"←",a.tr("Go back","العودة إلى الشاشة السابقة"),a::goBack));
        LinearLayout mid=a.vertical();
        TextView title=a.heading(a.name(a.surah),18);line(title);
        mid.addView(title);
        a.readingStatus=a.label("",13,a.muted);line(a.readingStatus);
        mid.addView(a.readingStatus);a.weighted(top,mid);
        TextView jump=control("#",a.tr("Go to verse","انتقل إلى آية"),a::jump);
        top.addView(jump);
        top.addView(control("⚙",a.tr("Settings","الإعدادات"),a::settings));
        a.root.addView(top,new LinearLayout.LayoutParams(-1,-2));
        status();
    }
    void status(){
        String value=(a.activeJuz>=0?a.tr("Reading Juz ","قراءة الجزء ")+a.num(a.activeJuz+1)+" · ":"")
                +a.tr("Verse ","الآية ")+a.num(a.ayah)+" / "+a.num(a.verses.get(a.surah-1).size());
        if(!value.contentEquals(a.readingStatus.getText()))a.readingStatus.setText(value);
    }
    void footer(LinearLayout foot){
        bar=a.horizontal();
        a.weighted(bar,control("A−",a.tr("Decrease text size","تصغير الخط"),()->a.changeSize(-4)));
        a.weighted(bar,control("A+",a.tr("Increase text size","تكبير الخط"),()->a.changeSize(4)));
        a.weighted(bar,control("Aa",settings(),this::options));
        play=control("▶",auto(),this::toggle);a.weighted(bar,play);
        expand=control("↗",full(),this::toggleFocus);a.weighted(bar,expand);
        a.block(bar);
        bottom=a.vertical();
        a.dailyStatus=a.label("",13,a.accent);line(a.dailyStatus);a.updateDailyStatus();
        bottom.addView(a.dailyStatus);
        bottom.addView(foot);
        a.root.addView(bottom,new LinearLayout.LayoutParams(-1,-2));
        boolean compact=a.getResources().getConfiguration().screenHeightDp<480;
        if(compact)a.dailyStatus.setVisibility(View.GONE);
        if(focus)applyFocus(true);
    }
    boolean focused(){return focus;}
    private void toggleFocus(){
        stop();
        focus=!focus;
        if(!focus)bars(false);
        a.changeSize(0);
    }
    private void applyFocus(boolean enable){
        focus=enable;
        top.setVisibility(enable?View.GONE:View.VISIBLE);
        bottom.setVisibility(enable?View.GONE:View.VISIBLE);
        for(int i=0;i<3;i++)bar.getChildAt(i).setVisibility(enable?View.GONE:View.VISIBLE);
        expand.setText(enable?"×":"↗");expand.setContentDescription(enable?exit():full());
        if(android.os.Build.VERSION.SDK_INT>=26)expand.setTooltipText(enable?exit():full());
        bars(enable);
        a.root.requestApplyInsets();
    }
    private void bars(boolean hide){
        View decor=a.getWindow().getDecorView();
        if(android.os.Build.VERSION.SDK_INT>=30){
            WindowInsetsController c=a.getWindow().getInsetsController();
            if(c!=null){
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                if(hide)c.hide(WindowInsets.Type.systemBars());else c.show(WindowInsets.Type.systemBars());
            }
        }else{
            int flags=View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION;
            int old=decor.getSystemUiVisibility();
            decor.setSystemUiVisibility(hide?old|flags:old&~flags);
        }
    }
    boolean back(){
        if(!focus)return false;
        toggleFocus();return true;
    }

    void reset(boolean leave){
        stop();
        if(leave&&focus){bars(false);focus=false;}
    }
    void style(TextView text){
        text.setLineSpacing(a.dp(10),LINES[spacing]);
        if(contrast)text.setTextColor(a.mode==1?Color.WHITE:Color.BLACK);
    }
    int paper(){return contrast?(a.mode==1?Color.BLACK:Color.WHITE):a.card;}
    private void toggle(){
        if(running){stop();return;}
        if(a.restoringReading||a.list==null)return;
        running=true;previous=SystemClock.uptimeMillis();remainder=0;
        play.setText("Ⅱ");play.setContentDescription(pause());
        if(android.os.Build.VERSION.SDK_INT>=26)play.setTooltipText(pause());
        a.list.setKeepScreenOn(true);
        a.list.postOnAnimation(tick);
    }
    void stop(){
        if(!running)return;
        running=false;
        if(BuildConfig.DEBUG)android.util.Log.d("QuranAds","flow stopped offset "+a.readingOffset);
        a.list.removeCallbacks(tick);a.list.setKeepScreenOn(false);
        play.setText("▶");play.setContentDescription(auto());
        if(android.os.Build.VERSION.SDK_INT>=26)play.setTooltipText(auto());
        a.captureReadingPosition();a.save();
    }
    private final Runnable tick=new Runnable(){
        public void run(){
            if(!running)return;
            ListView v=a.list;
            if(!v.hasWindowFocus()||!v.isAttachedToWindow()||v.getChildCount()==0){stop();return;}
            int last=v.getCount()-2-v.getFirstVisiblePosition();
            int remaining=last<0?0:last>=v.getChildCount()?Integer.MAX_VALUE:v.getChildAt(last).getBottom()-v.getHeight();
            if(remaining<=0||!v.canScrollVertically(1)){stop();return;}
            long now=SystemClock.uptimeMillis();
            remainder+=Math.min(80L,now-previous)*a.dp(RATES[speed])/1000f;previous=now;
            int delta=(int)remainder;
            if(delta>0){remainder-=delta;v.scrollListBy(Math.min(delta,remaining));}
            v.postOnAnimation(this);
        }
    };
    private SeekBar slider(LinearLayout p,String title,int max,int initial,java.util.function.IntConsumer changed){
        TextView label=a.heading("",16);p.addView(label);
        SeekBar v=new SeekBar(a);v.setMax(max);v.setContentDescription(title);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1,a.dp(48)));
        v.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int n,boolean user){
                label.setText(title+"  ·  "+a.num(max==18?24+n*4:n+1));
                changed.accept(n);
            }
            public void onStartTrackingTouch(SeekBar v){}
            public void onStopTrackingTouch(SeekBar v){}
        });
        v.setProgress(initial);label.setText(title+"  ·  "+a.num(max==18?24+initial*4:initial+1));p.addView(v);return v;
    }
    private void options(){
        stop();a.captureReadingPosition();
        LinearLayout p=a.vertical();int d=a.dp(16);p.setPadding(d,d,d,d);p.setBackgroundColor(a.bg);
        ScrollView scroll=new ScrollView(a);scroll.addView(p);
        TextView preview=a.label(a.verses.get(0).get(0),a.size,a.fg);
        preview.setTypeface(a.quranFont);preview.setTextDirection(View.TEXT_DIRECTION_RTL);
        preview.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        preview.setTextSize(a.size);preview.setLineSpacing(a.dp(10),LINES[spacing]);
        preview.setPadding(d,d,d,d);
        CheckBox ink=new CheckBox(a);ink.setText(high());ink.setTextColor(a.fg);ink.setTextSize(17);ink.setMinHeight(a.dp(48));ink.setChecked(contrast);
        Runnable repaint=()->{preview.setTextColor(ink.isChecked()?(a.mode==1?Color.WHITE:Color.BLACK):a.fg);
            preview.setBackground(a.round(ink.isChecked()?(a.mode==1?Color.BLACK:Color.WHITE):a.card,16));};
        ink.setOnCheckedChangeListener((v,b)->repaint.run());repaint.run();
        HorizontalScrollView sample=new HorizontalScrollView(a);
        sample.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        sample.setFillViewport(true);sample.addView(preview);
        p.addView(sample,new LinearLayout.LayoutParams(-1,-2));
        TextView preset=a.button(easy(),()->{});p.addView(preset);
        SeekBar font=slider(p,a.tr("Reading font size","حجم خط القراءة"),18,(a.size-24)/4,n->preview.setTextSize(24+n*4));
        SeekBar gapBar=slider(p,gap(),2,spacing,n->preview.setLineSpacing(a.dp(10),LINES[n]));
        SeekBar rate=slider(p,auto(),4,speed,n->{});
        p.addView(ink);
        preset.setOnClickListener(v->{font.setProgress(Math.max(9,font.getProgress()));gapBar.setProgress(2);ink.setChecked(true);});
        new AlertDialog.Builder(a,a.dialogTheme()).setTitle(settings()).setView(scroll)
            .setNegativeButton(a.tr("Cancel","إلغاء"),null)
            .setPositiveButton(a.tr("Done","تم"),(dialog,w)->{
                speed=rate.getProgress();spacing=gapBar.getProgress();contrast=ink.isChecked();
                a.prefs.edit().putInt("flowSpeed",speed).putInt("lineGap",spacing).putBoolean("readerContrast",contrast).apply();
                a.changeSize(24+4*font.getProgress()-a.size);
            }).show();
    }
}
