package org.redwoodarrows;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;

import static org.redwoodarrows.MainActivity.ACCENT;
import static org.redwoodarrows.MainActivity.BG;
import static org.redwoodarrows.MainActivity.FG;
import static org.redwoodarrows.MainActivity.MUTED;
import static org.redwoodarrows.MainActivity.PANEL;

/** A phone-local timer, independent of capture, groupings, accounts, and connectivity. */
public final class PracticeTimerActivity extends Activity {
    private SharedPreferences prefs;
    private TimerCues preview;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private TwoShooterSwitch mode;
    private TextView countdown,caption,note;
    private Button action,minus,plus,exact;
    private RadioGroup choices;
    private LinearLayout adjust;
    private Spinner ends;
    private long pendingUntil;
    private boolean endMode;
    private int seconds;
    private static final int NOTIFICATIONS=71;

    static void addShortcut(MainActivity a,LinearLayout header){
        Button button=a.button("Timer",()->a.startActivity(new Intent(a,PracticeTimerActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)));
        button.setTag("practice-timer");button.setContentDescription("Practice timer");button.setTooltipText("Practice timer");
        header.addView(button,new LinearLayout.LayoutParams(-2,-2));
    }
    private int dp(float v){return Math.round(getResources().getDisplayMetrics().density*v);}
    private GradientDrawable surface(int fill,int radius){
        GradientDrawable shape=new GradientDrawable();shape.setColor(fill);shape.setCornerRadius(dp(radius));return shape;
    }
    private TextView text(String value,int sp,int color){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);return t;
    }
    private Button button(String value,Runnable click){
        Button b=new Button(this);b.setText(value);b.setAllCaps(false);b.setTextSize(16);b.setTextColor(FG);
        b.setMinimumHeight(dp(48));b.setMinWidth(dp(48));b.setPadding(dp(12),dp(4),dp(12),dp(4));
        b.setBackground(surface(PANEL,18));b.setSoundEffectsEnabled(false);b.setOnClickListener(v->click.run());return b;
    }
    private void add(LinearLayout parent,View view,int margin){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(margin);parent.addView(view,p);
    }
    private void centered(TextView v){v.setGravity(Gravity.CENTER);}
    private static void enable(View view,boolean enabled){view.setEnabled(enabled);view.setAlpha(enabled?1f:.5f);}
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        prefs=PracticeTimerService.prefs(this);preview=new TimerCues(this);
        seconds=IntervalClock.validSeconds(prefs.getInt("seconds",IntervalClock.DEFAULT_SECONDS));
        endMode=prefs.getBoolean("endMode",false);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(BG);scroll.setFillViewport(true);setContentView(scroll);
        LinearLayout body=new LinearLayout(this);body.setOrientation(1);body.setPadding(dp(20),dp(14),dp(20),dp(18));scroll.addView(body);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=text("Practice timer",26,FG);title.setTypeface(Typeface.DEFAULT_BOLD);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        header.addView(button("Back",this::finish));add(body,header,0);
        mode=new TwoShooterSwitch(this,"Repeat","End clock",endMode?1:0,"Timer mode",index->{
            endMode=index==1;prefs.edit().putBoolean("endMode",endMode).apply();PracticeTimerService.clearNotice();render();return true;
        });mode.setTag("timer-mode");add(body,mode,14);
        caption=text("",16,MUTED);centered(caption);add(body,caption,22);
        countdown=text("",60,FG);countdown.setTag("timer-countdown");centered(countdown);countdown.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        countdown.setFontFeatureSettings("tnum");add(body,countdown,0);

        adjust=new LinearLayout(this);adjust.setGravity(Gravity.CENTER);
        minus=button("−5 s",()->setSeconds(seconds-5));minus.setContentDescription("Subtract five seconds");
        plus=button("+5 s",()->setSeconds(seconds+5));plus.setContentDescription("Add five seconds");
        exact=button("Set interval",this::exact);exact.setTag("timer-exact");
        adjust.addView(minus);LinearLayout.LayoutParams mid=new LinearLayout.LayoutParams(-2,-2);mid.setMargins(dp(6),0,dp(6),0);
        adjust.addView(exact,mid);adjust.addView(plus);add(body,adjust,4);
        ends=new Spinner(this,Spinner.MODE_DROPDOWN);ends.setTag("timer-end-preset");ends.setContentDescription("Qualification end format");
        ends.setBackground(surface(PANEL,18));ends.setMinimumHeight(dp(48));
        ArrayAdapter<IntervalClock.End> presets=new ArrayAdapter<IntervalClock.End>(this,android.R.layout.simple_spinner_item,IntervalClock.End.values()){
            @Override public View getView(int position,View recycled,ViewGroup parent){TextView v=(TextView)super.getView(position,recycled,parent);v.setTextColor(FG);v.setGravity(Gravity.CENTER);return v;}
        };presets.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);ends.setAdapter(presets);
        ends.setSelection(IntervalClock.End.read(prefs.getString("endPreset","")).ordinal());
        ends.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(AdapterView<?> parent){}
            public void onItemSelected(AdapterView<?> parent,View view,int at,long id){
                IntervalClock.End selected=IntervalClock.End.values()[at];
                if(selected!=IntervalClock.End.read(prefs.getString("endPreset",""))){prefs.edit().putString("endPreset",selected.name()).apply();PracticeTimerService.clearNotice();render();}
            }
        });add(body,ends,4);

        TextView cueLabel=text("Reminder",15,MUTED);add(body,cueLabel,20);
        FrameLayout track=new FrameLayout(this);track.setBackground(surface(PANEL,25));track.setPadding(dp(3),dp(3),dp(3),dp(3));
        View thumb=new View(this);thumb.setBackground(surface(ACCENT,22));track.addView(thumb,new FrameLayout.LayoutParams(0,0));
        choices=new RadioGroup(this);choices.setOrientation(LinearLayout.HORIZONTAL);choices.setContentDescription("Reminder output");track.addView(choices,new FrameLayout.LayoutParams(-1,-2));
        for(IntervalClock.Cue cue:IntervalClock.Cue.values()){
            RadioButton b=new RadioButton(this);b.setId(View.generateViewId());b.setTag(cue);b.setText(cue.label);
            b.setContentDescription(cue==IntervalClock.Cue.BOTH?"Beep and vibrate":cue.label+" only");
            b.setGravity(Gravity.CENTER);b.setPadding(dp(3),0,dp(3),0);b.setMinHeight(dp(44));b.setButtonDrawable((android.graphics.drawable.Drawable)null);
            b.setSoundEffectsEnabled(false);b.setTextSize(15);
            b.setTextColor(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{BG,FG}));
            b.setBackground(HomeUi.navigationBackground(getResources().getDisplayMetrics().density));
            choices.addView(b,new RadioGroup.LayoutParams(0,-2,1));if(cue==PracticeTimerService.cue(this))choices.check(b.getId());
        }
        track.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->positionThumb(thumb,false));
        choices.setOnCheckedChangeListener((group,id)->{
            RadioButton selected=group.findViewById(id);if(selected==null)return;
            prefs.edit().putString("cue",((IntervalClock.Cue)selected.getTag()).name()).apply();positionThumb(thumb,true);render();
        });add(body,track,5);
        action=button("",this::toggle);action.setTag("timer-start-stop");action.setTypeface(Typeface.DEFAULT_BOLD);action.setMinHeight(dp(54));
        action.setBackground(surface(ACCENT,19));action.setTextColor(BG);add(body,action,20);
        LinearLayout links=new LinearLayout(this);
        Button test=button("Test cue",()->{if(!preview.play(PracticeTimerService.cue(this)))Toast.makeText(this,"Cue unavailable. Check your output setting.",Toast.LENGTH_SHORT).show();});
        Button rules=button("Competition timing",()->CompetitionTiming.show(this));rules.setTag("timer-rules");
        LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,-2,1);left.rightMargin=dp(6);links.addView(test,left);links.addView(rules,new LinearLayout.LayoutParams(0,-2,1.4f));add(body,links,8);
        note=text("",13,MUTED);add(body,note,12);render();
    }
    private void positionThumb(View thumb,boolean animate){
        RadioButton b=choices.findViewById(choices.getCheckedRadioButtonId());
        if(b==null||b.getWidth()==0)return;
        android.view.ViewGroup.LayoutParams p=thumb.getLayoutParams();
        if(p.width!=b.getWidth()||p.height!=b.getHeight()){p.width=b.getWidth();p.height=b.getHeight();thumb.setLayoutParams(p);}
        thumb.animate().cancel();if(animate)thumb.animate().translationX(b.getLeft()).setDuration(160).start();else thumb.setTranslationX(b.getLeft());
    }
    private void setSeconds(int requested){
        seconds=Math.max(IntervalClock.MIN_SECONDS,Math.min(IntervalClock.MAX_SECONDS,requested));
        prefs.edit().putInt("seconds",seconds).apply();PracticeTimerService.clearNotice();render();
    }
    private void exact(){
        EditText input=new EditText(this);input.setTag("timer-exact-input");input.setSingleLine(true);input.setInputType(InputType.TYPE_CLASS_NUMBER);input.setText(String.valueOf(seconds));input.selectAll();input.setContentDescription("Repeat interval in seconds");
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Interval in seconds").setView(input).setPositiveButton("Set",null).setNegativeButton("Cancel",null).create();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{int value=Integer.parseInt(input.getText().toString().trim());if(value<IntervalClock.MIN_SECONDS||value>IntervalClock.MAX_SECONDS)throw new NumberFormatException();setSeconds(value);dialog.dismiss();}
            catch(NumberFormatException e){input.setError("Enter 5 to 600 seconds");}
        });input.requestFocus();
    }
    private boolean notified(){
        NotificationManager nm=getSystemService(NotificationManager.class);
        NotificationChannel channel=nm.getNotificationChannel(PracticeTimerService.CHANNEL);
        return nm.areNotificationsEnabled()&&(channel==null||channel.getImportance()!=NotificationManager.IMPORTANCE_NONE);
    }
    private void toggle(){
        if(PracticeTimerService.active!=null){
            stopService(new Intent(this,PracticeTimerService.class));PracticeTimerService.clearNotice();pendingUntil=0;return;
        }
        if(PracticeTimerService.cue(this)==IntervalClock.Cue.VIBRATE&&!preview.canVibrate())return;
        try{
            pendingUntil=SystemClock.elapsedRealtime()+2000;PracticeTimerService.clearNotice();
            startForegroundService(new Intent(this,PracticeTimerService.class).setAction(PracticeTimerService.START));paintClock.run();
        }catch(RuntimeException e){pendingUntil=0;PracticeTimerService.status="Timer could not start.";render();return;}
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!prefs.getBoolean("askedNotifications",false)){
            prefs.edit().putBoolean("askedNotifications",true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFICATIONS);
        }
    }
    private void render(){
        if(note==null)return;
        IntervalClock clock=PracticeTimerService.active;boolean running=clock!=null;
        long now=SystemClock.elapsedRealtime();if(running||!PracticeTimerService.status.isEmpty())pendingUntil=0;
        boolean pending=now<pendingUntil,editing=!running&&!pending;
        enable(mode,editing);enable(ends,editing);enable(exact,editing);
        enable(minus,editing&&seconds>IntervalClock.MIN_SECONDS);enable(plus,editing&&seconds<IntervalClock.MAX_SECONDS);
        adjust.setVisibility(endMode?View.GONE:View.VISIBLE);ends.setVisibility(endMode?View.VISIBLE:View.GONE);
        long remaining=running?(clock.remaining(now)+999)/1000:(endMode?IntervalClock.End.read(prefs.getString("endPreset","")).seconds:seconds);
        boolean finished=!running&&endMode&&PracticeTimerService.endCompleted;
        caption.setText(running?(clock.repeat?"Next reminder in":"Time left in end"):(finished?"End complete":endMode?"Whole end":"Repeat every"));
        countdown.setText(IntervalClock.format(finished?0:remaining));
        boolean noMotor=PracticeTimerService.cue(this)==IntervalClock.Cue.VIBRATE&&!preview.canVibrate();
        action.setText(running?"Stop timer":pending?"Starting…":finished?"Start another end":endMode?"Start end clock":"Start timer");enable(action,running||(!pending&&!noMotor));
        String description=endMode?"One reminder at the end. Official range signals take priority.":"First reminder after one full interval. Works with the screen off; stops after 2 hours.";
        if(noMotor)description="No vibration motor available. Choose Beep to hear a reminder.";
        if(running&&!notified())description+=" Notifications are off; stop the timer here.";
        if(!PracticeTimerService.status.isEmpty())description=PracticeTimerService.status+" "+description;
        note.setText(description);
    }
    private final Runnable paintClock=new Runnable(){public void run(){
        ui.removeCallbacks(this);render();IntervalClock c=PracticeTimerService.active;long now=SystemClock.elapsedRealtime();
        if(c!=null)ui.postDelayed(this,Math.max(60,(c.remaining(now)+999)%1000+1));
        else if(now<pendingUntil)ui.postDelayed(this,75);
    }};
    @Override protected void onResume(){super.onResume();PracticeTimerService.watch(paintClock);paintClock.run();}
    @Override protected void onPause(){PracticeTimerService.unwatch(paintClock);ui.removeCallbacks(paintClock);preview.close();super.onPause();}
}
