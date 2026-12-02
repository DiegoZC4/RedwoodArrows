package org.redwoodarrows;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.method.LinkMovementMethod;
import android.text.style.URLSpan;
import android.widget.TextView;

/** Bundled for ranges without reception. Only opening the optional source links needs internet. */
final class CompetitionTiming {
    static final String US="https://www.usarchery.org/resources/2026-transition-to-outdoor-judge-webinar-presentation-slide-deck-180326094429.pdf#page=5";
    static final String WA="https://extranet.worldarchery.sport/documents/index.php/Rules/Rule_Book_versions/2026-08-15/EN/EN-Book_3_-_2026-08_15_Version.pdf#page=16";
    static final String FIELD="https://nfaausa.com/events/national-tournaments/nfaa-outdoor-national-field-championships-2026";
    private static void section(SpannableStringBuilder text,String name,String url,String body){
        int start=text.length();text.append(name);
        text.setSpan(new URLSpan(url),start,text.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.append("\n").append(body);
    }
    static void show(Activity activity){
        SpannableStringBuilder text=new SpannableStringBuilder("An end is a group of arrows. In target qualification, the time limit applies to the whole end. There is no required pause between arrows.\n\n");
        section(text,"USA Archery · 2026 outdoor qualification",US,"3 arrows in 2:00 or 6 in 4:00. That is a shared allowance of 40 seconds per arrow, not a separate countdown for each one.\n\n");
        section(text,"World Archery · Book 3, §11.2",WA,"World-ranking individual qualification: 3 arrows in 1:30 or 6 in 3:00. Other events can announce the shorter clock. Individual alternating matches generally have a 20-second turn; para rules can differ.\n\n");
        section(text,"NFAA · 2026 Outdoor Field Nationals",FIELD,"The event specifies a daily scorecard deadline and rules for groups holding up play, not a fixed rest between arrows. Check the invitation for your specific field event.\n\n");
        text.append("For practice only. Ask whether personal timers are allowed at a meet. Range officials’ signals always take priority.");
        AlertDialog dialog=new AlertDialog.Builder(activity).setTitle("Competition timing").setMessage(text).setPositiveButton("Done",null).show();
        TextView message=dialog.findViewById(android.R.id.message);
        if(message!=null)message.setMovementMethod(LinkMovementMethod.getInstance());
    }
}
