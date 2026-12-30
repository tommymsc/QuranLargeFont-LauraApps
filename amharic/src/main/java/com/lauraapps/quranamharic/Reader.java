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
    Ads ads;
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
        super.onCreate(b);connectAudio();
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        prefs=getSharedPreferences("reader",0);voice=prefs.getInt("voice",0);ads=new Ads(this);
        english=prefs.getBoolean("english",false);
        night=prefs.getBoolean("night",false);arSize=prefs.getInt("arSize",29);amSize=prefs.getInt("amSize",20);
        wide=prefs.getBoolean("wide",false);focus=prefs.getBoolean("focus",false);awake=prefs.getBoolean("awake",false);mode=prefs.getInt("mode",0);
        arabic=Typeface.createFromAsset(getAssets(),"AmiriQuran.ttf");
        shell();root.addView(label("ቁርኣን  ·  القرآن",26,teal,true));
        if(b!=null){savedOnly=b.getBoolean("saved");query=b.getString("query","");homeTop=b.getInt("top");}
        worker.execute(()->{
            try{readData();runOnUiThread(()->{
                if(isDestroyed())return;loaded=true;
                if(jumpAudio&&active()>=0){syncAudio();return;}if(b!=null)daily=b.getBoolean("daily");if(b!=null && b.getBoolean("read"))resumeVerse(prefs.getInt("last",0));else if(b==null?"today".equals(getIntent().getAction()):b.getBoolean("daily"))today();else home();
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
        ads.detach();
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
        top.addView(themeIcon());top.addView(icon(Art.INFO,tr("ምንጮች","Sources"),this::about));root.addView(top);
        homePlayer=btn("",true,()->{if(active()>=0)open(active());});homePlayer.setVisibility(View.GONE);root.addView(homePlayer);
        syncAudio();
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
        FrameLayout header=new FrameLayout(this);header.addView(cover,-1,-2);header.setPadding(0,dp(9),0,dp(8));root.addView(header);
        LinearLayout shortcuts=box(true);
        TextView offline=btn(tr("↓  ውርዶች","↓  Downloads"),false,this::storage);
        TextView hint=btn(prefs.contains("last")?tr("▶  አዳምጥ","▶  Listen"):tr("▶  ማዳመጥ ይጀምሩ","▶  Start listening"),false,()->{open(last);audioMenu(last);});
        for(TextView x:new TextView[]{hint,offline}){x.setTextSize(14);x.setBackground(null);flex(shortcuts,x);}
        root.addView(shortcuts);
        header.addOnLayoutChangeListener((a,l,t,r,b,ol,ot,or,ob)->shortcuts.setVisibility(header.getVisibility()));
        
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
            tab(tabs,saved?tr("ዕልባቶች","Saved"):tr("ሱራዎች  ·  114","Surahs  ·  114"),savedOnly==saved,()->{if(savedOnly!=saved)ads.transition(()->{savedOnly=saved;homeTop=0;home();});});}
        tab(tabs,tr("ዛሬ","Today"),false,()->ads.transition(this::today));
        root.addView(tabs);
        if(savedOnly){
            LinearLayout filters=box(true);String[] labels=folders();
            for(int j=0;j<labels.length;j++){int idx=j;tab(filters,labels[j],j==group,()->{group=idx;homeTop=0;home();});}
            root.addView(filters);
        }
        addList();ads.home();
        root.addOnLayoutChangeListener((v0,l,t,r,b,ol,ot,or,ob)->{int vis=b-t<dp(540)||input.length()!=0?View.GONE:View.VISIBLE;header.setVisibility(vis);shortcuts.setVisibility(vis);});
        header.setVisibility(query.isEmpty()?View.VISIBLE:View.GONE);shortcuts.setVisibility(header.getVisibility());
        input.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){query=s.toString();clear.setVisibility(query.isEmpty()?View.GONE:View.VISIBLE);header.setVisibility(query.isEmpty()&&root.getHeight()>=dp(540)?View.VISIBLE:View.GONE);shortcuts.setVisibility(header.getVisibility());homeTop=0;refresh();ads.wake();}
        });
        refresh();
    }
    boolean pinned(Verse v){return prefs.getBoolean("b"+v.id,false);}
    void refresh(){
        int job=++ticket;String q=query.trim();boolean saved=savedOnly;int filter=group;
        worker.execute(()->{
            ArrayList<Integer> ids=new ArrayList<>();String term=norm(q);
            if(!saved)for(int i=1;i<=114;i++)if(q.isEmpty()||q.equals(""+i)||(!term.isEmpty()&&norm(names[i]+arNames[i]).contains(term)))ids.add(-i);
            if(saved||!q.isEmpty())for(Verse v:all)if((!saved||(pinned(v)&&(filter==0||prefs.getInt("folder"+v.id,1)==filter)))&&(q.isEmpty()||v.ref().equals(q)||(!term.isEmpty()&&v.key.contains(term))))ids.add(v.id);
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
                        }else{Verse v=all.get(id);flex(row,label(names[v.s]+"    "+v.ref(),15,teal,true));
                            if(saved){TextView sort=btn(folders()[prefs.getInt("folder"+v.id,1)]+" ▾",false,()->organize(v));sort.setContentDescription(tr("አደራጅ ","Organize ")+v.ref());row.addView(sort);}TextView am=label(v.am,17,ink,false);am.setMaxLines(3);card.addView(am);
                            if(!q.isEmpty()&&norm(v.ar).contains(term))card.addView(label(v.ar,19,ink,false));}
                        card.setOnClickListener(x->{homeTop=list.getFirstVisiblePosition();open(id<0?starts.get(-id-1):id);});return card;
                    }
                });list.setSelection(homeTop);
            });
        });
    }
    androidx.media3.session.MediaController audio;
    com.google.common.util.concurrent.ListenableFuture<androidx.media3.session.MediaController> connection;
    TextView audioStatus,toggle,options,stop;
    int playing=-1;
    boolean jumpAudio;
    Future<?> transfer;
    void connectAudio(){
        Context app=getApplicationContext();Recitation.io.execute(()->Recitation.sweep(app));
        jumpAudio="audio".equals(getIntent().getAction());
        connection=new androidx.media3.session.MediaController.Builder(this,new androidx.media3.session.SessionToken(this,new ComponentName(this,Recitation.class))).buildAsync();
        connection.addListener(()->{
            if(isDestroyed())return;
            try{
                audio=connection.get();audio.addListener(new androidx.media3.common.Player.Listener(){
                    public void onEvents(androidx.media3.common.Player p,androidx.media3.common.Player.Events e){syncAudio();}
                    public void onPlayerError(androidx.media3.common.PlaybackException e){
                        android.util.Log.w("Recitation","Playback "+e.getErrorCodeName());
                        Toast.makeText(Reader.this,tr("ድምፁ አልተገኘም","Audio unavailable. Check your connection or download again."),Toast.LENGTH_LONG).show();
                    }
                });syncAudio();
            }catch(Exception e){android.util.Log.e("Recitation","Connection",e);}
        },this::runOnUiThread);
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);if("audio".equals(intent.getAction())){jumpAudio=true;syncAudio();}}
    int active(){
        if(audio==null||audio.getCurrentMediaItem()==null||audio.getPlaybackState()==androidx.media3.common.Player.STATE_ENDED||audio.getPlayerError()!=null)return -1;
        return Integer.parseInt(audio.getCurrentMediaItem().mediaId);
    }
    void syncAudio(){
        if(!loaded||audio==null)return;
        int id=active();boolean change=id!=playing;playing=id;
        if(jumpAudio&&id>=0){jumpAudio=false;open(id);return;}
        if(!reading&&homePlayer!=null){
            homePlayer.setVisibility(id<0?View.GONE:View.VISIBLE);
            if(id>=0)homePlayer.setText("▶   "+names[all.get(id).s]+"  "+all.get(id).ref()+"   ·   "+Recitation.SHORT[voice]);
        }
        if(!reading){ads.wake();return;}if(audioStatus==null)return;
        updateProgress();
        if(change||id<0)for(int i=0;i<list.getChildCount();i++){
            View child=list.getChildAt(i);child.setBackground(panel(Objects.equals(child.getTag(),id)?pale():paper,18));
        }
        if(change&&id>=0&&all.get(id).s==chapter)list.setSelectionFromTop(all.get(id).n-1,0);
        boolean run=id>=0&&audio.getPlayWhenReady();
        toggle.setText(run?"Ⅱ":"▶");toggle.setContentDescription(run?tr("አቁም","Pause audio"):tr("አጫውት","Play audio"));
        stop.setVisibility(id<0?View.GONE:View.VISIBLE);
        audioStatus.setText(id<0?tr("ቅራአት","Recitation"):(audio.getPlaybackState()==2?"… ":"")+all.get(id).ref()+"  ·  "+Recitation.SHORT[voice]);
    }
    void queue(int id,int end,int repeat){queue(id,end,repeat,false);}
    void queue(int id,int end,int repeat,boolean localOnly){
        if(audio==null){Toast.makeText(this,tr("ቆይ","Player connecting"),Toast.LENGTH_SHORT).show();return;}
        ArrayList<androidx.media3.common.MediaItem> items=new ArrayList<>();
        for(int k=id;k<=end;k++)for(int j=0;j<repeat;j++){
            Verse v=all.get(k);if(!localOnly||Recitation.valid(Recitation.file(this,voice,v.s,v.n)))items.add(Recitation.item(this,v,names[v.s],voice));
        }
        if(items.isEmpty())return;audio.setMediaItems(items);audio.prepare();audio.play();syncAudio();
    }
    void halt(){if(audio!=null){audio.pause();audio.clearMediaItems();audio.stop();syncAudio();}}
    int voice;
    TextView clockButton,elapsed,voiceButton,homePlayer;
    SeekBar seek;
    String sleepLabel(){long left=Recitation.deadline-SystemClock.elapsedRealtime();return left<=0?tr("ሰዓት","Sleep"):((left+59999)/60000)+tr(" ደቂቃ"," min");}
    void sleep(){
        int[] minutes={0,1,5,10,15,30,45,60};
        String[] choices=new String[minutes.length];choices[0]=tr("አጥፋ","Off");
        for(int i=1;i<minutes.length;i++)choices[i]=minutes[i]+tr(" ደቂቃ"," min");
        popup().setTitle(tr("የእንቅልፍ ሰዓት","Sleep timer")).setItems(choices,(d,k)->{
            Recitation.timer(minutes[k]);clockButton.setText(sleepLabel());
        }).show();
    }
    void selectVoice(){
        popup().setTitle(tr("ቃሪእ","Reciter")).setSingleChoiceItems(Recitation.VOICES,voice,(d,k)->{
            d.dismiss();if(k==voice)return;
            halt();voice=k;prefs.edit().putInt("voice",k).apply();
            voiceButton.setText(Recitation.SHORT[k]+" ▾");syncAudio();
        }).show();
    }
    void storage(){
        final Context app=getApplicationContext();
        Recitation.io.execute(()->{
            Recitation.sweep(app);
            File[] fs=Recitation.dir(app).listFiles();
            Map<Integer,long[]> rows=new TreeMap<>();long used=0;
            if(fs!=null)for(File f:fs){
                String key=f.getName();if(!key.matches("(h_)?[0-9]{6}[.]mp3"))continue;
                boolean second=key.startsWith("h_");int index=second?2:0;
                int s=Integer.parseInt(key.substring(index,index+3));
                if(s<1||s>114)continue;
                long[] stats=rows.computeIfAbsent((second?200:0)+s,k->new long[]{0,0,Long.MAX_VALUE,999});
                stats[0]++;stats[1]+=f.length();used+=f.length();
                stats[2]=Math.min(stats[2],f.lastModified()+Recitation.TTL);
                stats[3]=Math.min(stats[3],Integer.parseInt(key.substring(index+3,index+6)));
            }
            final long bytes=used;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                ArrayList<String> lines=new ArrayList<>();ArrayList<Integer> ids=new ArrayList<>(rows.keySet());
                for(int id:ids){
                    int s=id%200;long[] a=rows.get(id);
                    lines.add(names[s]+"   ·   "+Recitation.SHORT[id/200]+"\n"+a[0]+"/"+(starts.get(s)-starts.get(s-1))+"   ·   "+android.text.format.Formatter.formatFileSize(this,a[1])+"   ·   "+tr("እስከ ","Until ")+android.text.format.DateFormat.getDateFormat(this).format(new Date(a[2])));
                }
                AlertDialog.Builder b=popup().setTitle(tr("ውርዶች","Downloads")+"  ·  "+android.text.format.Formatter.formatFileSize(this,bytes)).setNegativeButton(android.R.string.cancel,null);
                if(lines.isEmpty())b.setMessage(tr("ከአንቀጹ አጠገብ ▶ ይጫኑ","Tap ▶ beside a verse to download audio for up to six days."));
                else b.setItems(lines.toArray(new String[0]),(d,i)->{
                    int id=ids.get(i),s=id%200,who=id/200,first=starts.get(s-1),end=starts.get(s)-1;
                    popup().setTitle(names[s]+" · "+Recitation.SHORT[who]).setItems(new String[]{tr("የወረደውን አጫውት","Play downloaded verses"),tr("የቀረውን አውርድ","Download missing verses"),tr("ሰርዝ","Delete downloads")},(dlg,which)->{
                        if(which==0){
                            if(voice!=who){halt();voice=who;prefs.edit().putInt("voice",voice).apply();}
                            int at=first+(int)rows.get(id)[3]-1;open(at);queue(at,end,1,true);
                        }else files(first,end,which==2,who);
                    }).show();
                });
                b.show();
            });
        });
    }
    String stamp(long ms){return String.format(Locale.US,"%d:%02d",ms/60000,ms/1000%60);}
    void updateProgress(){
        if(!reading||seek==null)return;
        boolean visible=active()>=0;
        ((View)seek.getParent()).setVisibility(visible?View.VISIBLE:View.GONE);
        clockButton.setText(sleepLabel());
        if(!visible||seek.isPressed())return;
        long duration=Math.max(0,audio.getDuration()),pos=Math.max(0,audio.getCurrentPosition());
        seek.setMax((int)Math.max(1,duration));seek.setProgress((int)pos);
        elapsed.setText(stamp(pos)+" / "+stamp(duration));
    }
    void controls(){
        LinearLayout dock=box(false);dock.setBackground(panel(pale(),18));dock.setPadding(dp(5),0,dp(5),dp(3));
        LinearLayout timeline=box(true);seek=new SeekBar(this);seek.setContentDescription(tr("የድምፅ ጊዜ","Audio position"));seek.setProgressTintList(android.content.res.ColorStateList.valueOf(teal));seek.setThumbTintList(android.content.res.ColorStateList.valueOf(teal));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){if(active()>=0)audio.seekTo(b.getProgress());}
            public void onProgressChanged(SeekBar b,int v,boolean user){if(user&&!b.isPressed()&&active()>=0)audio.seekTo(v);}
        });
        flex(timeline,seek);elapsed=label("",12,ink,false);timeline.addView(elapsed);dock.addView(timeline);
        LinearLayout row=box(true);
        toggle=btn("▶",true,()->{
            if(active()<0)queue(current(),starts.get(chapter)-1,1);
            else if(audio.getPlayWhenReady())audio.pause();else audio.play();
        });row.addView(toggle);
        audioStatus=btn(tr("ቅራአት","Recitation"),false,()->{if(active()>=0)open(active());else audioMenu(current());});
        audioStatus.setBackground(null);flex(row,audioStatus);
        stop=btn("■",false,this::halt);stop.setContentDescription(tr("አቋርጥ","Stop audio"));stop.setVisibility(View.GONE);row.addView(stop);
        options=btn("•••",false,()->audioMenu(active()>=0?active():current()));options.setContentDescription(tr("የድምፅ አማራጮች","Audio options"));row.addView(options);
        dock.addView(row);
        LinearLayout more=box(true);
        voiceButton=btn(Recitation.SHORT[voice]+" ▾",false,this::selectVoice);
        voiceButton.setContentDescription(tr("ቃሪእ","Reciter"));
        clockButton=btn(sleepLabel(),false,this::sleep);
        clockButton.setContentDescription(tr("የእንቅልፍ ሰዓት","Sleep timer"));
        for(TextView b:new TextView[]{voiceButton,clockButton,btn(tr("ውርዶች","Downloads"),false,this::storage)}){
            b.setTextSize(14);b.setBackground(null);b.setPadding(0,0,0,0);flex(more,b);
        }
        dock.addView(more);root.addView(dock);updateProgress();list.post(this::syncAudio);
        dock.post(new Runnable(){public void run(){
            if(!dock.isAttachedToWindow())return;
            if(dock.isShown()&&dock.getWindowVisibility()==View.VISIBLE)updateProgress();dock.postDelayed(this,700);
        }});
    }
    void audioMenu(int id){
        Verse v=all.get(id);int start=starts.get(v.s-1),end=starts.get(v.s)-1;
        boolean has=Recitation.valid(Recitation.file(this,voice,v.s,v.n));
        String[] items={tr("አንቀጽ አጫውት","Play verse")+"  "+v.ref(),tr("ሱራውን ከመጀመሪያ","Play whole surah"),
            tr("ከዚህ ቀጥል","Play from here"),tr("ድገም","Repeat verse")+"  ×3",tr("ድገም","Repeat verse")+"  ×5",
            has?tr("ድምፅ ሰርዝ","Delete verse audio"):tr("አንቀጽ አውርድ","Download verse"),
            tr("ሱራ አውርድ","Download surah"),tr("የሱራ ድምፅ ሰርዝ","Remove surah audio")};
        popup().setTitle(names[v.s]+"  "+v.ref()).setItems(items,(d,i)->{
            if(i==0)queue(id,id,1);if(i==1)queue(start,end,1);if(i==2)queue(id,end,1);
            if(i==3||i==4)queue(id,id,i==3?3:5);
            if(i>=5)files(i==5?id:start,i==5?id:end,i==7||(i==5&&has));
        }).setNegativeButton(android.R.string.cancel,null).show();
    }
    void files(int from,int to,boolean remove){files(from,to,remove,voice);}
    void files(int from,int to,boolean remove,int who){
        String title=remove?tr("ድምፅ ይሰረዝ?","Delete audio?"):tr("ድምፅ ያውርዱ","Download audio");
        popup().setTitle(title).setMessage(Recitation.credit(who)+"\n"+(to-from+1)+tr(" አንቀጾች"," verse(s)")+(remove?"":tr("\nለ6 ቀናት · ዋይፋይ ይመከራል","\nOffline for up to 6 days. Wi-Fi recommended.")))
        .setNegativeButton(android.R.string.cancel,null).setPositiveButton(remove?tr("ሰርዝ","Delete"):tr("አውርድ","Download"),(x,y)->{
            if(remove)halt();
            ProgressDialog progress=new ProgressDialog(this);progress.setTitle(title);progress.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);progress.setMax(to-from+1);
            progress.setButton(DialogInterface.BUTTON_NEGATIVE,getString(android.R.string.cancel),(d,i)->progress.cancel());
            progress.setOnCancelListener(d->{if(transfer!=null)transfer.cancel(true);});progress.show();
            Context app=getApplicationContext();
            transfer=Recitation.io.submit(()->{
                boolean success=true;
                try{
                    for(int j=from;j<=to;j++){
                        if(Thread.currentThread().isInterrupted())return;
                        Verse v=all.get(j);
                        if(remove){File f=Recitation.file(app,who,v.s,v.n);if(f.exists()&&!f.delete())throw new IOException();}
                        else Recitation.download(app,who,v.s,v.n);
                        int n=j-from+1;runOnUiThread(()->{if(progress.isShowing())progress.setProgress(n);});
                    }
                }catch(Exception e){success=false;android.util.Log.w("Recitation","Transfer",e);}
                finally{Recitation.sweep(app);}
                String msg=success?tr("ተጠናቋል","Done"):tr("ዳግም ይሞክሩ","Transfer interrupted. Retry to continue.");
                runOnUiThread(()->{if(!isDestroyed()&&progress.isShowing()){progress.dismiss();Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}});
            });
        }).show();
    }
    void open(int id){open(id,0);}
    void open(int id,int scroll){
        recent(id);reading=true;chapter=all.get(id).s;int first=starts.get(chapter-1),count=starts.get(chapter)-first;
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
                Verse v=getItem(i);LinearLayout card=box(false);card.setTag(v.id);card.setBackground(panel(playing==v.id?pale():paper,18));card.setPadding(dp(9),dp(6),dp(9),dp(15));
                LinearLayout head=box(true);TextView ref=label(v.ref(),14,teal,true);
                ref.setBackground(panel(pale(),20));ref.setPadding(dp(12),dp(5),dp(12),dp(5));head.addView(ref);
                flex(head,new View(Reader.this));
                TextView play=btn("▶",false,()->audioMenu(v.id));play.setContentDescription(tr("ቅራአት ","Listen ")+v.ref());head.addView(play);
                TextView check=btn("✓",false,()->{});check.setTextSize(20);
                Runnable render=()->{
                    boolean done=readSet(0).contains(""+v.id);check.setSelected(done);
                    check.setBackground(panel(done?0xff00614e:pale(),22));check.setTextColor(done?Color.WHITE:teal);
                    check.setContentDescription((done?tr("ምልክት አስወግድ ","Undo read "):tr("አነበብኩ ","Mark read "))+v.ref());
                };
                render.run();check.setOnClickListener(x->{
                    Set<String> ids=new HashSet<>(readSet(0));boolean add=ids.add(""+v.id);if(!add)ids.remove(""+v.id);
                    prefs.edit().putStringSet("read"+date(0),ids).apply();render.run();
                    if(add){recent(v.id);int goal=prefs.getInt("goal",5);Toast.makeText(Reader.this,ids.size()==goal?tr("ግቡ ተሳክቷል","Daily goal reached"):ids.size()+" / "+goal,Toast.LENGTH_SHORT).show();}
                });head.addView(check);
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
        list.setSelectionFromTop(id-first,scroll);controls();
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
    void about(){
        popup().setTitle("Quran Amharic Offline").setItems(new String[]{tr("ምንጮች","Sources"),tr("ግላዊነት","Privacy"),BuildConfig.DEBUG?tr("የሙከራ ማስታወቂያ","Test ads"):tr("የግላዊነት አማራጮች","Privacy options")},(d,i)->{
            if(i==0)sources();else if(i==2)ads.privacy();else dialog(tr("ግላዊነት","Privacy"),tr("የንባብ ታሪክና ዕልባቶች በስልክዎ ላይ ይቀመጣሉ። ድምፅ ከEveryAyah ይመጣል። ለማስታወቂያ Google AdMob እንጠቀማለን።","Reading progress, bookmarks and reminders stay on this device. Audio requests go to EveryAyah and identify the requested reciter and verse. Downloads are private and available for up to six days. Google AdMob may process IP address, device identifiers, diagnostics and interactions. The app does not send your reading history to target ads. Use Privacy options here where available. Clear app data in Android to erase local records.")+"\n\nhttps://policies.google.com/privacy\nhttps://quran.foundation");
        }).show();
    }
    void sources(){
        try{
            String s=file("quran-uthmani.txt");
            dialog(tr("ምንጮች","Sources"),"Audio • "+Recitation.CREDIT+"\nhttps://quran.foundation\nhttps://everyayah.com\n\nየአማርኛ ትርጉም • በመሐመድ ሳዲቅ\nAmharic translation of the meanings • v1.1.2\nMuhammad Sadiq and Muhammed al-Thani Habib • Rowwad Translation Center\nEncyclopedia of the Noble Quran • QuranEnc.com\nhttps://quranenc.com/am/browse/amharic_sadiq\nhttps://quranenc.com/en/home/api\n\nArabic • Tanzil Project, Uthmani 1.1\nhttps://tanzil.net\n"+s.substring(s.indexOf('#'))+"\nAmiri Quran\n"+file("OFL.txt"));
        }catch(Exception ex){Toast.makeText(this,"QuranEnc.com • Tanzil.net",Toast.LENGTH_LONG).show();}
    }
    boolean daily;
    int group;
    String date(int delta){
        Calendar c=Calendar.getInstance();c.add(Calendar.DATE,delta);
        return new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US).format(c.getTime());
    }
    Set<String> readSet(int delta){return prefs.getStringSet("read"+date(delta),Collections.emptySet());}
    void recent(int id){
        ArrayList<String> ids=new ArrayList<>(Arrays.asList(prefs.getString("recent","").split(",")));
        ids.remove("");ids.remove(""+id);ids.add(0,""+id);
        prefs.edit().putString("recent",TextUtils.join(",",ids.subList(0,Math.min(ids.size(),30)))).apply();
    }
    void history(){
        String data=prefs.getString("recent","");
        if(data.isEmpty()){Toast.makeText(this,tr("ታሪክ የለም","No recent verses"),Toast.LENGTH_SHORT).show();return;}
        String[] ids=data.split(","),rows=new String[ids.length];
        for(int i=0;i<ids.length;i++){Verse v=all.get(Integer.parseInt(ids[i]));rows[i]=names[v.s]+"   "+v.ref();}
        popup().setTitle(tr("በቅርብ የተከፈቱ","Recently opened")).setItems(rows,(d,k)->open(Integer.parseInt(ids[k])))
            .setNegativeButton(android.R.string.cancel,null).show();
    }
    AlertDialog.Builder popup(){return new AlertDialog.Builder(this,night?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert);}
    String[] folders(){return new String[]{tr("ሁሉም","All"),tr("ንባብ","Reading"),tr("ማጥናት","Study"),tr("ማስታወስ","Memorize")};}
    void organize(Verse v){
        String[] f=folders();
        popup().setTitle(v.ref()).setItems(Arrays.copyOfRange(f,1,4),(d,k)->{
            prefs.edit().putInt("folder"+v.id,k+1).apply();refresh();
        }).show();
    }
    void goal(){
        String[] choices={"1","3","5","10","15","20","30","50"};
        popup().setTitle(tr("የዕለት ግብ","Daily goal")).setItems(choices,(d,i)->{
            prefs.edit().putInt("goal",Integer.parseInt(choices[i])).apply();today();
        }).show();
    }
    void today(){
        daily=true;reading=false;shell();
        LinearLayout top=box(true);top.addView(icon(Art.BACK,tr("ተመለስ","Back"),this::leaveDay));
        flex(top,label(tr("ዛሬ","Today"),24,ink,true));top.addView(btn(tr("ታሪክ","History"),false,this::history));root.addView(top);
        ScrollView sc=new ScrollView(this);root.addView(sc,-1,-1);LinearLayout body=box(false);sc.addView(body);gap(body,10);
        int done=readSet(0).size(),target=prefs.getInt("goal",5);
        LinearLayout score=box(false);score.setBackground(panel(0xff084f45,20));score.setPadding(dp(9),dp(10),dp(9),dp(12));body.addView(score);
        LinearLayout line=box(true);flex(line,label(done+" / "+target,29,Color.WHITE,true));
        line.addView(btn(tr("የዕለት ግብ","Daily goal"),false,this::goal));score.addView(line);
        score.addView(label(done>=target?tr("ግቡ ተሳክቷል","Daily goal reached"):tr("ያነበቡትን አንቀጽ ✓ ያድርጉ","Tap ✓ on each verse you finish"),15,0xffffe2a3,false));
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(target);bar.setProgress(Math.min(done,target));bar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffffd78b));score.addView(bar,-1,dp(10));
        gap(body,10);
        LinearLayout week=box(false);week.setBackground(panel(paper,16));body.addView(week);
        LinearLayout days=box(true);int total=0,active=0;
        for(int i=-6;i<=0;i++){
            int n=readSet(i).size();total+=n;if(n>0)active++;
            LinearLayout cell=box(false);if(i==0)cell.setBackground(panel(pale(),12));
            TextView day=label(date(i).substring(8),13,muted,false),num=label(""+n,16,teal,true);
            for(TextView t:new TextView[]{day,num}){t.setGravity(Gravity.CENTER);t.setPadding(0,dp(4),0,dp(4));cell.addView(t,-1,-2);}
            cell.setContentDescription(date(i)+" · "+n);flex(days,cell);
        }
        week.addView(label(tr("7 ቀናት","Last 7 days")+"   ·   "+total+tr(" አንቀጾች"," verses")+"   ·   "+active+tr(" ቀናት"," active days"),15,ink,true));week.addView(days);gap(week,6);
        Calendar now=Calendar.getInstance();long local=now.getTimeInMillis()+now.getTimeZone().getOffset(now.getTimeInMillis());
        int id=(int)((local/86400000L*137)%all.size());Verse v=all.get(id);
        gap(body,12);LinearLayout card=box(false);card.setBackground(panel(paper,18));card.setPadding(dp(6),dp(6),dp(6),dp(8));body.addView(card);
        card.addView(label(tr("የዕለቱ አንቀጽ","Verse of the day"),15,teal,true));
        TextView excerpt=label(v.am,18,ink,false);excerpt.setMaxLines(3);excerpt.setEllipsize(TextUtils.TruncateAt.END);excerpt.setLineSpacing(dp(4),1.1f);card.addView(excerpt);
        card.addView(btn(names[v.s]+"   "+v.ref()+"   →",true,()->open(id)));
        gap(body,12);
        int minute=prefs.getInt("minute",-1);
        body.addView(btn(tr("ማስታወሻ","Reminder")+"   ·   "+(minute<0?tr("ጠፍቷል","Off"):String.format(Locale.US,"%02d:%02d",minute/60,minute%60)),false,this::reminder));
        gap(body,8);
    }
    void leaveDay(){daily=false;home();}
    void reminder(){
        int old=prefs.getInt("minute",-1),start=old<0?480:old;
        TimePickerDialog time=new TimePickerDialog(this,(view,h,m)->{
            if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){
                prefs.edit().putInt("pendingTime",h*60+m).apply();
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},41);
            }else setTime(h*60+m);
        },start/60,start%60,true);
        if(old>=0)time.setButton(DialogInterface.BUTTON_NEUTRAL,tr("አጥፋ","Turn off"),(d,i)->setTime(-1));
        time.show();
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==41)setTime(prefs.getInt("pendingTime",-1));
    }
    void setTime(int value){
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(value>=0&&!nm.areNotificationsEnabled()){
            Toast.makeText(this,tr("ማሳወቂያዎችን ይፍቀዱ","Allow notifications in Android settings"),Toast.LENGTH_LONG).show();return;
        }
        prefs.edit().putInt("minute",value).apply();Reminder.schedule(this);if(daily&&loaded)today();
    }
    public static class Reminder extends BroadcastReceiver{
        static void schedule(Context c){
            int value=c.getSharedPreferences("reader",0).getInt("minute",-1);
            PendingIntent p=PendingIntent.getBroadcast(c,42,new Intent(c,Reminder.class).setAction("daily.read"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            AlarmManager manager=c.getSystemService(AlarmManager.class);manager.cancel(p);
            if(value<0){c.getSystemService(NotificationManager.class).cancel(42);return;}
            Calendar t=Calendar.getInstance();t.set(Calendar.HOUR_OF_DAY,value/60);t.set(Calendar.MINUTE,value%60);t.set(Calendar.SECOND,0);t.set(Calendar.MILLISECOND,0);
            if(t.getTimeInMillis()<=System.currentTimeMillis())t.add(Calendar.DATE,1);
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,t.getTimeInMillis(),p);
        }
        @Override public void onReceive(Context c,Intent intent){
            SharedPreferences p=c.getSharedPreferences("reader",0);
            if(p.getInt("minute",-1)<0)return;
            schedule(c);if(!"daily.read".equals(intent.getAction()))return;
            NotificationManager nm=c.getSystemService(NotificationManager.class);if(!nm.areNotificationsEnabled())return;
            boolean en=p.getBoolean("english",false);
            if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel("reading",en?"Daily reading":"የዕለት ንባብ",NotificationManager.IMPORTANCE_DEFAULT));
            Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,"reading"):new Notification.Builder(c);
            PendingIntent tap=PendingIntent.getActivity(c,42,new Intent(c,Reader.class).setAction("today").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE);
            nm.notify(42,b.setSmallIcon(R.drawable.book).setContentTitle("Quran Amharic Offline").setContentText(en?"Time for your daily reading":"የዕለት ንባብ ጊዜ").setContentIntent(tap).setAutoCancel(true).build());
        }
    }
    void back(){if(reading){remember();if(daily)today();else home();}else if(daily)leaveDay();else if(!query.isEmpty()||savedOnly){query="";savedOnly=false;homeTop=0;home();}else finish();}
    @Override public void onBackPressed(){back();}
    @Override public void onSaveInstanceState(Bundle b){
        remember();b.putBoolean("daily",daily);b.putBoolean("read",reading);b.putString("query",query);b.putBoolean("saved",savedOnly);b.putInt("top",reading?homeTop:list.getFirstVisiblePosition());super.onSaveInstanceState(b);
    }
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus&&ads!=null)ads.wake();}
    @Override public void onResume(){
        super.onResume();ads.resume();if(loaded&&daily&&!reading)today();syncAudio();
    }
    @Override public void onPause(){ads.pause();remember();super.onPause();}
    @Override public void onDestroy(){ads.destroy();if(transfer!=null)transfer.cancel(true);if(connection!=null)androidx.media3.session.MediaController.releaseFuture(connection);worker.shutdownNow();super.onDestroy();}
}
