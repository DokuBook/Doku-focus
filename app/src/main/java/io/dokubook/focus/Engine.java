package io.dokubook.focus;

/** The time policy is independent of Android; see tests/EngineTest.java. */
public final class Engine {
    public static final long SECOND = 1000L;
    public static final long MINUTE = 60 * SECOND;

    public static final class Rule {
        public final String packageName, label;
        public final long quotaMs, cooldownMs;
        public final boolean allDay, enabled;
        public final int startMinute, endMinute;
        public Rule(String packageName, String label, long quotaMs, long cooldownMs,
                    boolean allDay, int startMinute, int endMinute, boolean enabled) {
            if (quotaMs < SECOND || cooldownMs < SECOND ||
                startMinute < 0 || startMinute >= 1440 || endMinute < 0 || endMinute >= 1440)
                throw new IllegalArgumentException("Invalid time rule");
            this.packageName = packageName; this.label = label; this.quotaMs = quotaMs;
            this.cooldownMs = cooldownMs; this.allDay = allDay;
            this.startMinute = startMinute; this.endMinute = endMinute; this.enabled = enabled;
        }
        public boolean activeAt(int minuteOfDay) {
            if (!enabled) return false;
            if (allDay || startMinute == endMinute) return true;
            if (startMinute < endMinute) return minuteOfDay >= startMinute && minuteOfDay < endMinute;
            return minuteOfDay >= startMinute || minuteOfDay < endMinute;
        }
    }

    public static final class State {
        public long usedMs, unlockWall, unlockElapsed;
        public int boot = -1;
        public long lastUseWall, lastUseElapsed;
        public int lastUseBoot = -1;
        public void touch(long wall,long elapsed,int currentBoot){
            lastUseWall=wall; lastUseElapsed=elapsed; lastUseBoot=currentBoot;
        }
        public boolean hasCooldown() { return unlockWall > 0; }
        public void clear() { usedMs = unlockWall = unlockElapsed = lastUseWall = lastUseElapsed = 0; boot = lastUseBoot = -1; }
        public long remaining(long wall, long elapsed, int bootNow) {
            if (!hasCooldown()) return 0;
            return Math.max(0, boot >= 0 && boot == bootNow ? unlockElapsed - elapsed : unlockWall - wall);
        }
    }

    /** Re-anchor to monotonic time on a new boot; reset the quota after timeout. */
    public static boolean normalize(State s, long wall, long elapsed, int bootNow) {
        if (!s.hasCooldown()) return false;
        long remaining = s.remaining(wall, elapsed, bootNow);
        if (remaining <= 0) { s.clear(); return true; }
        if (bootNow >= 0 && s.boot != bootNow) {
            s.unlockElapsed = elapsed + remaining;
            s.boot = bootNow;
            return true;
        }
        return false;
    }

    /** A partial allowance refills after a continuous break. Reading this
     * deadline does not extend it. Old states without a timestamp start fresh. */
    public static boolean refillAfterBreak(Rule r, State s, long wall, long elapsed, int bootNow) {
        if(s.hasCooldown() || s.usedMs<=0)return false;
        long age=bootNow>=0 && s.lastUseBoot==bootNow
            ? elapsed-s.lastUseElapsed : wall-s.lastUseWall;
        if(s.lastUseWall<=0 || age>=r.cooldownMs){
            s.clear();
            return true;
        }
        if(bootNow>=0 && s.lastUseBoot!=bootNow){
            s.touch(wall-Math.max(0,age),elapsed-Math.max(0,age),bootNow);
            return true;
        }
        return false;
    }

    /** Returns true only on the transition into cooldown. Consume elapsed interactive
     * foreground time; while locked, don't consume anything. */
    public static boolean advance(Rule r, State s, long wall, long elapsed, int bootNow,
                                  long delta, boolean counting) {
        boolean wasLocked = s.hasCooldown();
        normalize(s, wall, elapsed, bootNow);
        if(wasLocked)return false;
        // Only a return from a break can refill partial usage. A delayed tick
        // while continuously in the foreground is not an idle interval.
        if(!counting){
            refillAfterBreak(r,s,wall,elapsed,bootNow);
            return false;
        }
        if(delta<=0)return false;
        s.touch(wall,elapsed,bootNow);
        s.usedMs = Math.min(r.quotaMs, s.usedMs + Math.min(delta, r.quotaMs));
        if (s.usedMs >= r.quotaMs) {
            s.unlockWall = wall + r.cooldownMs;
            s.unlockElapsed = elapsed + r.cooldownMs;
            s.boot = bootNow;
            return true;
        }
        return false;
    }
}
