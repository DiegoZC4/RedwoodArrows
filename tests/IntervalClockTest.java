package org.redwoodarrows;

import static org.redwoodarrows.IntervalClock.Event.*;

public final class IntervalClockTest {
    static int checks;
    static void check(boolean value){checks++;if(!value)throw new AssertionError("Interval clock check "+checks);}
    public static void main(String[] args){
        long t=987654321;
        IntervalClock clock=new IntervalClock(t,60,true);
        check(clock.remaining(t)==60000);check(clock.tick(t)==WAIT);
        check(clock.tick(t+59999)==WAIT);check(clock.remaining(t+59999)==1);
        check(clock.tick(t+60000)==REMIND);check(clock.tick(t+60000)==WAIT);
        check(clock.nextAt()==t+120000);
        check(clock.tick(t+120450)==REMIND);check(clock.nextAt()==t+180000);
        check(clock.tick(t+245000)==WAIT);check(clock.nextAt()==t+300000);
        check(clock.tick(t+600050)==REMIND);check(clock.tick(t+600051)==WAIT);
        check(clock.tick(clock.limit)==EXPIRE);check(clock.tick(clock.limit+60000)==WAIT);
        IntervalClock oneshot=new IntervalClock(t,90,false);
        check(oneshot.remaining(t)==90000);check(oneshot.tick(t+89999)==WAIT);
        check(oneshot.tick(t+90000)==FINISH);check(oneshot.tick(t+90000)==WAIT);
        check(oneshot.tick(t+180000)==WAIT);check(oneshot.remaining(t+180000)==0);
        IntervalClock delayedEnd=new IntervalClock(t,120,false);
        check(delayedEnd.tick(t+131000)==FINISH);check(delayedEnd.tick(t+131001)==WAIT);
        IntervalClock exact=new IntervalClock(t,37,true);
        for(int i=1;i<=180;i++){check(exact.tick(t+i*37000L+789)==REMIND);check(exact.nextAt()==Math.min(t+(i+1)*37000L,exact.limit));}
        check(IntervalClock.Cue.read(null)==IntervalClock.Cue.VIBRATE);check(IntervalClock.Cue.read("bad")==IntervalClock.Cue.VIBRATE);
        check(!IntervalClock.Cue.VIBRATE.audio&&IntervalClock.Cue.VIBRATE.haptic);check(IntervalClock.Cue.BEEP.audio&&!IntervalClock.Cue.BEEP.haptic);check(IntervalClock.Cue.BOTH.audio&&IntervalClock.Cue.BOTH.haptic);
        check(IntervalClock.validSeconds(-1)==60);check(IntervalClock.validSeconds(601)==60);check(IntervalClock.validSeconds(5)==5);check(IntervalClock.validSeconds(600)==600);
        check(IntervalClock.End.read("outdated")==IntervalClock.End.USA_THREE);
        check(IntervalClock.End.USA_THREE.seconds==120&&IntervalClock.End.USA_SIX.seconds==240);
        check(IntervalClock.End.WORLD_THREE.seconds==90&&IntervalClock.End.WORLD_SIX.seconds==180);
        check(IntervalClock.format(125).equals("2:05"));
        System.out.println(checks+" interval clock checks passed");
    }
}
