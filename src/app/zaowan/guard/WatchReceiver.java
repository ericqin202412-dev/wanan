package app.zaowan.guard;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

/** 隔一会儿看看守护还在不在。用户自己关掉的不管，只处理被系统停掉的。 */
public class WatchReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent i) {
        final Context c = context.getApplicationContext();
        KeepAlive.schedule(c);
        // 开机和更新后系统会自己拉起服务，这里只重新排好检查
        if (!KeepAlive.CHECK.equals(i.getAction()) || !stopped(c)) return;
        final PendingResult r = goAsync();
        // 进程可能刚被叫醒，给系统几秒重新连上服务
        final Handler h = new Handler(Looper.getMainLooper());
        h.postDelayed(new Runnable() {
            @Override public void run() {
                if (!stopped(c)) { r.finish(); return; }
                if (!KeepAlive.canHeal(c)) { KeepAlive.alert(c); r.finish(); return; }
                KeepAlive.heal(c);
                h.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (stopped(c)) KeepAlive.alert(c);
                        r.finish();
                    }
                }, 4_000);
            }
        }, 5_000);
    }

    private static boolean stopped(Context c) { return !GuardService.running && KeepAlive.enabled(c); }
}
