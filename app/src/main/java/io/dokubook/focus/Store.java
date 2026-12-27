package io.dokubook.focus;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;

final class Store {
    static final String DEFAULT_REMINDERS = "برای چی وارد این برنامه شدی؟\nاین وقت رو می‌تونی به یکی از هدف‌هات اختصاص بدی.\nقبل از ادامه، یه نفس عمیق بکش.\nقرار بود فقط چند دقیقه اینجا باشی.\nاستراحت حق توئه؛ اما آیا این واقعاً استراحته؟";
    // Replace with your final direct raw HTTPS feed URL before public release.
    static final String DEFAULT_FEED_URL = "https://raw.githubusercontent.com/DokuBook/Doku-focus/main/app/src/main/res/raw/ads.csv";
    final SharedPreferences p;
    Store(Context c) { p = c.getSharedPreferences("nice_try", Context.MODE_PRIVATE); }
    List<Engine.Rule> rules() {
        ArrayList<Engine.Rule> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(p.getString("rules", "[]"));
            for (int i=0; i<a.length(); i++) {
                try {
                    JSONObject j = a.getJSONObject(i);
                    out.add(new Engine.Rule(j.getString("package"), j.getString("label"),
                        j.getLong("quotaMs"), j.getLong("cooldownMs"), j.getBoolean("allDay"),
                        j.getInt("start"), j.getInt("end"), j.optBoolean("enabled", true)));
                } catch (Exception ignored) {}
            }
        } catch (JSONException ignored) {}
        return out;
    }
    Engine.Rule rule(String pkg) {
        if (pkg == null) return null;
        for (Engine.Rule r : rules()) if (r.packageName.equals(pkg)) return r;
        return null;
    }
    private void saveRules(List<Engine.Rule> rules, SharedPreferences.Editor e) {
        JSONArray a = new JSONArray();
        for (Engine.Rule r : rules) {
            try {
                JSONObject j = new JSONObject();
                j.put("package",r.packageName).put("label",r.label).put("quotaMs",r.quotaMs)
                 .put("cooldownMs",r.cooldownMs).put("allDay",r.allDay).put("start",r.startMinute)
                 .put("end",r.endMinute).put("enabled",r.enabled);
                a.put(j);
            } catch (JSONException ex) { throw new IllegalStateException(ex); }
        }
        e.putString("rules",a.toString()).apply();
    }
    void put(Engine.Rule r, boolean reset) {
        List<Engine.Rule> all = rules();
        int i=0; for (;i<all.size();i++) if (all.get(i).packageName.equals(r.packageName)) break;
        if (i<all.size()) all.set(i,r); else all.add(r);
        SharedPreferences.Editor e = p.edit();
        if (reset) e.remove("state:"+r.packageName);
        saveRules(all,e);
    }
    void delete(String pkg) {
        List<Engine.Rule> all=rules(); all.removeIf(r -> r.packageName.equals(pkg));
        saveRules(all,p.edit().remove("state:"+pkg));
    }
    Engine.State state(String pkg) {
        Engine.State s = new Engine.State();
        try {
            JSONObject j = new JSONObject(p.getString("state:"+pkg,"{}"));
            s.usedMs=Math.max(0,j.optLong("used"));
            s.unlockWall=j.optLong("unlockWall");
            s.unlockElapsed=j.optLong("unlockElapsed");
            s.boot=j.optInt("boot",-1);
        } catch (JSONException ignored) {}
        return s;
    }
    void state(String pkg, Engine.State s) {
        try {
            JSONObject j=new JSONObject();
            j.put("used",s.usedMs).put("unlockWall",s.unlockWall)
             .put("unlockElapsed",s.unlockElapsed).put("boot",s.boot);
            p.edit().putString("state:"+pkg,j.toString()).apply();
        } catch (JSONException ex) { throw new IllegalStateException(ex); }
    }

    String reminderText() { return p.getString("reminders", DEFAULT_REMINDERS); }
    static List<String> lines(String s) {
        ArrayList<String> lines=new ArrayList<>();
        for (String line : s.split("\\r?\\n")) {
            String trimmed=line.trim();
            if (!trimmed.isEmpty() && !lines.contains(trimmed)) lines.add(trimmed);
        }
        return lines;
    }
    // Shuffled bag, persisted as indices. No repeats until all distinct messages are visited.
    String nextReminder() {
        List<String> lines=lines(reminderText());
        if (lines.isEmpty()) return "یه لحظه مکث کن. الان چی برات مهم‌تره؟";
        ArrayList<Integer> bag=new ArrayList<>();
        String raw=p.getString("reminderBag","");
        for (String v:raw.split(",")) {
            try { int x=Integer.parseInt(v); if (x>=0 && x<lines.size() && !bag.contains(x)) bag.add(x); }
            catch (NumberFormatException ignored) {}
        }
        if (bag.isEmpty()) {
            for(int i=0;i<lines.size();i++) bag.add(i);
            Collections.shuffle(bag);
            int last=p.getInt("lastReminder",-1);
            if(bag.size()>1 && bag.get(0)==last) Collections.swap(bag,0,1);
        }
        int index=bag.remove(0);
        StringBuilder next=new StringBuilder(); for(int i:bag) next.append(i).append(",");
        p.edit().putString("reminderBag",next.toString()).putInt("lastReminder",index).apply();
        return lines.get(index);
    }
    void recordView(String id){
        String key="adViews:"+id;
        p.edit().putLong(key,p.getLong(key,0)+1L).apply();
    }
    String report(){
        TreeMap<String,Long> totals=new TreeMap<>();
        for(Map.Entry<String,?> entry:p.getAll().entrySet()){
            if(entry.getKey().startsWith("adViews:") && entry.getValue() instanceof Long)
                totals.put(entry.getKey().substring(8),(Long)entry.getValue());
        }
        StringBuilder out=new StringBuilder("ad_id,impressions\n");
        for(Map.Entry<String,Long> row:totals.entrySet())
            out.append(row.getKey()).append(',').append(row.getValue()).append('\n');
        return out.toString();
    }
    boolean promoTurn() {
        int n=PromoFeed.nextSlot(p.getInt("visitV2",0));
        p.edit().putInt("visitV2",n).apply();
        return n==0;
    }
    boolean playful() { return p.getBoolean("playful",true); }
    void savePrefs(String reminders, boolean playful) {
        SharedPreferences.Editor e=p.edit().putBoolean("playful",playful);
        if(!reminders.equals(reminderText()))
            e.putString("reminders",reminders).remove("reminderBag").remove("lastReminder");
        e.apply();
    }
}
