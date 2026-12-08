package com.lauraapps.quranlargefont;
import android.app.*;
import android.content.*;
import android.os.Build;
import java.util.Calendar;
public class ReadingReminder extends BroadcastReceiver {
    static final String CHANNEL="daily_reading";
    static android.content.SharedPreferences prefs(Context c){return c.getSharedPreferences("reader",0);}
    static PendingIntent alarm(Context c){return PendingIntent.getBroadcast(c,402,new Intent(c,ReadingReminder.class).setAction("com.lauraapps.quranlargefont.REMIND"),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    static boolean allowed(Context c){return (Build.VERSION.SDK_INT<33||c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")==android.content.pm.PackageManager.PERMISSION_GRANTED)&&((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).areNotificationsEnabled();}
    static void schedule(Context c){
        AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);PendingIntent p=alarm(c);a.cancel(p);
        if(!prefs(c).getBoolean("reminderOn",false)||!allowed(c))return;
        Calendar t=Calendar.getInstance();t.set(Calendar.HOUR_OF_DAY,prefs(c).getInt("reminderHour",19));t.set(Calendar.MINUTE,prefs(c).getInt("reminderMinute",0));t.set(Calendar.SECOND,0);t.set(Calendar.MILLISECOND,0);
        if(t.getTimeInMillis()<=System.currentTimeMillis())t.add(Calendar.DAY_OF_YEAR,1);
        a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,t.getTimeInMillis(),p);
    }
    @Override public void onReceive(Context c,Intent i){
        if("com.lauraapps.quranlargefont.REMIND".equals(i.getAction())&&prefs(c).getBoolean("reminderOn",false)&&allowed(c)){
            boolean ar=prefs(c).getBoolean("arabic",c.getResources().getConfiguration().locale.getLanguage().equals("ar"));
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel(CHANNEL,ar?"ورد القرآن اليومي":"Daily Quran reading",NotificationManager.IMPORTANCE_DEFAULT));
            PendingIntent open=PendingIntent.getActivity(c,403,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,CHANNEL):new Notification.Builder(c);
            b.setSmallIcon(R.drawable.ic_reminder).setContentTitle(ar?"وردك اليومي":"Your daily reading").setContentText(ar?"حان وقت قراءة القرآن الكريم":"Take a moment to continue your Quran reading.").setContentIntent(open).setAutoCancel(true);
            try{nm.notify(403,b.build());}catch(SecurityException ignored){}
        }
        schedule(c);
    }
}
