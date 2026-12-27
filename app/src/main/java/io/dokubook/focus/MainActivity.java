package io.dokubook.focus;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.view.accessibility.AccessibilityManager;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private Store store;
    private LinearLayout content;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Map<String,TextView> statuses=new HashMap<>();
    private TextView serviceStatus;
    private final Runnable refresh=new Runnable(){public void run(){refreshStatus();handler.postDelayed(this,1000);}};
    @Override public void onCreate(Bundle b){super.onCreate(b);store=new Store(this);draw();}
    @Override public void onResume(){super.onResume();draw();handler.removeCallbacks(refresh);handler.post(refresh);}
    @Override public void onPause(){super.onPause();handler.removeCallbacks(refresh);}

    private boolean running(){
        AccessibilityManager m=(AccessibilityManager)getSystemService(ACCESSIBILITY_SERVICE);
        for(AccessibilityServiceInfo i:m.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)){
            if(i.getResolveInfo()!=null && i.getResolveInfo().serviceInfo.packageName.equals(getPackageName()))return true;
        }
        return false;
    }
    private void draw(){
        statuses.clear();
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(Ui.PAPER);
        scroll.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        content=Ui.col(this); Ui.pad(content,20);
        scroll.addView(content);
        setContentView(scroll);
        // Keep controls clear of system bars even when Android enforces edge-to-edge.
        scroll.setOnApplyWindowInsetsListener((v,insets)->{
            int base=Ui.dp(this,20);
            content.setPadding(base+insets.getSystemWindowInsetLeft(),base+insets.getSystemWindowInsetTop(),
                base+insets.getSystemWindowInsetRight(),base+insets.getSystemWindowInsetBottom());
            return insets;
        });
        scroll.requestApplyInsets();
        TextView brand=Ui.text(this,"Doku Focus",32,Ui.INK,true);
        brand.setGravity(Gravity.RIGHT); content.addView(brand);
        content.addView(Ui.text(this,"یه مکث کوچک، برای کارهای مهم‌تر.",15,Ui.MUTED,false));
        Ui.gap(content,20);
        LinearLayout serviceCard=card();
        serviceStatus=Ui.text(this,"",17,Ui.INK,true);serviceCard.addView(serviceStatus);
        Ui.gap(serviceCard,7);
        serviceCard.addView(Ui.text(this,"سرویس فقط نام بسته برنامه فعال را می‌بیند و برای محدودیت زمانی صفحه توقف نشان می‌دهد.",14,Ui.MUTED,false));
        Ui.gap(serviceCard,12);
        Button allow=Ui.button(this,"تنظیم دسترسی اندروید",true); serviceCard.addView(allow);
        allow.setOnClickListener(v->disclose());
        if(Build.VERSION.SDK_INT>=33 && !running()){
            Ui.gap(serviceCard,8);
            Button help=Ui.button(this,"گزینه دکو فوکوس خاکستریه؟",false);
            serviceCard.addView(help);help.setOnClickListener(v->restrictedHelp());
        }
        Ui.gap(content,20);
        LinearLayout head=Ui.row(this);
        TextView h=Ui.text(this,"برنامه‌های محدودشده",20,Ui.INK,true);
        head.addView(h,new LinearLayout.LayoutParams(0,-2,1));
        Button add=Ui.button(this,"＋ افزودن",true); head.addView(add);
        add.setOnClickListener(v->pickApp()); content.addView(head);Ui.gap(content,8);
        List<Engine.Rule> rules=store.rules();
        if(rules.isEmpty()){LinearLayout c=card();c.addView(Ui.text(this,"هنوز برنامه‌ای اضافه نکردی. از دکمه افزودن شروع کن.",15,Ui.MUTED,false));}
        for(Engine.Rule r:rules){
            LinearLayout c=card(); LinearLayout top=Ui.row(this);
            TextView label=Ui.text(this,r.label,19,Ui.INK,true);top.addView(label,new LinearLayout.LayoutParams(0,-2,1));
            Switch enabled=new Switch(this); enabled.setChecked(r.enabled);
            enabled.setContentDescription("فعال بودن محدودیت "+r.label); top.addView(enabled);
            enabled.setOnCheckedChangeListener((b,checked)->{
                store.put(new Engine.Rule(r.packageName,r.label,r.quotaMs,r.cooldownMs,r.allDay,r.startMinute,r.endMinute,checked),false);
                refreshStatus();
            });
            c.addView(top);
            c.addView(Ui.text(this,"سهمیه "+shortDuration(r.quotaMs)+" • انتظار "+shortDuration(r.cooldownMs),14,Ui.MUTED,false));
            c.addView(Ui.text(this,r.allDay?"تمام روز":"هر روز "+Ui.clock(r.startMinute)+" تا "+Ui.clock(r.endMinute),14,Ui.MUTED,false));
            Ui.gap(c,8); TextView st=Ui.text(this,"",16,Ui.INK,true);c.addView(st);statuses.put(r.packageName,st);
            Ui.gap(c,12); LinearLayout buttons=Ui.row(this);
            Button edit=Ui.button(this,"ویرایش",false);Button remove=Ui.button(this,"حذف",false);
            buttons.addView(edit,new LinearLayout.LayoutParams(0,-2,1));
            LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(0,-2,1);sp.setMarginStart(Ui.dp(this,8));buttons.addView(remove,sp);c.addView(buttons);
            edit.setOnClickListener(v->editRule(r.packageName,r.label,store.rule(r.packageName)));
            remove.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("حذف محدودیت؟").setMessage(r.label)
                .setNegativeButton("لغو",null).setPositiveButton("حذف",(d,w)->{store.delete(r.packageName);draw();}).show());
            Ui.gap(content,10);
        }
        Ui.gap(content,12);
        Button prefs=Ui.button(this,"جملات شخصی و بازی دکمه فراری",false);
        content.addView(prefs);prefs.setOnClickListener(v->editPrefs());
        Ui.gap(content,12);
        Button report=Ui.button(this,"آمار نمایش روی این گوشی",false);
        content.addView(report);Ui.gap(content,10);
        report.setOnClickListener(v->{
            String csv=store.report();
            new AlertDialog.Builder(this).setTitle("نمایش‌های این نصب")
              .setMessage("هر پیشنهاد بعد از یک ثانیه نمایش یک بار شمرده می‌شه. این عدد تعداد افراد نیست.\n\n"+
                (csv.indexOf(',')==csv.lastIndexOf(',')?"هنوز نمایشی ثبت نشده.":csv))
              .setPositiveButton("کپی CSV",(dialog,which)->{
                  android.content.ClipboardManager cb=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                  cb.setPrimaryClip(ClipData.newPlainText("Doku Focus",csv));
              }).setNegativeButton("بستن",null).show();
        });
        Button about=Ui.button(this,"درباره",false);
        content.addView(about);about.setOnClickListener(v->about());
        Ui.gap(content,12);
        content.addView(Ui.text(this,"نسخه آزمایشی 0.3.0 • داده‌ها روی دستگاه • بدون حساب کاربری",12,Ui.MUTED,false));
        refreshStatus();
    }
    private LinearLayout card(){
        LinearLayout l=Ui.col(this);l.setBackground(Ui.bg(this,Ui.WHITE,18,Ui.BORDER));Ui.pad(l,16);
        content.addView(l,new LinearLayout.LayoutParams(-1,-2));return l;
    }
    private static String shortDuration(long ms){
        if(ms%Engine.MINUTE!=0)return (ms/1000)+" ثانیه";
        return (ms/Engine.MINUTE)+" دقیقه";
    }
    private void refreshStatus(){
        if(serviceStatus==null)return;
        serviceStatus.setText(running()?"● دسترسی سرویس فعال است":"○ برای شروع، سرویس را فعال کن");
        for(Engine.Rule r:store.rules()){
            TextView t=statuses.get(r.packageName);if(t==null)continue;
            Engine.State s=store.state(r.packageName);
            long now=System.currentTimeMillis(),elapsed=SystemClock.elapsedRealtime();
            int boot=Settings.Global.getInt(getContentResolver(),Settings.Global.BOOT_COUNT,-1);
            long rest=s.remaining(now,elapsed,boot);
            if(!r.enabled)t.setText("غیرفعال");
            else if(!running())t.setText("سرویس اندروید خاموش است");
            else if(!r.activeAt(Ui.minute()))t.setText("خارج از ساعت محدودیت • آزاد");
            else if(rest>0)t.setText("وقفه باقی‌مانده: "+Ui.duration(rest));
            else t.setText("سهمیه باقی‌مانده: "+Ui.duration(r.quotaMs-(s.hasCooldown()?0:s.usedMs)));
        }
    }
    private void disclose(){
        new AlertDialog.Builder(this).setTitle("دسترسی Accessibility")
            .setMessage("در صفحه بعد، Installed apps یا برنامه‌های نصب‌شده رو انتخاب کن و Doku Focus رو روشن کن. اگه نامش خاکستری بود، برگرد و راهنمای دکمه خاکستری رو ببین.\n\nDoku Focus نام بسته پنجره فعال را دریافت می‌کند و مدت حضور در برنامه‌های انتخابی را روی گوشی می‌شمارد. برای نمایش صفحه توقف، از Accessibility Overlay و فرمان Home استفاده می‌کند. محتوای پنجره، متن پیام‌ها و رمزها درخواست یا ذخیره نمی‌شوند. هیچ داده استفاده‌ای به شبکه ارسال نمی‌شود. فعال‌کردن اختیاری است؛ همیشه از تنظیمات اندروید قابل خاموش‌کردن است.")
            .setNegativeButton("لغو",null).setPositiveButton("فهمیدم، تنظیمات",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).show();
    }
    private void pickApp(){
        List<Packages.Item> all=Packages.launchables(this);
        LinearLayout l=Ui.col(this);Ui.pad(l,12);
        EditText search=new EditText(this);search.setSingleLine(true);search.setHint("نام برنامه یا بسته");l.addView(search);
        ListView list=new ListView(this); l.addView(list,new LinearLayout.LayoutParams(-1,Ui.dp(this,350)));
        ArrayList<Packages.Item> filtered=new ArrayList<>(all);
        ArrayAdapter<Packages.Item> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,filtered);
        list.setAdapter(adapter);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("انتخاب برنامه").setView(l).setNegativeButton("لغو",null).create();
        list.setOnItemClickListener((p,v,pos,id)->{Packages.Item i=adapter.getItem(pos);dialog.dismiss();editRule(i.pkg,i.label,store.rule(i.pkg));});
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){
                String q=s.toString().toLowerCase(Locale.ROOT);adapter.clear();
                for(Packages.Item i:all)if((i.label+" "+i.pkg).toLowerCase(Locale.ROOT).contains(q))adapter.add(i);
                adapter.notifyDataSetChanged();
            }
            public void afterTextChanged(Editable e){}
        });
        dialog.show();
    }
    private LinearLayout dialogBody(ScrollView s){
        LinearLayout l=Ui.col(this); l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);Ui.pad(l,18);s.addView(l);return l;
    }
    private EditText number(LinearLayout l,String label,long initial){
        l.addView(Ui.text(this,label,14,Ui.MUTED,false));
        EditText e=new EditText(this);e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);e.setSingleLine(true);
        e.setText(Long.toString(initial));e.setTextDirection(View.TEXT_DIRECTION_LTR);l.addView(e);Ui.gap(l,10);return e;
    }
    private void editRule(String pkg,String label,Engine.Rule old){
        ScrollView scroll=new ScrollView(this);LinearLayout l=dialogBody(scroll);
        EditText quota=number(l,"مدت استفاده مجاز (دقیقه)",old==null?5:Math.max(1,old.quotaMs/Engine.MINUTE));
        EditText cooldown=number(l,"مدت انتظار پس از مصرف سهمیه (دقیقه)",old==null?120:Math.max(1,old.cooldownMs/Engine.MINUTE));
        CheckBox test=new CheckBox(this);test.setText("حالت تست سریع: ۳۰ ثانیه استفاده / ۶۰ ثانیه انتظار");
        test.setChecked(old!=null && old.quotaMs==30_000 && old.cooldownMs==60_000);l.addView(test);
        test.setOnCheckedChangeListener((b,c)->{quota.setEnabled(!c);cooldown.setEnabled(!c);});
        quota.setEnabled(!test.isChecked());cooldown.setEnabled(!test.isChecked());
        Ui.gap(l,12);
        CheckBox allDay=new CheckBox(this);allDay.setText("محدودیت در تمام روز");allDay.setChecked(old==null||old.allDay);l.addView(allDay);
        final int[] times={old==null?9*60:old.startMinute,old==null?18*60:old.endMinute};
        LinearLayout timesRow=Ui.row(this);
        Button start=Ui.button(this,"از "+Ui.clock(times[0]),false),end=Ui.button(this,"تا "+Ui.clock(times[1]),false);
        timesRow.addView(start,new LinearLayout.LayoutParams(0,-2,1));timesRow.addView(end,new LinearLayout.LayoutParams(0,-2,1));l.addView(timesRow);
        start.setOnClickListener(v->new TimePickerDialog(this,(p,h,m)->{times[0]=h*60+m;start.setText("از "+Ui.clock(times[0]));},times[0]/60,times[0]%60,true).show());
        end.setOnClickListener(v->new TimePickerDialog(this,(p,h,m)->{times[1]=h*60+m;end.setText("تا "+Ui.clock(times[1]));},times[1]/60,times[1]%60,true).show());
        timesRow.setVisibility(allDay.isChecked()?View.GONE:View.VISIBLE);
        allDay.setOnCheckedChangeListener((b,c)->timesRow.setVisibility(c?View.GONE:View.VISIBLE));
        Ui.gap(l,10);l.addView(Ui.text(this,"بازه هر روز تکرار می‌شود. از نیمه‌شب هم می‌تواند عبور کند. خارج از بازه اپ آزاد است و زمان مصرف نمی‌شود. دوره انتظار در پس‌زمینه ادامه دارد.",13,Ui.MUTED,false));
        if(old!=null){Ui.gap(l,8);l.addView(Ui.text(this,"ذخیره تنظیمات جدید، سهمیه و انتظار فعلی را از نو شروع می‌کند.",13,Ui.MUTED,false));}
        AlertDialog d=new AlertDialog.Builder(this).setTitle(label).setView(scroll).setNegativeButton("لغو",null).setPositiveButton("ذخیره",null).create();
        d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try {
                long q=test.isChecked()?30_000:parse(quota,1,1440)*Engine.MINUTE;
                long c=test.isChecked()?60_000:parse(cooldown,1,10080)*Engine.MINUTE;
                if(!allDay.isChecked()&&times[0]==times[1]){Toast.makeText(this,"ساعت شروع و پایان باید متفاوت باشند.",Toast.LENGTH_LONG).show();return;}
                store.put(new Engine.Rule(pkg,label,q,c,allDay.isChecked(),times[0],times[1],old==null||old.enabled),true);
                d.dismiss();draw();
            }catch(IllegalArgumentException ex){Toast.makeText(this,"مدت استفاده ۱ تا ۱۴۴۰ و انتظار ۱ تا ۱۰۰۸۰ دقیقه باشد.",Toast.LENGTH_LONG).show();}
        }));d.show();
    }
    private static long parse(EditText e,long min,long max){
        long n;
        try{n=Long.parseLong(e.getText().toString().trim());}catch(NumberFormatException ex){throw new IllegalArgumentException();}
        if(n<min||n>max)throw new IllegalArgumentException();return n;
    }
    private void editPrefs(){
        ScrollView scroll=new ScrollView(this);LinearLayout l=dialogBody(scroll);
        l.addView(Ui.text(this,"جمله‌های شخصی؛ هر خط یک جمله",16,Ui.INK,true));
        EditText messages=new EditText(this);messages.setMinLines(5);messages.setGravity(Gravity.TOP|Gravity.RIGHT);messages.setText(store.reminderText());l.addView(messages);
        CheckBox playful=new CheckBox(this);playful.setText("بازی دکمه فراری در پایان سهمیه");playful.setChecked(store.playful());l.addView(playful);
        Ui.gap(l,12);
        l.addView(Ui.text(this,"هر دهمین مراجعه در زمان قفل، یک پیشنهاد تبلیغاتی از سازنده می‌بینی. فهرست از گیت‌هاب دریافت می‌شه. تعداد نمایش‌ها فقط روی همین گوشی ذخیره می‌شه و خروج همیشه آزاده.",13,Ui.MUTED,false));
        new AlertDialog.Builder(this).setTitle("جملات شخصی و بازی").setView(scroll)
            .setNegativeButton("لغو",null).setPositiveButton("ذخیره",(d,w)->
                store.savePrefs(messages.getText().toString(),playful.isChecked())).show();
    }
    private void about(){
        String[] links={"https://github.com/hanidabir","https://www.linkedin.com/in/haniyeh-dabir/","https://github.com/DokuBook/Doku-focus"};
        new AlertDialog.Builder(this).setTitle("درباره")
            .setItems(new String[]{"GitHub","LinkedIn","گیت‌هاب پروژه"},(d,i)->{
                try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(links[i])));}
                catch(ActivityNotFoundException e){Toast.makeText(this,links[i],Toast.LENGTH_LONG).show();}
            }).show();
    }
    private void restrictedHelp(){
        new AlertDialog.Builder(this).setTitle("وقتی اندروید دسترسی رو محدود می‌کنه")
            .setMessage("اگر App was denied access رو دیدی، پیام رو ببند. فقط اگه به منبع نصب اعتماد داری ادامه بده.\n\n۱. «اطلاعات برنامه» رو بزن. از منوی سه‌نقطه، Allow restricted settings (اجازه تنظیمات محدودشده) رو انتخاب کن و هویتت رو تأیید کن.\n\n۲. برگرد و «تنظیم دسترسی اندروید» رو بزن. در Accessibility ← Installed apps گزینه Doku Focus رو باز و فعال کن.\n\nاگه گزینه رو ندیدی، اول یک بار توی Accessibility روی نام برنامه بزن و دوباره اطلاعات برنامه رو بررسی کن. نیازی به خاموش کردن حفاظت سراسری گوشی نیست.")
            .setPositiveButton("اطلاعات برنامه",(d,w)->startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:"+getPackageName()))))
            .setNeutralButton("دسترسی‌پذیری",(d,w)->disclose()).setNegativeButton("بستن",null).show();
    }
}
