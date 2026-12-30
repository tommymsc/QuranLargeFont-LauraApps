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
    int ink,muted,paper,bg,teal,mode,arSize,amSize,chapter,homeTop;
    boolean focus,wide,awake;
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
        night=prefs.getBoolean("night",false);arSize=prefs.getInt("arSize",29);amSize=prefs.getInt("amSize",20);
        wide=prefs.getBoolean("wide",false);focus=prefs.getBoolean("focus",false);awake=prefs.getBoolean("awake",false);mode=prefs.getInt("mode",0);
        arabic=Typeface.createFromAsset(getAssets(),"AmiriQuran.ttf");
        shell();root.addView(label("ቁርኣን  ·  القرآن",26,teal,true));
        if(b!=null){savedOnly=b.getBoolean("saved");query=b.getString("query","");homeTop=b.getInt("top");}
        worker.execute(()->{
            try{readData();runOnUiThread(()->{
                if(isDestroyed())return;loaded=true;
                if(b!=null && b.getBoolean("read"))resumeVerse(prefs.getInt("last",0));else home();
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
        v.setBackground(panel(on?0xff00614e:paper,14));v.setOnClickListener(x->action.run());v.setFocusable(true);return v;
    }
    int pale(){return night?0xff203e36:0xffe5ede6;}
    void gap(LinearLayout b,int n){b.addView(new View(this),-1,dp(n));}
    ImageButton icon(int type,String title,Runnable action){
        ImageButton v=new ImageButton(this);v.setBackgroundResource(android.R.drawable.list_selector_background);
        v.setImageDrawable(new Art(type,teal));v.setScaleType(ImageView.ScaleType.FIT_XY);
        v.setPadding(dp(13),dp(13),dp(13),dp(13));v.setContentDescription(title);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(48),dp(48)));v.setOnClickListener(x->action.run());return v;
    }
    ImageButton themeIcon(){return icon(night?Art.SUN:Art.MOON,night?tr("ቀን","Light mode"):tr("ሌሊት","Dark mode"),this::nightMode);}
    LinearLayout segment(){
        LinearLayout row=box(true);row.setBackground(panel(pale(),16));row.setPadding(dp(3),dp(3),dp(3),dp(3));return row;
    }
    void tab(LinearLayout row,String title,boolean active,Runnable action){
        TextView v=btn(title,active,action);
        if(!active)v.setBackground(null);
        v.setSelected(active);v.setPadding(dp(3),dp(4),dp(3),dp(4));flex(row,v);
    }
    void shell(){
        ticket++;
        ink=night?0xffeef4ed:0xff153731;muted=night?0xffadc3bc:0xff536c65;
        bg=night?0xff0e201e:0xfff6f6ef;paper=night?0xff142f2a:0xffffffff;teal=night?0xff8ce1c7:0xff00614e;
        root=box(false);root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);root.setBackgroundColor(bg);
        root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(dp(16)+i.getSystemWindowInsetLeft(),dp(5)+i.getSystemWindowInsetTop(),dp(16)+i.getSystemWindowInsetRight(),dp(6)+i.getSystemWindowInsetBottom());return i;});
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(night?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|(Build.VERSION.SDK_INT>=26?View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0));
        setContentView(root);
        list=new ListView(this);list.setDivider(null);list.setDividerHeight(dp(8));list.setPadding(0,dp(10),0,dp(6));list.setClipToPadding(true);list.setVerticalScrollBarEnabled(true);
    }
    void addList(){root.addView(list,new LinearLayout.LayoutParams(-1,0,1));}
    int current(){return Math.min(starts.get(chapter)-1,starts.get(chapter-1)+Math.max(0,list.getFirstVisiblePosition()));}
    int offset(){return list.getChildCount()==0?0:Math.min(0,list.getChildAt(0).getTop()-list.getPaddingTop());}
    void remember(){
        if(reading&&loaded&&list.getChildCount()>0)prefs.edit().putInt("last",current()).putInt("offset",offset()).putInt("width",list.getWidth()).apply();
    }
    void resumeVerse(int id){
        int width=getResources().getDisplayMetrics().widthPixels-dp(16)*2;
        open(id,Math.abs(width-prefs.getInt("width",0))<3?prefs.getInt("offset",0):0);
    }
    void nightMode(){
        night=!night;prefs.edit().putBoolean("night",night).apply();if(reading)open(current(),offset());else home();
    }
    void home(){
        reading=false;shell();
        LinearLayout top=box(true);
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.book);logo.setBackground(panel(teal,12));logo.setClipToOutline(true);
        top.addView(logo,dp(37),dp(37));
        flex(top,label(tr("ቁርኣን","Quran"),24,ink,true));
        TextView lang=btn(english?"አማርኛ":"EN",false,()->{english=!english;prefs.edit().putBoolean("english",english).apply();home();});
        lang.setTextSize(14);lang.setBackground(null);top.addView(lang);
        top.addView(themeIcon());top.addView(icon(Art.INFO,tr("ምንጮች","Sources"),this::sources));root.addView(top);
        int last=prefs.getInt("last",0);
        Verse v=all.get(last);LinearLayout hero=box(false);
        hero.setBackground(panel(0xff084f45,22));hero.setClipToOutline(true);
        Art scene=new Art(Art.SKY,0);
        FrameLayout cover=new FrameLayout(this){
            @Override protected void dispatchDraw(android.graphics.Canvas c){
                scene.setBounds(0,0,getWidth(),getHeight());scene.draw(c);super.dispatchDraw(c);
            }
        };cover.setBackground(panel(0xff084f45,22));cover.setClipToOutline(true);
        hero.setBackground(null);hero.setClipToOutline(false);
        hero.setPadding(dp(12),dp(12),getResources().getDisplayMetrics().widthPixels*38/100,dp(14));
        TextView small=label(prefs.contains("last")?tr("ማንበብ ይቀጥሉ","CONTINUE READING"):tr("ማንበብ ይጀምሩ","START READING"),13,0xffffdc94,true);
        small.setLetterSpacing(.04f);hero.addView(small);
        TextView title=label(names[v.s],25,Color.WHITE,true);title.setTypeface(Typeface.SERIF,Typeface.BOLD);hero.addView(title);
        LinearLayout action=box(true);TextView pos=label(tr("አንቀጽ  ","Verse  ")+v.ref()+"   →",14,0xff074436,true);
        pos.setBackground(panel(0xffffdfa0,24));pos.setPadding(dp(13),dp(7),dp(13),dp(7));action.setPadding(dp(7),dp(5),0,0);
        action.addView(pos);hero.addView(action);cover.addView(hero,-1,-2);cover.setOnClickListener(x->resumeVerse(last));cover.setFocusable(true);
        FrameLayout header=new FrameLayout(this);header.addView(cover,-1,-2);header.setPadding(0,dp(9),0,dp(12));root.addView(header);
        LinearLayout search=box(true);search.setBackground(panel(paper,16));
        EditText input=new EditText(this);input.setSingleLine();input.setTextColor(ink);input.setTextSize(16);input.setBackground(null);
        input.setHintTextColor(muted);input.setHint(tr("ሱራ ወይም አንቀጽ ይፈልጉ  ·  2:255","Search surah, text or 2:255"));input.setText(query);input.setMinHeight(dp(52));
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        search.addView(icon(Art.SEARCH,tr("ፈልግ","Search"),()->{input.requestFocus();getSystemService(android.view.inputmethod.InputMethodManager.class).showSoftInput(input,0);}));
        flex(search,input);
        ImageButton clear=icon(Art.CLOSE,tr("አጽዳ","Clear"),()->input.setText(""));clear.setVisibility(query.isEmpty()?View.GONE:View.VISIBLE);search.addView(clear);
        root.addView(search);gap(root,12);
        LinearLayout tabs=segment();
        for(int k=0;k<2;k++){boolean saved=k==1;
            tab(tabs,saved?tr("ዕልባቶች","Saved"):tr("ሱራዎች  ·  114","Surahs  ·  114"),savedOnly==saved,()->{savedOnly=saved;homeTop=0;home();});}
        root.addView(tabs);addList();
        root.addOnLayoutChangeListener((v0,l,t,r,b,ol,ot,or,ob)->header.setVisibility(b-t<dp(500)||!input.getText().toString().isEmpty()?View.GONE:View.VISIBLE));
        header.setVisibility(query.isEmpty()?View.VISIBLE:View.GONE);
        input.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){query=s.toString();clear.setVisibility(query.isEmpty()?View.GONE:View.VISIBLE);header.setVisibility(query.isEmpty()&&root.getHeight()>=dp(500)?View.VISIBLE:View.GONE);homeTop=0;refresh();}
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
                        if(ids.isEmpty())return label(saved&&q.isEmpty()?tr("አንቀጽ ለማስቀመጥ የዕልባት ምልክቱን ይጫኑ","Tap the bookmark beside a verse to save it."):tr("ምንም አልተገኘም","No matches"),17,muted,false);
                        int id=ids.get(i);LinearLayout card=box(false);card.setBackground(panel(paper,16));card.setPadding(dp(6),dp(8),dp(6),dp(8));
                        LinearLayout row=box(true);card.addView(row);
                        if(id<0){int s=-id;TextView seal=label(""+s,14,teal,true);seal.setBackground(new Art(Art.SEAL,pale()));seal.setPadding(0,0,0,0);seal.setGravity(Gravity.CENTER);
                            row.addView(seal,dp(49),dp(49));
                            LinearLayout mid=box(false);TextView title=label(names[s],17,ink,true);title.setPadding(dp(10),0,0,dp(2));mid.addView(title);
                            TextView total=label((starts.get(s)-starts.get(s-1))+tr(" አንቀጾች"," verses"),13,muted,false);total.setPadding(dp(10),0,0,0);mid.addView(total);flex(row,mid);
                            TextView ar=label(arNames[s],21,teal,false);ar.setMaxWidth(dp(112));ar.setTypeface(arabic);row.addView(ar);
                        }else{Verse v=all.get(id);row.addView(label(names[v.s]+"    "+v.ref(),15,teal,true));TextView am=label(v.am,17,ink,false);am.setMaxLines(3);card.addView(am);
                            if(!q.isEmpty()&&norm(v.ar).contains(term))card.addView(label(v.ar,19,ink,false));}
                        card.setOnClickListener(x->{homeTop=list.getFirstVisiblePosition();open(id<0?starts.get(-id-1):id);});return card;
                    }
                });list.setSelection(homeTop);
            });
        });
    }
    void open(int id){open(id,0);}
    void open(int id,int scroll){
        reading=true;chapter=all.get(id).s;int first=starts.get(chapter-1),count=starts.get(chapter)-first;
        prefs.edit().putInt("last",id).putInt("offset",scroll).apply();shell();root.setKeepScreenOn(awake);
        LinearLayout bar=box(true);bar.addView(icon(Art.BACK,tr("ተመለስ","Back"),this::back));
        LinearLayout name=box(false);
        TextView heading=label(names[chapter],19,ink,true);heading.setPadding(0,0,0,0);name.addView(heading);
        TextView progress=label("",13,muted,false);progress.setPadding(0,0,0,0);name.addView(progress);flex(bar,name);
        bar.addView(themeIcon());TextView size=btn("Aa",false,this::settings);size.setContentDescription(tr("የንባብ ቅንብሮች","Reading settings"));size.setBackground(null);size.setTextSize(18);bar.addView(size);root.addView(bar);
        if(!focus){gap(root,8);LinearLayout modes=segment();
        String[] titles={tr("ሁለቱም","Both"),"አማርኛ","العربية"};
        for(int k=0;k<3;k++){int pos=k;tab(modes,titles[k],mode==k,()->{mode=pos;prefs.edit().putInt("mode",mode).apply();open(current());});}
        root.addView(modes);gap(root,8);}
        ProgressBar meter=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        meter.setMax(count);meter.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffc9a458));
        root.addView(meter,-1,dp(5));addList();
        list.setOnScrollListener(new AbsListView.OnScrollListener(){
            int previous=-1;
            public void onScrollStateChanged(AbsListView a,int state){}
            public void onScroll(AbsListView a,int start,int visible,int total){
                if(start==previous || total==0)return;previous=start;
                progress.setText(tr("አንቀጽ ","Verse ")+(start+1)+" / "+count);meter.setProgress(start+1);
            }
        });
        list.setAdapter(new BaseAdapter(){
            public int getCount(){return count;}
            public Verse getItem(int i){return all.get(first+i);}
            public long getItemId(int i){return first+i;}
            public View getView(int i,View old,ViewGroup parent){
                Verse v=getItem(i);LinearLayout card=box(false);card.setBackground(panel(paper,18));card.setPadding(dp(9),dp(6),dp(9),dp(15));
                LinearLayout head=box(true);TextView ref=label(v.ref(),14,teal,true);
                ref.setBackground(panel(pale(),20));ref.setPadding(dp(12),dp(5),dp(12),dp(5));head.addView(ref);
                flex(head,new View(Reader.this));
                ImageButton star=icon(Art.SAVE,"",()->{});
                Runnable update=()->{
                    boolean saved=pinned(v);star.setContentDescription((saved?tr("ዕልባት አስወግድ","Remove bookmark"):tr("ዕልባት","Bookmark"))+" "+v.ref());
                    star.setImageDrawable(new Art(saved?Art.SAVED:Art.SAVE,saved?0xffc09541:teal));
                };
                update.run();star.setOnClickListener(x->{prefs.edit().putBoolean("b"+v.id,!pinned(v)).apply();update.run();});
                head.addView(star);card.addView(head);
                if(mode!=1){
                    TextView a=label(v.ar,arSize,ink,false);a.setTypeface(arabic);a.setTextDirection(View.TEXT_DIRECTION_RTL);a.setGravity(Gravity.RIGHT);a.setTextLocale(Locale.forLanguageTag("ar"));a.setLineSpacing(dp(wide?11:6),wide?1.31f:1.1f);a.setTextIsSelectable(true);card.addView(a,-1,-2);
                }
                if(mode!=2){
                    if(mode==0){
                        gap(card,8);View rule=new View(Reader.this);rule.setBackgroundColor(night?0xff4b5946:0xffe6dab9);
                        card.addView(rule,-1,dp(1));gap(card,8);
                    }
                    TextView am=label(v.am,amSize,ink,false);am.setTextDirection(View.TEXT_DIRECTION_LTR);am.setTextLocale(Locale.forLanguageTag("am"));am.setLineSpacing(dp(wide?10:5),wide?1.37f:1.16f);am.setTextIsSelectable(true);card.addView(am,-1,-2);
                    if(!v.note.isEmpty()){
                        TextView note=label(v.note,Math.max(17,amSize-2),ink,false);note.setVisibility(View.GONE);note.setLineSpacing(dp(4),1.15f);
                        TextView show=btn("",false,()->{});String caption=tr("ማብራሪያ","Footnote");show.setText(caption+"  ＋");
                        show.setOnClickListener(x->{boolean expand=note.getVisibility()!=View.VISIBLE;note.setVisibility(expand?View.VISIBLE:View.GONE);show.setText(caption+(expand?"  −":"  ＋"));});
                        card.addView(show);card.addView(note);
                    }
                }
                if(i==count-1 && v.s<114)card.addView(btn(names[v.s+1]+"  →",true,()->open(first+count)),-1,-2);
                return card;
            }
        });
        list.setSelectionFromTop(id-first,scroll);
    }
    Switch option(LinearLayout parent,String title,boolean checked){
        Switch sw=new Switch(this);sw.setText(title);sw.setTextSize(16);sw.setTextColor(ink);
        sw.setMinHeight(dp(50));sw.setSwitchPadding(dp(8));sw.setChecked(checked);parent.addView(sw,-1,-2);return sw;
    }
    Runnable stepper(LinearLayout body,String name,int[] values,int i,int min,int max,Runnable refresh){
        LinearLayout row=box(true);flex(row,label(name,16,ink,true));
        TextView val=label("",16,teal,true);val.setGravity(Gravity.CENTER);val.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        TextView less=btn("−",false,()->{}),more=btn("+",false,()->{});
        less.setContentDescription(tr("አሳንስ ","Decrease ")+name);more.setContentDescription(tr("አሳድግ ","Increase ")+name);
        Runnable update=()->{
            val.setText(""+values[i]);less.setEnabled(values[i]>min);more.setEnabled(values[i]<max);
            less.setAlpha(less.isEnabled()?1:.35f);more.setAlpha(more.isEnabled()?1:.35f);refresh.run();
        };
        less.setOnClickListener(v->{values[i]=Math.max(min,values[i]-2);update.run();});
        more.setOnClickListener(v->{values[i]=Math.min(max,values[i]+2);update.run();});
        row.addView(less);row.addView(val);row.addView(more);body.addView(row);update.run();return update;
    }
    void settings(){
        int[] values={arSize,amSize};
        ScrollView scroll=new ScrollView(this);LinearLayout body=box(false);body.setBackgroundColor(bg);
        body.setPadding(dp(14),dp(10),dp(14),dp(10));scroll.addView(body);
        LinearLayout sample=box(false);sample.setBackground(panel(paper,16));body.addView(sample);
        Verse first=all.get(0);TextView ar=label(first.ar,arSize,ink,false),am=label(first.am,amSize,ink,false);
        ar.setTypeface(arabic);ar.setGravity(Gravity.RIGHT);ar.setTextDirection(View.TEXT_DIRECTION_RTL);
        ar.setTextLocale(Locale.forLanguageTag("ar"));am.setTextLocale(Locale.forLanguageTag("am"));
        sample.addView(ar,-1,-2);sample.addView(am,-1,-2);gap(body,8);
        Runnable preview=()->{ar.setTextSize(values[0]);am.setTextSize(values[1]);};
        Runnable arUpdate=stepper(body,tr("ዐረብኛ","Arabic"),values,0,21,49,preview);
        Runnable amUpdate=stepper(body,tr("አማርኛ","Amharic"),values,1,14,40,preview);
        Switch spacing=option(body,tr("የመስመር ክፍተት ይጨምሩ","Wider line spacing"),wide);
        Runnable lines=()->{boolean w=spacing.isChecked();ar.setLineSpacing(dp(w?11:6),w?1.31f:1.1f);am.setLineSpacing(dp(w?10:5),w?1.37f:1.16f);};
        spacing.setOnCheckedChangeListener((v,on)->lines.run());lines.run();
        Switch hide=option(body,tr("የቋንቋ አማራጮችን ደብቅ","Hide language tabs"),focus);
        Switch keep=option(body,tr("ማያ ገጹ እንዳይጠፋ","Keep screen on while reading"),awake);
        body.addView(btn(tr("ወደ መደበኛ መልስ","Restore defaults"),false,()->{
            values[0]=29;values[1]=20;
            arUpdate.run();amUpdate.run();
            spacing.setChecked(false);hide.setChecked(false);keep.setChecked(false);preview.run();
        }));
        new AlertDialog.Builder(this,night?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle(tr("የንባብ ቅንብሮች","Reading settings")).setView(scroll)
            .setNegativeButton(android.R.string.cancel,null).setPositiveButton(tr("አስቀምጥ","Apply"),(d,i)->{
                int pos=current(),off=offset();
                if(arSize!=values[0]||amSize!=values[1]||wide!=spacing.isChecked())off=0;
                arSize=values[0];amSize=values[1];wide=spacing.isChecked();focus=hide.isChecked();awake=keep.isChecked();
                prefs.edit().putInt("arSize",arSize).putInt("amSize",amSize).putBoolean("wide",wide)
                    .putBoolean("focus",focus).putBoolean("awake",awake).apply();open(pos,off);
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
