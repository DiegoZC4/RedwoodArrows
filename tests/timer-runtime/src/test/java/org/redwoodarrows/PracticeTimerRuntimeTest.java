package org.redwoodarrows;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.View;
import android.widget.*;
import java.time.Duration;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class)
public class PracticeTimerRuntimeTest {
    final Application app=RuntimeEnvironment.getApplication();
    final SharedPreferences prefs=PracticeTimerService.prefs(app);
    final ShadowLooper main=shadowOf(Looper.getMainLooper());
    private void advance(long millis){main.idleFor(Duration.ofMillis(millis));}
    @Before public void clean(){prefs.edit().clear().commit();PracticeTimerService.clearNotice();PracticeTimerService.active=null;}
    @After public void done(){PracticeTimerService.active=null;}
    private ServiceController<PracticeTimerService> service(){
        Intent start=new Intent(app,PracticeTimerService.class).setAction(PracticeTimerService.START);
        return Robolectric.buildService(PracticeTimerService.class,start).create().startCommand(0,1);
    }
    @Test public void outputsAreIndependent(){
        Vibrator vibrator=app.getSystemService(VibratorManager.class).getDefaultVibrator();
        ShadowVibrator v=shadowOf(vibrator);v.setHasVibrator(true);
        TimerCues cues=new TimerCues(app);
        try{
            int initial=ShadowToneGenerator.getPlayedTones().size();
            assertTrue(cues.play(IntervalClock.Cue.VIBRATE));assertTrue(v.isVibrating());assertEquals(initial,ShadowToneGenerator.getPlayedTones().size());
            vibrator.cancel();assertTrue(cues.play(IntervalClock.Cue.BEEP));assertFalse(v.isVibrating());assertEquals(initial+1,ShadowToneGenerator.getPlayedTones().size());
            assertTrue(cues.play(IntervalClock.Cue.BOTH));assertTrue(v.isVibrating());assertEquals(initial+2,ShadowToneGenerator.getPlayedTones().size());
            vibrator.cancel();v.setHasVibrator(false);assertFalse(cues.play(IntervalClock.Cue.VIBRATE));assertEquals(initial+2,ShadowToneGenerator.getPlayedTones().size());
        }finally{cues.close();}
    }
    @Test public void repeatSurvivesLeavingTheActivityAndStops(){
        prefs.edit().putInt("seconds",5).putString("cue","BEEP").commit();
        ServiceController<PracticeTimerService> service=service();
        try{
            ShadowService shadow=shadowOf(service.get());
            Notification notice=shadow.getLastForegroundNotification();
            assertNotNull(notice);assertNotNull(notice.getSmallIcon());assertEquals("Stop",notice.actions[0].title);
            assertEquals(PracticeTimerService.STOP,shadowOf(notice.actions[0].actionIntent).getSavedIntent().getAction());
            assertNull(app.getSystemService(NotificationManager.class).getNotificationChannel(PracticeTimerService.CHANNEL).getSound());
            int tones=ShadowToneGenerator.getPlayedTones().size();assertTrue(PracticeTimerService.active.repeat);
            ActivityController<PracticeTimerActivity> ui=Robolectric.buildActivity(PracticeTimerActivity.class).setup();
            Button button=ui.get().getWindow().getDecorView().findViewWithTag("timer-start-stop");assertEquals("Stop timer",button.getText());
            ui.pause().stop().destroy();
            // Activity construction itself advances Android's frame clock; test the absolute deadline.
            long untilFirst=PracticeTimerService.active.remaining(SystemClock.elapsedRealtime());
            assertTrue(untilFirst>0);advance(untilFirst-1);assertEquals(tones,ShadowToneGenerator.getPlayedTones().size());
            advance(1);assertEquals(tones+1,ShadowToneGenerator.getPlayedTones().size());
            advance(5000);assertEquals(tones+2,ShadowToneGenerator.getPlayedTones().size());
            prefs.edit().putString("cue","VIBRATE").commit();advance(5000);
            assertEquals(tones+2,ShadowToneGenerator.getPlayedTones().size());
            service.get().onStartCommand(new Intent(app,PracticeTimerService.class).setAction(PracticeTimerService.STOP),0,2);
            assertNull(PracticeTimerService.active);advance(5100);assertEquals(tones+2,ShadowToneGenerator.getPlayedTones().size());
        }finally{service.destroy();}
    }
    @Test public void wholeEndCompletesOnlyOnce(){
        prefs.edit().putBoolean("endMode",true).putString("endPreset","WORLD_THREE").putString("cue","BEEP").commit();
        ServiceController<PracticeTimerService> service=service();
        try{
            assertFalse(PracticeTimerService.active.repeat);
            int tones=ShadowToneGenerator.getPlayedTones().size();advance(89999);assertEquals(tones,ShadowToneGenerator.getPlayedTones().size());
            advance(1);assertTrue(PracticeTimerService.endCompleted);assertNull(PracticeTimerService.active);assertEquals(tones+1,ShadowToneGenerator.getPlayedTones().size());
            advance(90000);assertEquals(tones+1,ShadowToneGenerator.getPlayedTones().size());
        }finally{service.destroy();}
    }
    @Test public void quietDefaultsPreferencesAndOfflineReference(){
        ActivityController<PracticeTimerActivity> controller=Robolectric.buildActivity(PracticeTimerActivity.class).setup();
        try{
            View root=controller.get().getWindow().getDecorView();
            TextView time=root.findViewWithTag("timer-countdown");assertEquals("1:00",time.getText());
            assertTrue(((RadioButton)root.findViewWithTag(IntervalClock.Cue.VIBRATE)).isChecked());
            root.findViewWithTag(IntervalClock.Cue.BOTH).performClick();assertEquals("BOTH",prefs.getString("cue",""));
            root.findViewWithTag("timer-mode").performClick();assertTrue(prefs.getBoolean("endMode",false));assertEquals("2:00",time.getText());
            root.findViewWithTag("timer-rules").performClick();assertTrue(ShadowAlertDialog.getLatestAlertDialog().isShowing());
            ShadowAlertDialog.getLatestAlertDialog().dismiss();
            controller.recreate();root=controller.get().getWindow().getDecorView();
            assertTrue(((RadioButton)root.findViewWithTag(IntervalClock.Cue.BOTH)).isChecked());
            assertEquals("2:00",((TextView)root.findViewWithTag("timer-countdown")).getText());
            assertNull(PracticeTimerService.active);
        }finally{controller.pause().stop().destroy();}
    }
    @Test public void editableIntervalIsValidatedAndSaved(){
        ActivityController<PracticeTimerActivity> controller=Robolectric.buildActivity(PracticeTimerActivity.class).setup();
        try{
            View root=controller.get().getWindow().getDecorView();
            root.findViewWithTag("timer-exact").performClick();AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
            EditText entry=dialog.getWindow().getDecorView().findViewWithTag("timer-exact-input");
            entry.setText("0");dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            assertTrue(dialog.isShowing());assertNotNull(entry.getError());assertEquals(60,prefs.getInt("seconds",60));
            entry.setText("73");dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            assertFalse(dialog.isShowing());assertEquals(73,prefs.getInt("seconds",60));
            assertEquals("1:13",((TextView)root.findViewWithTag("timer-countdown")).getText());
        }finally{controller.pause().stop().destroy();}
    }
    @Test public void noNotificationPermissionDoesNotDisableTheTimer(){
        shadowOf(app.getSystemService(NotificationManager.class)).setNotificationsEnabled(false);
        prefs.edit().putString("cue","BEEP").commit();
        ServiceController<PracticeTimerService> service=service();
        try{
            ActivityController<PracticeTimerActivity> ui=Robolectric.buildActivity(PracticeTimerActivity.class).setup();
            try {
                View root=ui.get().getWindow().getDecorView();Button control=root.findViewWithTag("timer-start-stop");
                assertEquals("Stop timer",control.getText());assertTrue(control.isEnabled());
                root.findViewWithTag(IntervalClock.Cue.BOTH).performClick();
                advance(60000);assertEquals(1,ShadowToneGenerator.getPlayedTones().size());
            }finally{ui.pause().stop().destroy();}
        }finally{service.destroy();}
    }
}
