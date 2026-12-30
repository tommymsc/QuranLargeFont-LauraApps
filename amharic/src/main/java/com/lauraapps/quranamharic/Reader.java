package com.lauraapps.quranamharic;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.text.*;
import android.text.util.Linkify;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public final class Reader extends Activity {
    SharedPreferences prefs;
    Typeface arabic;
    LinearLayout root;
    ListView list;
    boolean night,english,reading,savedOnly,loaded;
    int ink,muted,paper,bg,teal,mode,scale,chapter,homeTop;
    String query="";
    final ArrayList<Verse> all=new ArrayList<>();
    final ArrayList<Integer> starts=new ArrayList<>();
    final String[] names=new String[115],arNames=new String[115];
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    int ticket;
    static String norm(String s){
        return s.toLowerCase(Locale.ROOT).replaceAll("[\\u064B-\\u065F\\u0670\\u06D6-\\u06EDـ' -]","").replaceAll("[إأآٱ]","ا");
    }
    static class Verse {
        int s,n,id;
        String ar,am,note,key;
        Verse(int s,int n,int id,String ar,JSONObject row)throws Exception{
            this.s=s;this.n=n;this.id=id;this.ar=ar;
            am=row.getString("text");note=row.optString("footnotes","");
            key=norm(ar)+"|"+norm(am);
        }
        String ref(){return s+":"+n;}
    }
    String tr(String a,String e){return english?e:a;}
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    String file(String path)throws Exception{
        try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open(path),"UTF-8"))){
            StringBuilder b=new StringBuilder();String l;
            while((l=r.readLine())!=null)b.append(l).append('\n');
            return b.toString();
        }
    }
    void readData()throws Exception{
        JSONArray m=new JSONObject(file("metadata.json")).getJSONArray("surahs");
        try(BufferedReader lines=new BufferedReader(new InputStreamReader(getAssets().open("quran-uthmani.txt"),"UTF-8"))){
            for(int s=1;s<=114;s++){
                starts.add(all.size());
                names[s]=m.getJSONObject(s-1).getString("en");
                arNames[s]=m.getJSONObject(s-1).getString("ar");
                JSONArray rows=new JSONArray(file("am"+s+".json"));
                for(int n=1;n<=rows.length();n++){
                    String line=lines.readLine();
                    if(!line.startsWith(s+"|"+n+"|"))throw new IOException();
                    all.add(new Verse(s,n,all.size(),line.split("[|]",3)[2],rows.getJSONObject(n-1)));
                }
            }
            starts.add(all.size());if(all.size()!=6236)throw new IOException();
        }
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        prefs=getSharedPreferences("reader",0);
        english=prefs.getBoolean("english",false);
        night=prefs.getBoolean("night",false);scale=prefs.getInt("scale",0);mode=prefs.getInt("mode",0);
        arabic=Typeface.createFromAsset(getAssets(),"AmiriQuran.ttf");
        shell();root.addView(label("ቁርኣን  ·  القرآن",26,teal,true));
        if(b!=null){savedOnly=b.getBoolean("saved");query=b.getString("query","");homeTop=b.getInt("top");}
        worker.execute(()->{
            try{readData();runOnUiThread(()->{
                if(isDestroyed())return;loaded=true;
                if(b!=null && b.getBoolean("read"))open(prefs.getInt("last",0));else home();
            });}catch(Exception ex){runOnUiThread(()->root.addView(label("Unable to open verified text.",18,ink,false)));}
        });
    }
    GradientDrawable panel(int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    LinearLayout box(boolean row){
        LinearLayout v=new LinearLayout(this);v.setOrientation(row?0:1);v.setGravity(row?Gravity.CENTER_VERTICAL:Gravity.START);return v;
    }
    void flex(LinearLayout v,View item){v.addView(item,new LinearLayout.LayoutParams(0,-2,1));}
    TextView label(String s,int size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);
        v.setPadding(dp(8),dp(5),dp(8),dp(5));if(bold)v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }
    TextView btn(String s,boolean on,Runnable action){
        TextView v=label(s,15,on?0xffffffff:teal,true);v.setGravity(Gravity.CENTER);v.setMinWidth(dp(48));v.setMinHeight(dp(48));
        v.setBackground(panel(on?0xff096254:paper,14));v.setOnClickListener(x->action.run());v.setFocusable(true);return v;
    }
    void shell(){
        ticket++;
        ink=night?0xffeef4ed:0xff153731;muted=night?0xffadc3bc:0xff536c65;
        bg=night?0xff0e201e:0xfff4f3eb;paper=night?0xff18332e:0xffffffff;teal=night?0xff8ce1c7:0xff096254;
        root=box(false);root.setBackgroundColor(bg);
        root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(dp(12)+i.getSystemWindowInsetLeft(),dp(8)+i.getSystemWindowInsetTop(),dp(12)+i.getSystemWindowInsetRight(),dp(6)+i.getSystemWindowInsetBottom());return i;});
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(night?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|(Build.VERSION.SDK_INT>=26?View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0));
        setContentView(root);
        list=new ListView(this);list.setDivider(null);list.setDividerHeight(dp(7));list.setVerticalScrollBarEnabled(true);
    }
    void addList(){root.addView(list,new LinearLayout.LayoutParams(-1,0,1));}
    int current(){return Math.min(starts.get(chapter)-1,starts.get(chapter-1)+Math.max(0,list.getFirstVisiblePosition()));}
    void remember(){if(reading&&loaded)prefs.edit().putInt("last",current()).apply();}
    void nightMode(){
        night=!night;prefs.edit().putBoolean("night",night).apply();if(reading)open(current());else home();
    }
    void home(){
        reading=false;shell();
        LinearLayout top=box(true);
        flex(top,label(tr("ቁርኣን","Quran"),25,ink,true));
        top.addView(btn(english?"አማርኛ":"EN",false,()->{english=!english;prefs.edit().putBoolean("english",english).apply();home();}));
        top.addView(btn(night?"☀":"☾",false,this::nightMode));top.addView(btn("ⓘ",false,this::sources));root.addView(top);
        int last=prefs.getInt("last",0);
        Verse v=all.get(last);LinearLayout hero=box(false);hero.setBackground(panel(0xff084f45,22));
        hero.setPadding(dp(12),dp(10),dp(12),dp(12));
        hero.addView(label(prefs.contains("last")?tr("ማንበብ ይቀጥሉ","CONTINUE READING"):tr("ማንበብ ይጀምሩ","START READING"),14,0xfff5d693,true));
        LinearLayout line=box(true);flex(line,label(names[v.s]+"   "+v.ref(),22,Color.WHITE,true));
        line.addView(label("→",26,Color.WHITE,true));hero.addView(line);hero.setOnClickListener(x->open(last));
        root.addView(hero,new LinearLayout.LayoutParams(-1,-2));
        EditText input=new EditText(this);input.setSingleLine();input.setTextColor(ink);input.setTextSize(16);
        input.setHintTextColor(muted);input.setHint(tr("ሱራ ወይም አንቀጽ ይፈልጉ  ·  2:255","Search surah, text or 2:255"));input.setText(query);input.setMinHeight(dp(54));
        root.addView(input);
        LinearLayout tabs=box(true);
        for(int k=0;k<2;k++){boolean saved=k==1;
            flex(tabs,btn(saved?tr("★  ዕልባቶች","★  Saved"):tr("ሱራዎች  ·  114","Surahs  ·  114"),savedOnly==saved,()->{savedOnly=saved;homeTop=0;home();}));}
        root.addView(tabs);addList();
        input.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){query=s.toString();homeTop=0;refresh();}
        });
        refresh();
    }
    boolean pinned(Verse v){return prefs.getBoolean("b"+v.id,false);}
    void refresh(){
        int job=++ticket;String q=query.trim();boolean saved=savedOnly;
        worker.execute(()->{
            ArrayList<Integer> ids=new ArrayList<>();String term=norm(q);
            if(!saved)for(int i=1;i<=114;i++)if(q.isEmpty()||q.equals(""+i)||(!term.isEmpty()&&norm(names[i]+arNames[i]).contains(term)))ids.add(-i);
            if(saved||!q.isEmpty())for(Verse v:all)if((!saved||pinned(v))&&(q.isEmpty()||v.ref().equals(q)||(!term.isEmpty()&&v.key.contains(term))))ids.add(v.id);
            runOnUiThread(()->{
                if(ticket!=job||isDestroyed())return;
                list.setAdapter(new BaseAdapter(){
                    public int getCount(){return Math.max(1,ids.size());}
                    public Object getItem(int i){return ids.isEmpty()?null:ids.get(i);}
                    public long getItemId(int i){return i;}
                    public View getView(int i,View old,ViewGroup parent){
                        if(ids.isEmpty())return label(saved&&q.isEmpty()?tr("አንቀጽ ለማስቀመጥ ☆ ይጫኑ","Tap ☆ beside a verse to save it."):tr("ምንም አልተገኘም","No matches"),17,muted,false);
                        int id=ids.get(i);LinearLayout card=box(false);card.setBackground(panel(paper,16));card.setPadding(dp(6),dp(8),dp(6),dp(8));
                        LinearLayout row=box(true);card.addView(row);
                        if(id<0){int s=-id;row.addView(label(String.format(Locale.US,"%02d",s),15,teal,true));
                            LinearLayout mid=box(false);mid.addView(label(names[s],17,ink,true));mid.addView(label((starts.get(s)-starts.get(s-1))+tr(" አንቀጾች"," verses"),13,muted,false));flex(row,mid);
                            TextView ar=label(arNames[s],21,teal,false);ar.setTypeface(arabic);row.addView(ar);
                        }else{Verse v=all.get(id);row.addView(label(names[v.s]+"    "+v.ref(),15,teal,true));TextView am=label(v.am,17,ink,false);am.setMaxLines(3);card.addView(am);
                            if(v.ar.contains(q)&&!q.isEmpty())card.addView(label(v.ar,19,ink,false));}
                        card.setOnClickListener(x->{homeTop=list.getFirstVisiblePosition();open(id<0?starts.get(-id-1):id);});return card;
                    }
                });list.setSelection(homeTop);
            });
        });
    }
    void open(int id){
        reading=true;chapter=all.get(id).s;int first=starts.get(chapter-1),count=starts.get(chapter)-first;
        prefs.edit().putInt("last",id).apply();shell();
        LinearLayout bar=box(true);bar.addView(btn("←",false,this::back));
        flex(bar,label(names[chapter],18,ink,true));bar.addView(btn(night?"☀":"☾",false,this::nightMode));bar.addView(btn("Aa",false,this::settings));root.addView(bar);
        LinearLayout modes=box(true);
        String[] titles={tr("ሁለቱም","Both"),"አማርኛ","العربية"};
        for(int k=0;k<3;k++){int pos=k;flex(modes,btn(titles[k],mode==k,()->{mode=pos;prefs.edit().putInt("mode",mode).apply();open(current());}));}
        root.addView(modes);addList();
        list.setAdapter(new BaseAdapter(){
            public int getCount(){return count;}
            public Verse getItem(int i){return all.get(first+i);}
            public long getItemId(int i){return first+i;}
            public View getView(int i,View old,ViewGroup parent){
                Verse v=getItem(i);LinearLayout card=box(false);card.setBackground(panel(paper,18));card.setPadding(dp(9),dp(6),dp(9),dp(15));
                LinearLayout head=box(true);flex(head,label(v.ref(),15,teal,true));
                TextView star=btn(pinned(v)?"★":"☆",false,()->{});
                star.setTextSize(25);star.setContentDescription(tr("ዕልባት","Bookmark")+" "+v.ref());
                star.setOnClickListener(x->{boolean value=!pinned(v);prefs.edit().putBoolean("b"+v.id,value).apply();star.setText(value?"★":"☆");});
                head.addView(star);card.addView(head);
                if(mode!=1){
                    TextView a=label(v.ar,29+scale,ink,false);a.setTypeface(arabic);a.setTextDirection(View.TEXT_DIRECTION_RTL);a.setGravity(Gravity.RIGHT);a.setLineSpacing(dp(6),1.1f);a.setTextIsSelectable(true);card.addView(a,-1,-2);
                }
                if(mode!=2){
                    TextView am=label(v.am,20+scale,ink,false);am.setTextDirection(View.TEXT_DIRECTION_LTR);am.setLineSpacing(dp(5),1.16f);am.setTextIsSelectable(true);card.addView(am,-1,-2);
                    if(!v.note.isEmpty())card.addView(btn(tr("ማብራሪያ","Footnote"),false,()->dialog(v.ref(),v.note)));
                }
                if(i==count-1 && v.s<114)card.addView(btn(names[v.s+1]+"  →",true,()->open(first+count)),-1,-2);
                return card;
            }
        });
        list.setSelectionFromTop(id-first,0);
    }
    void settings(){
        int[] sizes={-3,0,4,8,13};
        new AlertDialog.Builder(this).setTitle(tr("የፊደል መጠን","Text size"))
            .setItems(new String[]{"17  /  26","20  /  29","24  /  33","28  /  37","33  /  42"},(d,i)->{
                scale=sizes[i];prefs.edit().putInt("scale",scale).apply();open(current());
            }).show();
    }
    void dialog(String title,String text){
        ScrollView sc=new ScrollView(this);sc.setBackgroundColor(paper);TextView body=label(text,17,ink,false);body.setPadding(dp(20),dp(16),dp(20),dp(20));body.setLineSpacing(dp(4),1.1f);
        body.setLinkTextColor(teal);Linkify.addLinks(body,Linkify.WEB_URLS);sc.addView(body);
        new AlertDialog.Builder(this).setTitle(title).setView(sc).setPositiveButton(android.R.string.ok,null).show();
    }
    void sources(){
        try{
            String s=file("quran-uthmani.txt");
            dialog(tr("ምንጮች","Sources"),"የአማርኛ ትርጉም • በመሐመድ ሳዲቅ\nAmharic translation of the meanings • v1.1.2\nMuhammad Sadiq and Muhammed al-Thani Habib • Rowwad Translation Center\nEncyclopedia of the Noble Quran • QuranEnc.com\nhttps://quranenc.com/am/browse/amharic_sadiq\nhttps://quranenc.com/en/home/api\n\nArabic • Tanzil Project, Uthmani 1.1\nhttps://tanzil.net\n"+s.substring(s.indexOf('#'))+"\nAmiri Quran\n"+file("OFL.txt"));
        }catch(Exception ex){Toast.makeText(this,"QuranEnc.com • Tanzil.net",Toast.LENGTH_LONG).show();}
    }
    void back(){if(reading){remember();home();}else if(!query.isEmpty()||savedOnly){query="";savedOnly=false;homeTop=0;home();}else finish();}
    @Override public void onBackPressed(){back();}
    @Override public void onSaveInstanceState(Bundle b){
        remember();b.putBoolean("read",reading);b.putString("query",query);b.putBoolean("saved",savedOnly);b.putInt("top",reading?homeTop:list.getFirstVisiblePosition());super.onSaveInstanceState(b);
    }
    @Override public void onPause(){remember();super.onPause();}
    @Override public void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
