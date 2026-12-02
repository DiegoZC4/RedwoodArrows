package org.redwoodarrows;

import android.app.*;
import android.content.*;
import android.os.*;
import android.util.Log;

/** User-started, bounded foreground session. Never restored by boot, sync or a sticky restart. */
public final class PracticeTimerService extends Service {
    static final String PREFS="practice-intervals",START="start",STOP="stop";
    static final String CHANNEL="practice-timer-status";
    static final int NOTICE=416;
    // Activity and service share the main thread/process; no persisted "running" bit to go stale.
    static IntervalClock active;
    static String status="";
    static boolean endCompleted;
    private static final java.util.Set<Runnable> screens=new java.util.HashSet<>();
    static void watch(Runnable screen){screens.add(screen);}
    static void unwatch(Runnable screen){screens.remove(screen);}
    static void clearNotice(){status="";endCompleted=false;}
    private static void refreshScreens(){for(Runnable screen:new java.util.ArrayList<>(screens))screen.run();}
    private final Handler handler=new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock awake;
    private TimerCues cues;
    private SharedPreferences prefs;
    private final SharedPreferences.OnSharedPreferenceChangeListener changed=(p,k)->{
        if("cue".equals(k)&&active!=null){
            NotificationManager manager=getSystemService(NotificationManager.class);
            if(manager.areNotificationsEnabled())manager.notify(NOTICE,notification());
        }
    };
    static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREFS,MODE_PRIVATE);}
    static IntervalClock.Cue cue(Context c){return IntervalClock.Cue.read(prefs(c).getString("cue",""));}
    @Override public void onCreate(){
        super.onCreate();prefs=prefs(this);cues=new TimerCues(this);prefs.registerOnSharedPreferenceChangeListener(changed);
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Practice timer controls",NotificationManager.IMPORTANCE_LOW);
        channel.setSound(null,null);channel.enableVibration(false);channel.setShowBadge(false);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null||!START.equals(intent.getAction())){end("",false);return START_NOT_STICKY;}
        if(active!=null)return START_NOT_STICKY;
        handler.removeCallbacksAndMessages(null);
        boolean repeat=!prefs.getBoolean("endMode",false);
        int seconds=repeat?IntervalClock.validSeconds(prefs.getInt("seconds",IntervalClock.DEFAULT_SECONDS)):
            IntervalClock.End.read(prefs.getString("endPreset","")).seconds;
        active=new IntervalClock(SystemClock.elapsedRealtime(),seconds,repeat);clearNotice();
        try{
            startForeground(NOTICE,notification());
            awake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Redwood:PracticeTimer");
            awake.setReferenceCounted(false);awake.acquire(active.limit-active.start+3000L);
            schedule();refreshScreens();
        }catch(RuntimeException e){Log.w("PracticeTimer","Could not start",e);end("Timer could not start.",false);}
        return START_NOT_STICKY;
    }
    private Notification notification(){
        int immutable=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;
        Intent open=new Intent(this,PracticeTimerActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent panel=PendingIntent.getActivity(this,1,open,immutable);
        PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,PracticeTimerService.class).setAction(STOP),immutable);
        IntervalClock clock=active;
        return new Notification.Builder(this,CHANNEL)
            .setSmallIcon(getResources().getIdentifier("ic_practice_timer","drawable",getPackageName()))
            .setContentTitle(clock.repeat?"Practice interval · "+IntervalClock.format(clock.period/1000):"End clock · "+IntervalClock.format(clock.period/1000))
            .setContentText(cue(this).label+" · Tap to open timer")
            .setContentIntent(panel).addAction(new Notification.Action.Builder(null,"Stop",stop).build())
            .setShowWhen(false).setOnlyAlertOnce(true).setOngoing(true)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE).build();
    }
    private void schedule(){
        handler.postDelayed(tick,Math.max(1,active.remaining(SystemClock.elapsedRealtime())));
    }
    private final Runnable tick=new Runnable(){public void run(){
        IntervalClock clock=active;if(clock==null)return;
        IntervalClock.Event event=clock.tick(SystemClock.elapsedRealtime());
        if(event==IntervalClock.Event.EXPIRE){end("Two-hour session finished.",false);return;}
        if(event==IntervalClock.Event.REMIND||event==IntervalClock.Event.FINISH){
            if(!cues.play(cue(PracticeTimerService.this)))status="Cue unavailable on this device.";
        }
        if(event==IntervalClock.Event.FINISH){end(status.isEmpty()?"End finished.":status,true);return;}
        schedule();
    }};
    private void end(String message,boolean letCueFinish){
        active=null;status=message;endCompleted=letCueFinish;handler.removeCallbacksAndMessages(null);
        if(awake!=null&&awake.isHeld())awake.release();
        awake=null;refreshScreens();
        if(letCueFinish)handler.postDelayed(()->{if(active==null)stopSelf();},300);
        else stopSelf();
    }
    @Override public void onDestroy(){
        handler.removeCallbacksAndMessages(null);active=null;
        if(awake!=null&&awake.isHeld())awake.release();
        cues.close();prefs.unregisterOnSharedPreferenceChangeListener(changed);stopForeground(STOP_FOREGROUND_REMOVE);refreshScreens();super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}
