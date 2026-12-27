package io.dokubook.focus;

import android.content.Context;
import android.content.Intent;
import android.content.pm.*;
import android.provider.Settings;
import java.util.*;

final class Packages {
    static Set<String> protectedPackages(Context c) {
        Set<String> out=new HashSet<>(Arrays.asList(c.getPackageName(),"io.nicetry.focus","android","com.android.settings",
            "com.android.systemui","com.google.android.permissioncontroller","com.android.permissioncontroller",
            "com.google.android.packageinstaller","com.android.packageinstaller",
            "com.android.phone","com.android.incallui","com.samsung.android.incallui"));
        for(ResolveInfo info:c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),0))
            out.add(info.activityInfo.packageName);
        try {
            String ime=Settings.Secure.getString(c.getContentResolver(),Settings.Secure.DEFAULT_INPUT_METHOD);
            if(ime!=null && ime.contains("/")) out.add(ime.substring(0,ime.indexOf('/')));
            android.telecom.TelecomManager t=(android.telecom.TelecomManager)c.getSystemService(Context.TELECOM_SERVICE);
            if(t!=null && t.getDefaultDialerPackage()!=null) out.add(t.getDefaultDialerPackage());
        } catch(Exception ignored) {}
        return out;
    }
    static final class Item {
        final String pkg,label;
        Item(String pkg,String label){this.pkg=pkg;this.label=label;}
        @Override public String toString(){return label+"\n"+pkg;}
    }
    static List<Item> launchables(Context c) {
        PackageManager pm=c.getPackageManager();
        Set<String> excluded=protectedPackages(c);
        Map<String,Item> byPackage=new HashMap<>();
        for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
            String pkg=r.activityInfo.packageName;
            if(!excluded.contains(pkg)) byPackage.putIfAbsent(pkg,new Item(pkg,r.loadLabel(pm).toString()));
        }
        List<Item> list=new ArrayList<>(byPackage.values());
        list.sort(Comparator.comparing(x->x.label.toLowerCase(Locale.ROOT)));
        return list;
    }
}
