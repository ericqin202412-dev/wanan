package app.zaowan.guard;

import android.app.ActivityManager;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 让守护不容易被系统停掉：常驻通知、定时检查、停掉后提醒或自动恢复。 */
final class KeepAlive {
    private static final int RUNNING = 1, STOPPED = 2;
    private static final long EVERY = 15 * 60_000L;
    static final String CHECK = "app.zaowan.guard.CHECK";

    private KeepAlive() {}

    /** 无障碍开关是否开着。开着但没在运行，就是被系统停掉了。 */
    static boolean enabled(Context c) {
        return Rules.hasService(services(c), c.getPackageName());
    }
    private static String services(Context c) {
        return Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
    }

    // ---------- 通知 ----------

    /** 通知渠道是 API 26 才有的，编译用的是 API 23，所以用反射。 */
    private static Notification note(Context c, String id, String name, int importance, String title, String text)
            throws Exception {
        Class<?> k = Class.forName("android.app.NotificationChannel");
        Object ch = k.getConstructor(String.class, CharSequence.class, int.class).newInstance(id, name, importance);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationManager.class.getMethod("createNotificationChannel", k).invoke(nm, ch);
        Notification.Builder b = Notification.Builder.class.getConstructor(Context.class, String.class).newInstance(c, id);
        b.setSmallIcon(R.drawable.ic_note);
        b.setContentTitle(title);
        b.setContentText(text);
        b.setShowWhen(false);
        b.setOnlyAlertOnce(true);
        b.setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return b.build();
    }

    /** 变成前台服务。失败时守护照常工作，只是更容易被清理，下次再试。 */
    static boolean foreground(Service s) {
        try {
            s.startForeground(RUNNING, note(s, "run", "守护运行中", 2, "晚安正在守护", "这条通知能让它不容易被系统关掉"));
            return true;
        } catch (Exception e) {
            GuardService.log("常驻通知失败：" + e.getClass().getSimpleName());
            return false;
        }
    }

    static void alert(Context c) {
        try {
            Notification n = note(c, "stopped", "守护被停掉时提醒", 4, "晚安被系统停掉了", "点这里重新打开，不然到时间拦不住");
            n.flags |= Notification.FLAG_AUTO_CANCEL;
            ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(STOPPED, n);
        } catch (Exception ignored) { }
    }
    static void clearAlert(Context c) {
        ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(STOPPED);
    }

    static boolean canNotify(Context c) {
        try {
            Object nm = c.getSystemService(Context.NOTIFICATION_SERVICE);
            return (Boolean) NotificationManager.class.getMethod("areNotificationsEnabled").invoke(nm);
        } catch (Exception e) { return true; }
    }

    static boolean unrestricted(Context c) {
        return ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isIgnoringBatteryOptimizations(c.getPackageName());
    }

    // ---------- 多任务界面 ----------

    /** 从多任务里隐藏，免得顺手划掉。划掉会连守护一起结束。 */
    static void hide(Context c, boolean on) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return;
        try {
            for (ActivityManager.AppTask t : am.getAppTasks()) t.setExcludeFromRecents(on);
        } catch (RuntimeException ignored) { }
    }

    // ---------- 停掉的原因 ----------

    /** 系统记录的最近几次退出原因，安卓 11 起才有。 */
    static String exits(Context c) {
        StringBuilder b = new StringBuilder();
        try {
            Object am = c.getSystemService(Context.ACTIVITY_SERVICE);
            List<?> l = (List<?>) ActivityManager.class.getMethod("getHistoricalProcessExitReasons",
                    String.class, int.class, int.class).invoke(am, c.getPackageName(), 0, 8);
            Class<?> k = Class.forName("android.app.ApplicationExitInfo");
            SimpleDateFormat f = new SimpleDateFormat("MM-dd HH:mm:ss ", Locale.CHINA);
            for (Object o : l) b.append(f.format(new Date((Long) k.getMethod("getTimestamp").invoke(o))))
                    .append(Rules.exitReason((Integer) k.getMethod("getReason").invoke(o)))
                    .append(" · ").append(k.getMethod("getDescription").invoke(o)).append('\n');
        } catch (Exception e) {
            return "系统没有提供（" + e.getClass().getSimpleName() + "）\n";
        }
        return b.length() == 0 ? "没有记录\n" : b.toString();
    }

    /** 程序自己出错时记下来，下次能看到。 */
    static void catchCrash(Context c) {
        final Thread.UncaughtExceptionHandler old = Thread.getDefaultUncaughtExceptionHandler();
        if (old instanceof Catcher) return;
        Thread.setDefaultUncaughtExceptionHandler(new Catcher(new Store(c), old));
    }
    private static final class Catcher implements Thread.UncaughtExceptionHandler {
        private final Store store;
        private final Thread.UncaughtExceptionHandler old;
        Catcher(Store s, Thread.UncaughtExceptionHandler o) { store = s; old = o; }
        @Override public void uncaughtException(Thread t, Throwable e) {
            try {
                StringBuilder b = new StringBuilder(new SimpleDateFormat("MM-dd HH:mm:ss ", Locale.CHINA).format(new Date()));
                b.append(e);
                StackTraceElement[] s = e.getStackTrace();
                for (int i = 0; i < s.length && i < 8; i++) b.append("\n  ").append(s[i]);
                store.crash(b.toString());
            } catch (RuntimeException ignored) { }
            if (old != null) old.uncaughtException(t, e);
        }
    }

    // ---------- 定时检查 ----------

    /** 不唤醒手机：熄屏时到点了，会等下次亮屏再检查。 */
    static void schedule(Context c) {
        PendingIntent p = PendingIntent.getBroadcast(c, 0, new Intent(c, WatchReceiver.class).setAction(CHECK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE))
                .set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + EVERY, p);
    }

    // ---------- 自动恢复 ----------

    /** 只有用电脑授权过才行，见 README“自动恢复”。 */
    static boolean canHeal(Context c) {
        return c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED;
    }

    /** 替用户把无障碍开关关掉再打开，不动其他应用的无障碍服务。 */
    static void heal(final Context c) {
        final String me = c.getPackageName() + "/" + GuardService.class.getName();
        final ContentResolver r = c.getContentResolver();
        try {
            Settings.Secure.putString(r, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                    Rules.withoutService(services(c), c.getPackageName()));
        } catch (RuntimeException e) { return; }
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                try {
                    String rest = Rules.withoutService(services(c), c.getPackageName());
                    Settings.Secure.putString(r, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                            rest.isEmpty() ? me : rest + ":" + me);
                    Settings.Secure.putInt(r, Settings.Secure.ACCESSIBILITY_ENABLED, 1);
                } catch (RuntimeException ignored) { }
            }
        }, 800);
    }
}
