package app.zaowan.guard;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Calendar;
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

    long releaseAt() { return p.getLong("release", 0); }
    void releaseAt(long t) { p.edit().putLong("release", t).apply(); }

    static int nowMinute() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    boolean inWindow() { return Rules.inWindow(nowMinute(), start(), end()); }
    boolean blockingNow() {
        return inWindow() && !Rules.released(System.currentTimeMillis(), releaseAt());
    }
}
