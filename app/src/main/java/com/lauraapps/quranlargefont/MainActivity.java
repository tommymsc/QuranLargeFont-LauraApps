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

public class MainActivity extends Activity {
    SharedPreferences prefs;
    final ArrayList<ArrayList<String>> verses=new ArrayList<>();
    JSONArray names,juz;
    boolean ar,loaded=false;
    int mode,size,surah=1,ayah=1,bg,fg,card,accent,muted;
    String screen="home";
    LinearLayout root;
    ListView list;
    TextView readingStatus;
    String tr(String en,String arabic){return ar?arabic:en;}
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("reader",0);
        ar=prefs.getBoolean("arabic",getResources().getConfiguration().locale.getLanguage().equals("ar"));
        mode=Math.max(0,Math.min(2,prefs.getInt("mode",0)));
        size=Math.max(24,Math.min(64,prefs.getInt("size",36)));
        surah=prefs.getInt("sura",1); ayah=prefs.getInt("aya",1);
        try{load();loaded=true;home();}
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
        palette();getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(mode==1?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|(android.os.Build.VERSION.SDK_INT>=26?View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0));
        root=vertical();root.setBackgroundColor(bg);root.setLayoutDirection(ar?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        root.setPadding(dp(16),dp(8),dp(16),dp(8));
        root.setOnApplyWindowInsetsListener((v,insets)->{
            if(android.os.Build.VERSION.SDK_INT>=35){
                android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(dp(16)+i.left,dp(8)+i.top,dp(16)+i.right,dp(8)+i.bottom);
            }return insets;
        });
        setContentView(root);root.requestApplyInsets();
    }
    TextView label(String s,float sp,int c){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(c);t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);t.setPadding(dp(3),dp(4),dp(3),dp(4));return t;}
    TextView heading(String s,int sp){TextView t=label(s,sp,fg);t.setTypeface(null,Typeface.BOLD);return t;}
    TextView button(String s,Runnable r){TextView t=label(s,16,accent);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(48));t.setPadding(dp(10),dp(8),dp(10),dp(8));t.setBackground(round(card,12));t.setFocusable(true);t.setOnClickListener(v->r.run());return t;}
    void weighted(LinearLayout r,View v){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),0,dp(3),0);r.addView(v,lp);}
    void block(View v){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(4),0,dp(4));root.addView(v,lp);}
    void header(String title,boolean back){LinearLayout h=horizontal();if(back)h.addView(button(tr("Back","رجوع"),this::home));h.addView(heading(title,22),new LinearLayout.LayoutParams(0,-2,1));h.addView(button(tr("Settings","الإعدادات"),this::settings));block(h);}
    ListView makeList(){ListView l=new ListView(this);l.setDivider(null);root.addView(l,new LinearLayout.LayoutParams(-1,0,1));return l;}
    View item(String n,String title,String sub){
        LinearLayout outer=vertical();outer.setPadding(0,dp(3),0,dp(3));
        LinearLayout r=horizontal();r.setPadding(dp(12),dp(8),dp(12),dp(8));r.setBackground(round(card,14));
        TextView number=label(n,16,accent);number.setGravity(Gravity.CENTER);number.setMinWidth(dp(40));r.addView(number);
        LinearLayout texts=vertical();texts.addView(heading(title,18));texts.addView(label(sub,13,muted));r.addView(texts,new LinearLayout.LayoutParams(0,-2,1));outer.addView(r);return outer;
    }
    abstract class Items extends BaseAdapter {public Object getItem(int i){return i;}public long getItemId(int i){return i;}}
    String normalize(String s){
        String x=java.text.Normalizer.normalize(s.toLowerCase(Locale.ROOT),java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").replace("أ","ا").replace("إ","ا").replace("آ","ا").replace("ـ","").trim();
        for(int i=0;i<10;i++)x=x.replace((char)('٠'+i),(char)('0'+i)).replace((char)('۰'+i),(char)('0'+i));return x;
    }
    void home(){
        screen="home";base();header(tr("The Holy Quran","القرآن الكريم"),false);
        block(label(tr("Comfortable reading • Always offline","قراءة مريحة • دون إنترنت"),15,muted));
        LinearLayout resume=vertical();resume.setBackground(round(accent,20));resume.setPadding(dp(16),dp(15),dp(16),dp(15));
        int on=mode==1?Color.parseColor("#10251C"):Color.WHITE;
        resume.addView(label(tr("CONTINUE READING","تابع القراءة"),13,on));
        TextView t=label(name(surah),26,on);t.setTypeface(null,Typeface.BOLD);resume.addView(t);resume.addView(label(tr("Verse ","الآية ")+num(ayah),16,on));
        resume.setFocusable(true);resume.setOnClickListener(v->reader(surah,ayah));block(resume);
        LinearLayout nav=horizontal();weighted(nav,button(tr("Juz","الأجزاء"),this::juzPage));weighted(nav,button(tr("Bookmarks","العلامات"),this::bookmarks));block(nav);
        block(heading(tr("Surahs","السور"),20));
        EditText search=new EditText(this);search.setSingleLine();search.setTextColor(fg);search.setHintTextColor(muted);search.setTextSize(16);search.setHint(tr("Search surah or number","ابحث عن سورة أو رقم"));search.setPadding(dp(14),dp(9),dp(14),dp(9));search.setBackground(round(card,14));block(search);
        list=makeList();ArrayList<Integer> ids=new ArrayList<>();for(int i=1;i<=114;i++)ids.add(i);
        Items ad=new Items(){public int getCount(){return ids.size();}public View getView(int i,View v,ViewGroup g){int s=ids.get(i);return item(num(s),name(s),ar?"عدد الآيات "+num(verses.get(s-1).size()):arabicName(s)+" • "+verses.get(s-1).size()+" verses");}};
        list.setAdapter(ad);list.setOnItemClickListener((x,v,i,id)->reader(ids.get(i),1));
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int c){ids.clear();String q=normalize(s.toString());for(int i=1;i<=114;i++){JSONObject o=names.optJSONObject(i-1);if(normalize(o.optString("en")+" "+o.optString("ar")+" "+i).contains(q))ids.add(i);}ad.notifyDataSetChanged();}public void afterTextChanged(Editable e){}});
    }
    void reader(int s,int a){
        if(!loaded||s<1||s>114||a<1||a>verses.get(s-1).size())return;
        surah=s;ayah=a;screen="reader";save();base();header(name(s),true);
        LinearLayout controls=horizontal();TextView smaller=button("A−",()->changeSize(-4));smaller.setContentDescription(tr("Decrease text size","تصغير الخط"));weighted(controls,smaller);
        TextView larger=button("A+",()->changeSize(4));larger.setContentDescription(tr("Increase text size","تكبير الخط"));weighted(controls,larger);weighted(controls,button(tr("Go to","انتقال"),this::jump));block(controls);
        readingStatus=label(tr("Verse ","الآية ")+num(a)+" / "+num(verses.get(s-1).size()),14,muted);block(readingStatus);
        list=makeList();
        list.setAdapter(new Items(){public int getCount(){return verses.get(s-1).size();}public View getView(int i,View old,ViewGroup g){
            int av=i+1;LinearLayout box=vertical();box.setPadding(dp(14),dp(12),dp(14),dp(14));box.setBackground(round(card,16));
            LinearLayout top=horizontal();top.addView(label(tr("Verse ","الآية ")+num(av),14,muted),new LinearLayout.LayoutParams(0,-2,1));
            top.addView(button(isMarked(s,av)?tr("Saved","محفوظة"):tr("Save","حفظ"),()->{toggle(s,av);notifyDataSetChanged();}));box.addView(top);
            TextView text=label(verses.get(s-1).get(i),size,fg);text.setTypeface(Typeface.create("serif",Typeface.NORMAL));text.setTextDirection(View.TEXT_DIRECTION_RTL);text.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);text.setGravity(Gravity.RIGHT);
            text.setLineSpacing(dp(8),1.30f);text.setPadding(dp(5),dp(14),dp(5),dp(14));box.addView(text);
            LinearLayout wrap=vertical();wrap.setPadding(0,dp(4),0,dp(4));wrap.addView(box);return wrap;
        }});
        list.setSelection(a-1);
        list.setOnScrollListener(new AbsListView.OnScrollListener(){public void onScrollStateChanged(AbsListView v,int state){if(state==SCROLL_STATE_IDLE)save();}public void onScroll(AbsListView v,int first,int visible,int total){if(visible>0&&v==list&&screen.equals("reader")){ayah=first+1;readingStatus.setText(tr("Verse ","الآية ")+num(ayah)+" / "+num(total));}}});
        LinearLayout foot=horizontal();if(s>1)weighted(foot,button(tr("Previous surah","السورة السابقة"),()->reader(s-1,1)));if(s<114)weighted(foot,button(tr("Next surah","السورة التالية"),()->reader(s+1,1)));block(foot);
    }
    void changeSize(int d){int a=ayah;size=Math.max(24,Math.min(64,size+d));prefs.edit().putInt("size",size).apply();reader(surah,a);}
    void jump(){
        EditText e=new EditText(this);e.setInputType(InputType.TYPE_CLASS_NUMBER);e.setHint("1 – "+verses.get(surah-1).size());
        new AlertDialog.Builder(this,dialogTheme()).setTitle(tr("Go to verse","انتقل إلى آية")).setView(e).setPositiveButton(tr("Go","انتقال"),(d,w)->{try{int a=Integer.parseInt(normalize(e.getText().toString()));if(a>=1&&a<=verses.get(surah-1).size()){reader(surah,a);return;}}catch(Exception ignored){}Toast.makeText(this,tr("Invalid verse","رقم آية غير صالح"),Toast.LENGTH_SHORT).show();}).setNegativeButton(tr("Cancel","إلغاء"),null).show();
    }
    Set<String> marks(){return new HashSet<>(prefs.getStringSet("marks",Collections.emptySet()));}
    boolean isMarked(int s,int a){return marks().contains(s+":"+a);}
    void toggle(int s,int a){Set<String> m=marks();String k=s+":"+a;if(!m.add(k))m.remove(k);prefs.edit().putStringSet("marks",m).apply();}
    void bookmarks(){
        screen="bookmarks";base();header(tr("Bookmarks","العلامات"),true);
        ArrayList<String> m=new ArrayList<>(marks());Collections.sort(m,(left,right)->{String[] l=left.split(":"),r=right.split(":");return Integer.compare(Integer.parseInt(l[0])*1000+Integer.parseInt(l[1]),Integer.parseInt(r[0])*1000+Integer.parseInt(r[1]));});
        if(m.isEmpty()){block(label(tr("Save a verse while reading to find it here.","احفظ آية أثناء القراءة لتجدها هنا."),18,muted));return;}
        list=makeList();list.setAdapter(new Items(){public int getCount(){return m.size();}public View getView(int i,View v,ViewGroup g){String[] k=m.get(i).split(":");return item(num(Integer.parseInt(k[0])),name(Integer.parseInt(k[0])),tr("Verse ","الآية ")+num(Integer.parseInt(k[1])));}});
        list.setOnItemClickListener((x,v,i,id)->{String[] k=m.get(i).split(":");reader(Integer.parseInt(k[0]),Integer.parseInt(k[1]));});
    }
    void juzPage(){
        screen="juz";base();header(tr("30 Juz","الأجزاء الثلاثون"),true);list=makeList();
        list.setAdapter(new Items(){public int getCount(){return 30;}public View getView(int i,View v,ViewGroup g){JSONArray a=juz.optJSONArray(i);return item(num(i+1),tr("Juz ","الجزء ")+num(i+1),name(a.optInt(0))+" • "+num(a.optInt(1)));}});
        list.setOnItemClickListener((x,v,i,id)->{JSONArray a=juz.optJSONArray(i);reader(a.optInt(0),a.optInt(1));});
    }
    int dialogTheme(){return mode==1?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert;}
    void refresh(){switch(screen){case "reader":reader(surah,ayah);break;case "juz":juzPage();break;case "bookmarks":bookmarks();break;default:home();}}
    AlertDialog activeDialog;
    void settings(){
        save();LinearLayout panel=vertical();panel.setPadding(dp(18),dp(10),dp(18),dp(10));
        panel.addView(label(tr("Appearance","المظهر"),18,fg));
        String[] themes={tr("Light","فاتح"),tr("Dark","داكن"),tr("Sepia","بني هادئ")};
        for(int i=0;i<3;i++){final int n=i;panel.addView(button(themes[i]+(mode==i?" ✓":""),()->{mode=n;prefs.edit().putInt("mode",mode).apply();activeDialog.dismiss();refresh();}));}
        panel.addView(label(tr("Reading size","حجم خط القراءة")+" • "+num(size),18,fg));
        SeekBar seek=new SeekBar(this);seek.setMax(10);seek.setProgress((size-24)/4);seek.setContentDescription(tr("Reading font size","حجم خط القراءة"));panel.addView(seek);
        TextView preview=label(verses.get(surah-1).get(ayah-1),size,fg);preview.setMaxLines(3);preview.setTextDirection(View.TEXT_DIRECTION_RTL);panel.addView(preview);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean user){size=24+p*4;preview.setTextSize(size);prefs.edit().putInt("size",size).apply();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        panel.addView(button(ar?"English":"العربية",()->{ar=!ar;prefs.edit().putBoolean("arabic",ar).apply();activeDialog.dismiss();refresh();}));
        panel.addView(button(tr("Text source & license","مصدر النص والترخيص"),()->new AlertDialog.Builder(this,dialogTheme()).setTitle("Tanzil Project").setMessage(tr("Quran text: Tanzil Project, CC BY 3.0. Verbatim text. Original copyright notice included in the bundled source. https://tanzil.net/docs/text_license","نص القرآن: مشروع تنزيل، CC BY 3.0. النص دون تغيير. إشعار حقوق النشر مرفق مع النص الأصلي. https://tanzil.net/docs/text_license")).setPositiveButton(tr("Close","إغلاق"),null).setNeutralButton("tanzil.net",(d,w)->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://tanzil.net/docs/text_license")));}catch(Exception ignored){}}).show()));
        ScrollView scroll=new ScrollView(this);scroll.addView(panel);
        activeDialog=new AlertDialog.Builder(this,dialogTheme()).setTitle(tr("Reading settings","إعدادات القراءة")).setView(scroll).setPositiveButton(tr("Done","تم"),(d,w)->refresh()).create();
        activeDialog.show();
    }
    void save(){if(loaded)prefs.edit().putInt("sura",surah).putInt("aya",ayah).apply();}
    @Override protected void onPause(){save();super.onPause();}
    @Override public void onBackPressed(){if(loaded&&!screen.equals("home")){save();home();}else super.onBackPressed();}
}
