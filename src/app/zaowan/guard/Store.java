package app.zaowan.guard;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.List;
import java.util.Random;
import java.util.TimeZone;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Arrays;
import java.util.Set;

/** 所有设置只存在手机本地。 */
final class Store {
    static final Set<String> VIDEO_APPS = new LinkedHashSet<>(Arrays.asList(
            "com.ss.android.ugc.aweme",          // 抖音
            "com.ss.android.ugc.aweme.lite",     // 抖音极速版
            "com.ss.android.yumme.video",        // 抖音精选
            "com.ss.android.ugc.live",           // 抖音火山版
            "com.ss.android.article.video",      // 西瓜视频
            "com.phoenix.read",                  // 红果短剧
            "com.smile.gifmaker",                // 快手
            "com.kuaishou.nebula",               // 快手极速版
            "tv.danmaku.bili",                   // 哔哩哔哩
            "com.baidu.haokan",                  // 好看视频
            "com.tencent.weishi",                // 微视
            "com.tencent.qqlive",                // 腾讯视频
            "com.qiyi.video",                    // 爱奇艺
            "com.youku.phone",                   // 优酷
            "com.hunantv.imgo.activity"));       // 芒果TV

    private final SharedPreferences p;

    Store(Context c) { p = c.getSharedPreferences("guard", Context.MODE_PRIVATE); }

    int start() { return p.getInt("start", 0); }
    int end() { return p.getInt("end", 10 * 60); }
    void times(int s, int e) { p.edit().putInt("start", s).putInt("end", e).apply(); }

    boolean weChatVideo() { return p.getBoolean("wechat", true); }
    void weChatVideo(boolean on) { p.edit().putBoolean("wechat", on).apply(); }

    Set<String> blocked() { return new HashSet<>(p.getStringSet("blocked", VIDEO_APPS)); }
    void blocked(String pkg, boolean on) {
        Set<String> s = blocked();
        if (on) s.add(pkg); else s.remove(pkg);
        p.edit().putStringSet("blocked", s).apply();
    }

    /** “自启动、锁定后台”系统不告诉应用有没有设好，只能由用户自己确认。 */
    boolean flag(String k) { return p.getBoolean(k, false); }
    void flag(String k, boolean on) { p.edit().putBoolean(k, on).apply(); }

    String crash() { return p.getString("crash", ""); }
    void crash(String s) { p.edit().putString("crash", s).commit(); }

    long releaseAt() { return p.getLong("release", 0); }
    void releaseAt(long t) { p.edit().putLong("release", t).apply(); }

    // ---------- 时段 ----------

    static long local(long ms) {
        return Rules.div(ms + TimeZone.getDefault().getOffset(ms), 60_000L);
    }
    static long localNow() { return local(System.currentTimeMillis()); }

    List<Days.Period> custom() { return Days.parse(p.getString("periods", "")); }
    void custom(List<Days.Period> l) { p.edit().putString("periods", Days.format(l)).apply(); }

    List<Days.Period> all() {
        List<Days.Period> l = custom();
        l.add(new Days.Period(start(), end(), 127));
        return l;
    }
    boolean inFixed() { return Rules.inWindow(Days.minute(localNow()), start(), end()); }
    boolean inWindow() { return Days.anyActive(localNow(), all()); }
    boolean released() { return Rules.released(System.currentTimeMillis(), releaseAt()); }
    boolean blockingNow() { return inWindow() && !released(); }
    String until() { return Rules.hhmm(Days.minute(Days.activeUntil(localNow(), all()))); }

    // ---------- 日历 ----------

    int mark(int d) { return p.getInt("d" + d, Days.NONE); }
    private void mark(int d, int m) { p.edit().putInt("d" + d, m).apply(); }

    int total() {
        int n = 0;
        for (java.util.Map.Entry<String, ?> e : p.getAll().entrySet())
            if (e.getKey().matches("d-?\\d+") && Days.counts((Integer) e.getValue())) n++;
        return n;
    }

    /** 守护开始运行：先处理中间被关掉的时间，再结算。 */
    void connected(long bootMs) {
        long now = localNow(), off = p.getLong("off", 0);
        if (p.getLong("since", 0) == 0) {
            int d = Days.day(now) - 1;
            while (Days.spanStart(d, start(), end()) < now) d++;
            p.edit().putLong("since", now).putInt("settled", d - 1).apply();
        } else if (off > 0) {
            boolean reboot = bootMs > off && bootMs - off < 180_000;   // 关机重启不算
            for (int d = Days.day(local(off)) - 1; !reboot && d <= Days.day(now) + 1; d++)
                if (d > settled() && Days.broke(d, start(), end(), local(off), now)) mark(d, Days.BROKEN);
        }
        p.edit().putLong("off", 0).apply();
        settle();
    }
    private int settled() { return p.getInt("settled", 0); }

    void alive() { p.edit().putLong("alive", System.currentTimeMillis()).apply(); }
    void off(boolean now) {
        if (p.getLong("since", 0) == 0 || p.getLong("off", 0) != 0) return;
        // 马上写入，进程可能随后就没了
        p.edit().putLong("off", now ? System.currentTimeMillis() : p.getLong("alive", System.currentTimeMillis())).commit();
    }

    /** 给已经结束的固定时段记一笔。 */
    void settle() {
        if (p.getLong("since", 0) == 0 || p.getLong("off", 0) != 0 || start() == end()) return;
        long now = localNow();
        int d = settled() + 1;
        for (; Days.spanEnd(d, end()) <= now; d++) if (mark(d) == Days.NONE) mark(d, Days.KEPT);
        if (d - 1 != settled()) p.edit().putInt("settled", d - 1).apply();
    }
    void noteRelease() {
        if (!inFixed() || !released()) return;
        int d = Days.fixedDay(localNow(), start(), end());
        if (mark(d) == Days.NONE) mark(d, Days.RELEASED);
    }

    /** 每周一次补签，只能补最近 7 天。返回可补的那天，没有则 NO_DAY。 */
    int canMakeUp() {
        int today = Days.day(localNow());
        if (p.getInt("makeupWeek", Days.NO_DAY) == today - Days.weekday(today)) return Days.NO_DAY;
        for (int d = today; d > today - 7; d--)
            if ((mark(d) == Days.BROKEN || mark(d) == Days.RELEASED)
                    && Days.spanEnd(d, end()) <= localNow()) return d;
        return Days.NO_DAY;
    }
    void makeUp(int d) {
        int today = Days.day(localNow());
        mark(d, Days.MADE_UP);
        p.edit().putInt("makeupWeek", today - Days.weekday(today)).apply();
    }

    // ---------- 打卡 ----------

    static final int HABITS = 3;
    private static final String[] H_NAME = {"早睡", "早起", ""};
    private static final int[] H_TIME = {23 * 60 + 30, 7 * 60 + 30, 20 * 60};

    String habit(int i) { return p.getString("hname" + i, H_NAME[i]); }
    void habit(int i, String name) { p.edit().putString("hname" + i, name).apply(); }
    int habitTime(int i) { return p.getInt("htime" + i, H_TIME[i]); }
    void habitTime(int i, int t) { p.edit().putInt("htime" + i, t).apply(); }
    boolean habitOn(int i) { return p.getBoolean("hon" + i, i < 2) && habit(i).length() > 0; }
    void habitOn(int i, boolean on) { p.edit().putBoolean("hon" + i, on).apply(); }

    int checks(int d) { return p.getInt("c" + d, 0); }
    boolean checked(int d, int i) { return (checks(d) >> i & 1) == 1; }
    void check(int d, int i) { p.edit().putInt("c" + d, checks(d) | 1 << i).apply(); }

    /** 该提醒打卡的项目，没有返回 -1。每项每天只提醒一次。 */
    int dueHabit() {
        for (int i = 0; i < HABITS; i++) {
            if (!habitOn(i)) continue;
            int d = Days.remindDay(localNow(), habitTime(i), i);
            if (d == Days.NO_DAY || checked(d, i) || p.getInt("remind" + i, Days.NO_DAY) == d) continue;
            p.edit().putInt("remind" + i, d).apply();
            return i;
        }
        return -1;
    }

    // ---------- 奖励和激励语 ----------

    String reward(int goal) { return p.getString("reward" + goal, ""); }
    void reward(int goal, String s) { p.edit().putString("reward" + goal, s).apply(); }
    boolean claimed(int goal) { return p.getBoolean("claimed" + goal, false); }
    void claim(int goal) { p.edit().putBoolean("claimed" + goal, true).apply(); }
    /** 已达到但还没兑现的目标，没有返回 0。 */
    int unclaimed() {
        int t = total();
        for (int g : Days.GOALS) if (t >= g && !claimed(g)) return g;
        return 0;
    }
    boolean announce(int goal) {
        if (goal == 0 || p.getInt("announced", 0) >= goal) return false;
        p.edit().putInt("announced", goal).apply();
        return true;
    }

    static final String[] GROUPS = {"深夜", "早晨", "自选时段"};
    private static final String[] WORDS = {
            "今天已经够努力了，剩下的交给睡眠。\n视频明天还在，今晚的觉过了就没了。\n放下手机，明早的你会感谢现在的你。",
            "早上的第一个小时，先留给自己。\n先做一件小事，今天就算赢了开头。\n又忍住了一次，这就是进步。",
            "你给自己留了这段时间，别让它溜走。\n先把手上的事做完，再看也不迟。"};
    private static final Random RND = new Random();
    private String lastWord = "";

    String words(int g) { return p.getString("words" + g, WORDS[g]); }
    void words(int g, String s) {
        if (s.trim().length() == 0) p.edit().remove("words" + g).apply();   // 清空就恢复默认
        else p.edit().putString("words" + g, s.trim()).apply();
    }
    String word() {
        int m = Days.minute(localNow());
        int g = !inFixed() ? 2 : m >= 5 * 60 && m < 18 * 60 ? 1 : 0;
        String[] a = words(g).split("\\s*\n\\s*");
        String w = a[RND.nextInt(a.length)];
        for (int k = 0; k < 5 && w.equals(lastWord); k++) w = a[RND.nextInt(a.length)];
        return lastWord = w;
    }
}
