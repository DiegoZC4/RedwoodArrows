package org.redwoodarrows;

/** Monotonic session clock. No Android dependencies, wall time, or shot tracking. */
final class IntervalClock {
    static final int DEFAULT_SECONDS=60, MIN_SECONDS=5, MAX_SECONDS=600;
    static final long SESSION_LIMIT=2*60*60*1000L;
    enum Event { WAIT, REMIND, FINISH, EXPIRE }
    enum Cue {
        VIBRATE("Vibrate", false, true), BEEP("Beep", true, false), BOTH("Both", true, true);
        final String label; final boolean audio, haptic;
        Cue(String label, boolean audio, boolean haptic){this.label=label;this.audio=audio;this.haptic=haptic;}
        static Cue read(String name){for(Cue c:values())if(c.name().equals(name))return c;return VIBRATE;}
    }
    enum End {
        USA_THREE("USA · 3 arrows", 120), USA_SIX("USA · 6 arrows", 240),
        WORLD_THREE("World ranking · 3 arrows", 90), WORLD_SIX("World ranking · 6 arrows", 180);
        final String label; final int seconds;
        End(String label,int seconds){this.label=label;this.seconds=seconds;}
        static End read(String name){for(End e:values())if(e.name().equals(name))return e;return USA_THREE;}
        @Override public String toString(){return label+"   "+format(seconds);}
    }
    final long start, period, limit;
    final boolean repeat;
    private long index;
    private boolean finished;
    IntervalClock(long start, int seconds, boolean repeat){
        if(seconds<MIN_SECONDS||seconds>MAX_SECONDS)throw new IllegalArgumentException("Interval out of range");
        this.start=start;this.period=seconds*1000L;this.repeat=repeat;
        this.limit=start+(repeat?SESSION_LIMIT:period);
    }
    long nextAt(){return Math.min(start+(index+1)*period,limit);}
    long remaining(long now){return Math.max(0,nextAt()-now);}
    Event tick(long now){
        if(finished)return Event.WAIT;
        if(now>=limit){finished=true;return repeat?Event.EXPIRE:Event.FINISH;}
        if(now<nextAt())return Event.WAIT;
        index=(now-start)/period;
        // Don't burst or issue a stale reminder after sleep, a stall or a delayed callback.
        return now-(start+index*period)<=1500 ? Event.REMIND : Event.WAIT;
    }
    static int validSeconds(int seconds){return seconds>=MIN_SECONDS&&seconds<=MAX_SECONDS?seconds:DEFAULT_SECONDS;}
    static String format(long seconds){return String.format(java.util.Locale.US,"%d:%02d",seconds/60,seconds%60);}
}
