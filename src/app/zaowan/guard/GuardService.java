package app.zaowan.guard;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

public class GuardService extends AccessibilityService {
    static volatile boolean running;
    /** 最近的微信页面名，只在内存里，用来排查识别失效。 */
    static final ArrayDeque<String> LOG = new ArrayDeque<>();

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Tracker tracker = new Tracker();
    private Store store;
    private View cover;
    private long lastBlock = -60_000;
    private boolean registered;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            h.removeCallbacks(this);
            check();
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm.isInteractive()) h.postDelayed(this, 15_000);
        }
    };
    private final Runnable hide = new Runnable() {
        @Override public void run() { hideCover(); }
    };
    private final Runnable recheck = new Runnable() {
        @Override public void run() {
            // 第一次没退出去，就直接回桌面
            if (store.blockingNow()
                    && tracker.check(store.blocked(), store.weChatVideo()) != Tracker.NONE) {
                performGlobalAction(GLOBAL_ACTION_HOME);
                tracker.left();
            }
        }
    };
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { tick.run(); }
    };

    @Override protected void onServiceConnected() {
        store = new Store(this);
        running = true;
        if (!registered) {
            IntentFilter f = new IntentFilter(Intent.ACTION_USER_PRESENT);
            f.addAction(Intent.ACTION_SCREEN_ON);
            registerReceiver(screen, f);
            registered = true;
        }
        tick.run();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (store == null || e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        if (ignore(pkg)) return;
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            String cls = e.getClassName() == null ? "" : e.getClassName().toString();
            tracker.onWindow(pkg, cls);
            if (Rules.WECHAT.equals(pkg)) log("微信 " + cls);
        } else {
            tracker.onScroll(pkg);
        }
        check();
    }

    private boolean ignore(String pkg) {
        if (pkg.equals(getPackageName()) || pkg.equals("android") || pkg.equals("com.android.systemui"))
            return true;
        String ime = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        return ime != null && ime.startsWith(pkg + "/");
    }

    private void check() {
        if (store == null || !store.blockingNow()) return;
        int what = tracker.check(store.blocked(), store.weChatVideo());
        if (what == Tracker.NONE) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastBlock < 800) return;   // 正在退出，等 recheck
        // 视频号先只退一步，留在微信里；10 秒内又被拦说明没退成，回桌面。其他应用直接回桌面
        boolean back = what == Tracker.WECHAT_VIDEO && now - lastBlock > 10_000;
        lastBlock = now;
        performGlobalAction(back ? GLOBAL_ACTION_BACK : GLOBAL_ACTION_HOME);
        log(what == Tracker.WECHAT_VIDEO ? "→ 已拦截视频号" : "→ 已拦截 " + tracker.pkg());
        tracker.left();
        showCover();
        h.removeCallbacks(recheck);
        h.postDelayed(recheck, 1_000);
    }

    private void showCover() {
        h.removeCallbacks(hide);
        if (cover == null) {
            float d = getResources().getDisplayMetrics().density;
            int pad = (int) (32 * d);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            box.setPadding(pad, pad, pad, pad);
            box.setBackgroundColor(0xFF1A2052);
            box.setClickable(true);
            TextView t = new TextView(this);
            t.setText("现在不刷视频");
            t.setTextColor(0xFFFFD98A);
            t.setTextSize(30);
            t.setGravity(Gravity.CENTER);
            TextView s = new TextView(this);
            s.setText(Rules.hhmm(store.end()) + " 以后再看");
            s.setTextColor(0xFFE4E7FF);
            s.setTextSize(18);
            s.setGravity(Gravity.CENTER);
            s.setPadding(0, (int) (12 * d), 0, (int) (32 * d));
            Button b = new Button(this);
            b.setText("知道了");
            b.setTextSize(16);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { hideCover(); }
            });
            box.addView(t);
            box.addView(s);
            box.addView(b, new LinearLayout.LayoutParams((int) (160 * d), (int) (52 * d)));
            // 不抢焦点，这样“返回”会作用在下面的微信上
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.OPAQUE);
            try {
                ((WindowManager) getSystemService(WINDOW_SERVICE)).addView(box, lp);
                cover = box;
            } catch (RuntimeException ex) {
                log("提示页显示失败：" + ex.getClass().getSimpleName());
            }
        }
        h.postDelayed(hide, 4_000);   // 自动消失，不会挡住来电等
    }

    private void hideCover() {
        h.removeCallbacks(hide);
        if (cover == null) return;
        try {
            ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(cover);
        } catch (RuntimeException ignored) { }
        cover = null;
    }

    private static void log(String s) {
        String line = new SimpleDateFormat("HH:mm:ss ", Locale.CHINA).format(new Date()) + s;
        LOG.addFirst(line);
        while (LOG.size() > 40) LOG.removeLast();
    }

    @Override public void onInterrupt() { }

    @Override public void onDestroy() {
        running = false;
        h.removeCallbacksAndMessages(null);
        hideCover();
        if (registered) unregisterReceiver(screen);
        registered = false;
        super.onDestroy();
    }
}
