package io.dokubook.focus;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.*;
import android.widget.*;
import java.util.Random;
import java.util.List;

/** A native, dismissible screen. Both navigation and the real exit remain available. */
final class BlockOverlay extends LinearLayout {
    static final String[] EXCUSES={
        "تو رو خدا فقط یه دقیقه دیگه 🥺","به خدا بار آخرمه!","فقط این ریلز تموم شه",
        "دارم یه چیز آموزشی می‌بینم!","اومدم پیام‌هامو چک کنم","این یکی واقعاً مهمه",
        "الان دیگه خودم می‌بندمش","از فردا جدی شروع می‌کنم","حالا مگه پنج دقیقه چقدره؟",
        "فقط بذار کامنتاشو بخونم","باشه بابا، تسلیم!"
    };
    private final Runnable exit;
    private final TextView message, timer, source, tries;
    private final boolean playful,growthEnabled,teleportEnabled,surrenderEnabled,countEnabled;
    private final List<String> excuses;
    private FrameLayout arena;
    private Button yes,no;
    private int attempts;
    private boolean surrendered;
    private final Random random=new Random();

    BlockOverlay(Context c,String label,boolean exhaustion,Store store,String reminder,Runnable exit) {
        super(c); this.exit=exit;this.playful=exhaustion&&store.playful();
        this.growthEnabled=this.teleportEnabled=this.surrenderEnabled=this.countEnabled=true;
        this.excuses=java.util.Arrays.asList(EXCUSES);
        setOrientation(VERTICAL);setBackgroundColor(Color.WHITE);setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        setFocusableInTouchMode(true);setClickable(true);
        int p=Ui.dp(c,24);setPadding(p,p,p,p);
        setOnApplyWindowInsetsListener((v,insets)->{
            setPadding(p+insets.getSystemWindowInsetLeft(),p+insets.getSystemWindowInsetTop(),
                p+insets.getSystemWindowInsetRight(),p+insets.getSystemWindowInsetBottom());return insets;
        });
        TextView app=Ui.text(c,label,14,Ui.MUTED,true);app.setGravity(Gravity.CENTER);addView(app);
        timer=Ui.text(c,"",19,Ui.MUTED,true);timer.setGravity(Gravity.CENTER);timer.setTextDirection(View.TEXT_DIRECTION_LTR);addView(timer);
        Ui.gap(this,16);
        source=Ui.text(c,"",12,Ui.MUTED,false);source.setGravity(Gravity.CENTER);source.setVisibility(GONE);addView(source);
        message=Ui.text(c,exhaustion?"وقتت تموم شد!":reminder,exhaustion?27:25,Ui.INK,true);
        message.setGravity(Gravity.CENTER);message.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_BALANCED);
        if(this.playful){
            addView(message);
            TextView detail=Ui.text(c,"سهمیه‌ات مصرف شد. وقتشه به کارهات برسی.",15,Ui.MUTED,false);
            detail.setGravity(Gravity.CENTER);addView(detail);Ui.gap(this,12);
            tries=Ui.text(c,"",12,Ui.MUTED,false);tries.setGravity(Gravity.CENTER);tries.setVisibility(countEnabled?VISIBLE:GONE);addView(tries);
            arena=new FrameLayout(c);arena.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            addView(arena,new LinearLayout.LayoutParams(-1,0,1));
            yes=Ui.button(c,"باشه، می‌رم به کارم برسم",true);
            FrameLayout.LayoutParams yp=new FrameLayout.LayoutParams(-1,Ui.dp(c,52),Gravity.TOP|Gravity.CENTER_HORIZONTAL);
            arena.addView(yes,yp);yes.setOnClickListener(v->exit.run());
            no=Ui.button(c,excuses.get(0),false);
            FrameLayout.LayoutParams np=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT);np.topMargin=Ui.dp(c,90);
            arena.addView(no,np);
            no.setOnTouchListener((v,e)->{
                if(!surrendered&&e.getActionMasked()==MotionEvent.ACTION_DOWN){
                    attempt();return true;
                }
                return !surrendered;
            });
            no.setOnHoverListener((v,e)->{
                if(!surrendered && e.getActionMasked()==MotionEvent.ACTION_HOVER_ENTER) {attempt();return true;}
                return false;
            });
            no.setOnClickListener(v->{if(surrendered)exit.run();else attempt();});
            arena.setOnClickListener(v->{if(!surrendered)attempt();});
            setOnClickListener(v->{if(!surrendered)attempt();});
            arena.addOnLayoutChangeListener((v,a,b,d,e,oa,ob,od,oe)->{
                if(d-a!=od-oa || e-b!=oe-ob) arena.post(()->placeNo(false));
            });
        }else{
            tries=null;
            ScrollView scroll=new ScrollView(c);scroll.setFillViewport(true);scroll.addView(message,new ScrollView.LayoutParams(-1,-1));
            addView(scroll,new LinearLayout.LayoutParams(-1,0,1));Ui.gap(this,12);
            Button leave=Ui.button(c,"خروج و برگشت به صفحه اصلی",true);addView(leave);
            leave.setOnClickListener(v->exit.run());
        }
    }
    void updateTimer(long remaining){timer.setText("⏳ "+Ui.duration(remaining));}
    void reminder(String text,boolean promoted){
        message.setText(text);source.setText("پیشنهاد سازنده • تبلیغ");source.setVisibility(promoted?VISIBLE:GONE);
    }
    private void attempt(){
        if(surrendered)return;
        attempts++;
        if(countEnabled)tries.setText("بهانه‌ها: "+attempts);
        // Growth is confined to the action region, not over system navigation.
        if(growthEnabled){
            FrameLayout.LayoutParams yp=(FrameLayout.LayoutParams)yes.getLayoutParams();
            int desired=Ui.dp(getContext(),Math.min(84,52+attempts*3));
            yp.height=Math.min(desired,Math.max(Ui.dp(getContext(),52),arena.getHeight()/2)); yes.setLayoutParams(yp);
            yes.setTextSize(Math.min(20,15+attempts*.4f));
        }
        if(surrenderEnabled&&attempts>=Math.max(11,excuses.size())){
            surrendered=true;no.setVisibility(VISIBLE);no.setText("باشه، می‌بندمش!");no.setBackground(Ui.bg(getContext(),Ui.YELLOW,12,0));placeNo(false);
        }else{
            no.setText(excuses.get(Math.min(attempts,excuses.size()-1)));
            if(teleportEnabled&&attempts==7){
                no.setVisibility(INVISIBLE);
                no.postDelayed(()->{if(isAttachedToWindow()){no.setVisibility(VISIBLE);placeNo(true);}},600);
            }else placeNo(true);
        }
    }
    private void placeNo(boolean randomize){
        if(arena==null||arena.getWidth()==0||arena.getHeight()==0)return;
        int w=arena.getWidth(),h=arena.getHeight();
        int maxW=Math.max(1,w-Ui.dp(getContext(),8));
        no.setMaxWidth(maxW);
        no.measure(MeasureSpec.makeMeasureSpec(maxW,MeasureSpec.AT_MOST),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
        int bw=Math.min(maxW,no.getMeasuredWidth()),bh=no.getMeasuredHeight();
        int minY=Math.min(Math.max(0,h-bh),yes.getLayoutParams().height+Ui.dp(getContext(),8));
        int maxY=Math.max(minY,h-bh);
        int maxX=Math.max(0,w-bw);
        FrameLayout.LayoutParams np=(FrameLayout.LayoutParams)no.getLayoutParams();
        np.width=bw;np.height=-2;np.gravity=Gravity.TOP|Gravity.LEFT;
        np.leftMargin=randomize?random.nextInt(maxX+1):maxX/2;
        np.topMargin=randomize?minY+random.nextInt(maxY-minY+1):minY;
        no.setLayoutParams(np);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        if(event.getKeyCode()==KeyEvent.KEYCODE_BACK){
            if(event.getAction()==KeyEvent.ACTION_UP)exit.run();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
}
