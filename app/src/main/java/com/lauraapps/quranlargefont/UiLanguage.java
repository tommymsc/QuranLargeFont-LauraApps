package com.lauraapps.quranlargefont;
import android.content.Context;
import android.content.SharedPreferences;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
final class UiLanguage {
    static final String[] CODES={"ar","en","ur","id","tr","bn","fr","ms","fa","de"};
    static final String[] NAMES={"العربية","English","اردو","Bahasa Indonesia","Türkçe","বাংলা","Français","Bahasa Melayu","فارسی","Deutsch"};
    static String selected(Context c){
        SharedPreferences p=c.getSharedPreferences("reader",0);
        String s=p.getString("uiLanguage","");
        if(s.isEmpty())s=p.contains("arabic")?(p.getBoolean("arabic",false)?"ar":"en"):c.getResources().getConfiguration().getLocales().get(0).getLanguage();
        for(String code:CODES)if(code.equals(s))return s;
        return "en";
    }
    static boolean rtl(String code){return "ar".equals(code)||"ur".equals(code)||"fa".equals(code);}
    private final String code;
    private JSONObject words;
    UiLanguage(Context c,String code){
        this.code=code;
        if("ar".equals(code)||"en".equals(code))return;
        String file=("ur".equals(code)||"fa".equals(code)||"bn".equals(code))?"i18n-east.json":"i18n-west.json";
        try(InputStream in=c.getAssets().open(file);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
            words=new JSONObject(out.toString("UTF-8")).getJSONObject(code);
        }catch(Exception e){android.util.Log.e("QuranLocale","Unable to load "+code,e);}
    }
    String get(String en,String ar){return "ar".equals(code)?ar:words==null?en:words.optString(en,en);}
}