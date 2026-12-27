package io.dokubook.focus;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.Locale;

final class Ui {
    static final int PAPER=Color.rgb(255,252,246), INK=Color.rgb(36,33,26),
        MUTED=Color.rgb(105,100,88), YELLOW=Color.rgb(247,203,75),
        BORDER=Color.rgb(230,225,212), WHITE=Color.WHITE;
    static int dp(Context c,float n) { return Math.round(n*c.getResources().getDisplayMetrics().density); }
    static GradientDrawable bg(Context c,int fill,int radius,int border) {
        GradientDrawable d=new GradientDrawable(); d.setColor(fill); d.setCornerRadius(dp(c,radius));
        if(border!=0) d.setStroke(dp(c,1),border); return d;
    }
    static TextView text(Context c,String s,int sp,int color,boolean bold) {
        TextView t=new TextView(c); t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setGravity(Gravity.START); t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD); return t;
    }
    static LinearLayout col(Context c){ LinearLayout l=new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }
    static LinearLayout row(Context c){ LinearLayout l=new LinearLayout(c); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    static void gap(LinearLayout l,int n) { View v=new View(l.getContext()); l.addView(v,new LinearLayout.LayoutParams(1,dp(l.getContext(),n))); }
    static void pad(View v,int n){ int d=dp(v.getContext(),n); v.setPadding(d,d,d,d); }
    static Button button(Context c,String title,boolean primary) {
        Button b=new Button(c); b.setText(title); b.setTextSize(15); b.setAllCaps(false);
        b.setTextColor(INK); b.setBackground(bg(c,primary?YELLOW:WHITE,12,primary?0:BORDER));
        b.setMinHeight(dp(c,48)); b.setMinimumHeight(dp(c,48)); b.setPadding(dp(c,12),dp(c,10),dp(c,12),dp(c,10));
        return b;
    }
    static String duration(long ms) {
        long seconds=(Math.max(0,ms)+999)/1000;
        return String.format(Locale.US,"%02d:%02d:%02d",seconds/3600,(seconds/60)%60,seconds%60);
    }
    static String clock(int min) { return String.format(Locale.US,"%02d:%02d",min/60,min%60); }
    static int minute() { java.util.Calendar c=java.util.Calendar.getInstance(); return c.get(java.util.Calendar.HOUR_OF_DAY)*60+c.get(java.util.Calendar.MINUTE); }
}
