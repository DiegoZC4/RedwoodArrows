package org.redwoodarrows;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.util.Log;

/** Local cues only. Neither output silently falls back to the other. */
final class TimerCues {
    private final Vibrator vibrator;
    private ToneGenerator tone;
    private static final AudioAttributes VIBRATION_USAGE=new AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build();
    TimerCues(Context context){
        VibratorManager manager=context.getSystemService(VibratorManager.class);
        vibrator=manager==null?null:manager.getDefaultVibrator();
    }
    boolean canVibrate(){return vibrator!=null&&vibrator.hasVibrator();}
    boolean play(IntervalClock.Cue cue){
        boolean emitted=false;
        if(cue.audio)try{
            if(tone==null)tone=new ToneGenerator(AudioManager.STREAM_MUSIC,55);
            emitted=tone.startTone(ToneGenerator.TONE_PROP_BEEP,120);
        }catch(RuntimeException e){Log.w("PracticeTimer","Audio cue unavailable",e);}
        if(cue.haptic&&canVibrate())try{
            vibrator.vibrate(VibrationEffect.createOneShot(200,VibrationEffect.DEFAULT_AMPLITUDE),VIBRATION_USAGE);
            emitted=true;
        }catch(RuntimeException e){Log.w("PracticeTimer","Haptic cue unavailable",e);}
        return emitted;
    }
    void close(){if(tone!=null){tone.release();tone=null;}}
}
