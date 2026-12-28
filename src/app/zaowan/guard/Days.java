package app.zaowan.guard;

import java.util.ArrayList;
import java.util.List;

/** 时段、日历、打卡的计算。时间一律用“本地时间的第几分钟”，日期用“第几天”。 */
public final class Days {
    public static final int NONE = 0, KEPT = 1, RELEASED = 2, BROKEN = 3, MADE_UP = 4;
    public static final int[] GOALS = {3, 7, 21, 50, 100};
    public static final int NO_DAY = Integer.MIN_VALUE;
    static final int OPEN_BEFORE = 120, OPEN_AFTER = 15;
    /** 早睡提前 15 分钟提醒；早起一到可打卡时间就提醒；其他到点提醒。 */
    static final int[] REMIND_BEFORE = {15, OPEN_BEFORE, 0};

    private Days() {}

    public static final class Period {
        public final int start, end, mask;   // mask 第 0 位是周一
        public Period(int s, int e, int m) { start = s; end = e; mask = m; }
        public boolean active(long local) {
            int d = day(local), m = minute(local);
            if (start == end) return false;
            if (start < end) return m >= start && m < end && on(d);
            return (m >= start && on(d)) || (m < end && on(d - 1));
        }
        private boolean on(int d) { return (mask >> weekday(d) & 1) == 1; }
    }

    public static int day(long local) { return (int) Rules.div(local, 1440L); }
    public static int minute(long local) { return (int) Rules.mod(local, 1440L); }
    /** 0 = 周一 */
    public static int weekday(int d) { return Rules.mod(d + 3, 7); }

    public static List<Period> parse(String s) {
        List<Period> out = new ArrayList<>();
        for (String x : s.split(";")) {
            String[] p = x.split(",");
            if (p.length == 3) out.add(new Period(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])));
        }
        return out;
    }
    public static String format(List<Period> l) {
        StringBuilder b = new StringBuilder();
        for (Period p : l) b.append(p.start).append(',').append(p.end).append(',').append(p.mask).append(';');
        return b.toString();
    }

    public static boolean anyActive(long local, List<Period> l) {
        for (Period p : l) if (p.active(local)) return true;
        return false;
    }
    /** 当前这段拦截到几点结束（时段相连时合并计算）。 */
    public static long activeUntil(long local, List<Period> l) {
        long t = local;
        while (t < local + 2880 && anyActive(t, l)) t++;
        return t;
    }
    public static long nextStart(long local, List<Period> l) {
        for (long t = local; t < local + 8 * 1440; t++) if (anyActive(t, l)) return t;
        return -1;
    }

    /** 固定时段算在它结束的那一天。 */
    public static long spanStart(int d, int s, int e) { return (s < e ? d : d - 1) * 1440L + s; }
    public static long spanEnd(int d, int e) { return d * 1440L + e; }
    public static int fixedDay(long local, int s, int e) {
        int d = day(local);
        return s > e && minute(local) >= s ? d + 1 : d;
    }
    /** 守护关掉的这段时间，是否影响了第 d 天（2 分钟以内不算）。 */
    public static boolean broke(int d, int s, int e, long offFrom, long offTo) {
        return s != e && Math.min(spanEnd(d, e), offTo) - Math.max(spanStart(d, s, e), offFrom) >= 2;
    }

    /** 现在给目标时间 t 打卡，算哪一天；不在可打卡时间返回 NO_DAY。 */
    public static int checkInDay(long local, int t) {
        for (int d = day(local) - 1; d <= day(local) + 1; d++) {
            long target = d * 1440L + t;
            if (local >= target - OPEN_BEFORE && local <= target + OPEN_AFTER) return d;
        }
        return NO_DAY;
    }
    public static int remindDay(long local, int t, int slot) {
        int d = checkInDay(local, t);
        return d != NO_DAY && local >= d * 1440L + t - REMIND_BEFORE[slot] ? d : NO_DAY;
    }

    public static boolean counts(int mark) { return mark == KEPT || mark == MADE_UP; }
    public static int nextGoal(int total) {
        for (int g : GOALS) if (g > total) return g;
        return 0;
    }
}
