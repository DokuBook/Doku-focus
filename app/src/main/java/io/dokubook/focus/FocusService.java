package io.dokubook.focus;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.graphics.PixelFormat;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import java.util.*;
import java.util.concurrent.*;

/** Only TYPE_WINDOW_STATE_CHANGED / package name is used; no window content access. */
public class FocusService extends AccessibilityService {
    private final Handler h=new Handler(Looper.getMainLooper());
    private Store store;
    private WindowManager wm;
    private PowerManager power;
    private KeyguardManager keyguard;
    private int boot;
    private Set<String> protectedPackages=Collections.emptySet();
    private String foreground;
    private long lastSample;
    private boolean previousCounting;
    private BlockOverlay overlay;
    private String overlayPackage;
    private volatile long generation;
    private boolean refreshing;
    private boolean connected;
    private ExecutorService network;
    private final Runnable pump=new Runnable(){public void run(){sample(true);schedule();}};
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener prefsListener=(p,key)->{
        if("rules".equals(key)){protectedPackages=Packages.protectedPackages(this);lastSample=SystemClock.elapsedRealtime();previousCounting=false;hideOverlay();sample(true);schedule();}
    };
    private final BroadcastReceiver screens=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){
                // Stop charging at screen-off; do not treat sleep as foreground.
                lastSample=SystemClock.elapsedRealtime();previousCounting=false;hideOverlay();h.removeCallbacks(pump);
            }else{lastSample=SystemClock.elapsedRealtime();previousCounting=false;sample(true);schedule();}
        }
    };
    @Override protected void onServiceConnected(){
        super.onServiceConnected();
        if(connected)return;
        connected=true;store=new Store(this);wm=(WindowManager)getSystemService(WINDOW_SERVICE);
        power=(PowerManager)getSystemService(POWER_SERVICE);keyguard=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);
        boot=Settings.Global.getInt(getContentResolver(),Settings.Global.BOOT_COUNT,-1);
        network=Executors.newSingleThreadExecutor();
        protectedPackages=Packages.protectedPackages(this);
        lastSample=SystemClock.elapsedRealtime();
        store.p.registerOnSharedPreferenceChangeListener(prefsListener);
        IntentFilter filter=new IntentFilter();filter.addAction(Intent.ACTION_SCREEN_OFF);filter.addAction(Intent.ACTION_SCREEN_ON);filter.addAction(Intent.ACTION_USER_PRESENT);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(screens,filter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(screens,filter);
    }
    private boolean interactive(){return power!=null&&power.isInteractive()&&keyguard!=null&&!keyguard.isKeyguardLocked();}
    @Override public void onAccessibilityEvent(AccessibilityEvent event){
        if(!connected || event.getEventType()!=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || event.getPackageName()==null)return;
        String pkg=event.getPackageName().toString();
        // Our overlay can itself produce a window event. Only distinguish our own real activity.
        if(pkg.equals(getPackageName()) && overlay!=null &&
                !MainActivity.class.getName().contentEquals(event.getClassName()==null?"":event.getClassName()))return;
        // A keyboard shown inside the tracked app isn't a new app session.
        String ime=Settings.Secure.getString(getContentResolver(),Settings.Secure.DEFAULT_INPUT_METHOD);
        if(ime!=null&&ime.startsWith(pkg+"/"))return;
        if(!Objects.equals(foreground,pkg)){
            sample(false);
            hideOverlay();
            foreground=pkg;lastSample=SystemClock.elapsedRealtime();previousCounting=false;
        }
        sample(true);schedule();
    }
    private void schedule(){
        h.removeCallbacks(pump);
        Engine.Rule r=connected?store.rule(foreground):null;
        if(r!=null && r.enabled && interactive())h.postDelayed(pump,1000);
    }
    private void sample(boolean render){
        if(!connected)return;
        long elapsed=SystemClock.elapsedRealtime(),wall=System.currentTimeMillis();
        long delta=Math.max(0,Math.min(2000,elapsed-lastSample));
        lastSample=elapsed;
        Engine.Rule rule=store.rule(foreground);
        if(rule==null || !interactive()){
            previousCounting=false;if(render)hideOverlay();return;
        }
        // Never block critical system apps, even if a stale configuration exists.
        if(protectedPackages.contains(rule.packageName)){
            previousCounting=false;if(render)hideOverlay();return;
        }
        Engine.State s=store.state(rule.packageName);
        long lastActive=s.lastUseElapsed; int savedBoot=s.lastUseBoot;
        long oldUsed=s.usedMs,oldWall=s.unlockWall,oldElapsed=s.unlockElapsed;int oldBoot=s.boot;
        boolean active=rule.activeAt(Ui.minute());
        boolean exhausted=Engine.advance(rule,s,wall,elapsed,boot,delta,active&&previousCounting);
        if(active && !previousCounting && s.usedMs>0 && !s.hasCooldown()){
            // A short return also interrupts a continuous break.
            s.touch(wall,elapsed,boot);
        }
        long remaining=s.remaining(wall,elapsed,boot);
        previousCounting=active&&remaining==0;
        if(lastActive!=s.lastUseElapsed||savedBoot!=s.lastUseBoot||oldUsed!=s.usedMs||oldWall!=s.unlockWall||oldElapsed!=s.unlockElapsed||oldBoot!=s.boot)store.state(rule.packageName,s);
        if(!render)return;
        if(!active||remaining<=0){hideOverlay();return;}
        if(overlay==null||!rule.packageName.equals(overlayPackage))showOverlay(rule,exhausted,remaining);
        else overlay.updateTimer(remaining);
    }
    private void showOverlay(Engine.Rule r,boolean exhausted,long remaining){
        hideOverlay();
        final boolean promoted=!exhausted && PromoFeed.nextSlot(store.p.getInt("visitV2",0))==0;
        PromoFeed.Ad ad=promoted?localPromotion():null;
        String reminder=exhausted?"":ad!=null?ad.text:store.nextReminder();
        BlockOverlay v=new BlockOverlay(this,r.label,exhausted,store,reminder,this::leave);
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.OPAQUE);
        lp.gravity=Gravity.TOP|Gravity.LEFT;
        try {
            wm.addView(v,lp);overlay=v;overlayPackage=r.packageName;v.updateTimer(remaining);v.requestFocus();
        }catch(RuntimeException e){android.util.Log.w("DokuFocus","Overlay unavailable",e);return;}
        final long token=++generation;
        if(!exhausted)store.promoTurn();
        if(promoted){
            v.reminder(reminder,true);
            if(ad!=null)v.postDelayed(()->{
                if(connected && generation==token && overlay==v && interactive() && v.isShown()
                    && v.getWindowVisibility()==View.VISIBLE && v.getGlobalVisibleRect(new android.graphics.Rect()))
                    store.recordView(ad.id);
            },1000);
            refreshFeed();
        }
    }
    private PromoFeed.Ad localPromotion(){
        try{
            String saved=store.p.getString("adsCsvV3","");
            if(!saved.isEmpty())return PromoFeed.choose(saved,new Random());
            try(java.io.InputStream in=getResources().openRawResource(R.raw.ads);
                java.util.Scanner sc=new java.util.Scanner(in,"UTF-8").useDelimiter("\\A")){
                return PromoFeed.choose(sc.next(),new Random());
            }
        } catch(java.io.IOException e){return new PromoFeed.Ad("story-start","دوکو استوری | یک داستان کوتاه بنویس.");}
    }
    private void refreshFeed(){
        String url=Store.DEFAULT_FEED_URL;
        if(!PromoFeed.validUrl(url)||refreshing)return;
        refreshing=true;
        final Store data=store;
        network.execute(()->{
            try{
                String fresh=PromoFeed.fetch(url);
                data.p.edit().putString("adsCsvV3",fresh).apply();
                // The next visit uses the new snapshot. Never swap a visible ad.
            }catch(java.io.IOException ignored){
                // Failed requests leave the last validated snapshot intact.
            }finally{h.post(()->refreshing=false);}
        });
    }
    private void leave(){
        // HOME is an ordinary, user-triggered exit, never an attempt to control settings.
        if(performGlobalAction(GLOBAL_ACTION_HOME)){
            hideOverlay();foreground=null;previousCounting=false;h.removeCallbacks(pump);
        }else if(overlay!=null){overlay.reminder("از دکمه Home یا ژست بازگشت اندروید استفاده کن.",false);}
    }
    private void hideOverlay(){
        generation++;
        BlockOverlay old=overlay;overlay=null;overlayPackage=null;
        if(old!=null&&wm!=null)try{wm.removeViewImmediate(old);}catch(RuntimeException ignored){}
    }
    @Override public void onInterrupt(){hideOverlay();foreground=null;previousCounting=false;h.removeCallbacks(pump);}
    @Override public boolean onUnbind(Intent intent){shutdown();return super.onUnbind(intent);}
    @Override public void onDestroy(){shutdown();super.onDestroy();}
    private void shutdown(){
        if(!connected)return;
        sample(false);connected=false;hideOverlay();h.removeCallbacksAndMessages(null);previousCounting=false;
        store.p.unregisterOnSharedPreferenceChangeListener(prefsListener);
        try{unregisterReceiver(screens);}catch(IllegalArgumentException ignored){}
        if(network!=null)network.shutdownNow();
    }
}
