package app.zaowan.guard;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.provider.Telephony;
import android.telecom.TelecomManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {
    private static final class App { String pkg, name; }

    private Store store;
    private final Handler h = new Handler(Looper.getMainLooper());
    private List<App> apps = new ArrayList<>();
    private boolean loaded;
    private LinearLayout root;
    private TextView status, detail, releaseText;
    private Button enable, release;
    private boolean lastWindow;

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            if (store.inWindow() != lastWindow) build(); else update();
            h.postDelayed(this, 1_000);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        ScrollView sv = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(32));
        sv.addView(root);
        setContentView(sv);
    }

    @Override protected void onResume() {
        super.onResume();
        build();
        loadApps();
        h.removeCallbacks(refresh);
        h.postDelayed(refresh, 1_000);
    }

    @Override protected void onPause() {
        super.onPause();
        h.removeCallbacks(refresh);
    }

    // ---------- 界面 ----------

    private void build() {
        root.removeAllViews();
        lastWindow = store.inWindow();

        LinearLayout c = card();
        status = text(c, "", 26, R.color.text);
        detail = text(c, "", 15, R.color.sub);
        enable = button(c, "去开启", true, new View.OnClickListener() {
            @Override public void onClick(View v) { open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        });

        c = card();
        text(c, "不刷视频的时段", 18, R.color.text);
        final Button s = button(c, "开始　" + Rules.hhmm(store.start()), false, null);
        final Button e = button(c, "结束　" + Rules.hhmm(store.end()), false, null);
        s.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pick(true); }
        });
        e.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pick(false); }
        });

        c = card();
        text(c, "拦截哪些", 18, R.color.text);
        toggle(c, "微信视频号（聊天照常用）", store.weChatVideo(), new Toggle() {
            @Override public void set(boolean on) { store.weChatVideo(on); }
        });
        if (!loaded) {
            text(c, "正在读取已安装的应用…", 15, R.color.sub);
        } else {
            Set<String> blocked = store.blocked();
            for (final App a : apps) {
                if (!blocked.contains(a.pkg) && !Store.VIDEO_APPS.contains(a.pkg)) continue;
                toggle(c, a.name, blocked.contains(a.pkg), new Toggle() {
                    @Override public void set(boolean on) { store.blocked(a.pkg, on); }
                });
            }
            button(c, "添加其他应用", false, new View.OnClickListener() {
                @Override public void onClick(View v) { addApps(); }
            });
        }

        if (lastWindow) {
            c = card();
            text(c, "紧急放行", 18, R.color.text);
            releaseText = text(c, "", 15, R.color.sub);
            release = button(c, "", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    long now = System.currentTimeMillis();
                    boolean busy = Rules.waiting(now, store.releaseAt()) || Rules.released(now, store.releaseAt());
                    store.releaseAt(busy ? 0 : now);
                    update();
                }
            });
        } else {
            release = null;
        }

        c = card();
        text(c, "没拦住怎么办", 18, R.color.text);
        text(c, "先按“防止被系统关掉”设置一遍。如果只是视频号拦不住，多半是微信改了页面，打开一次视频号，再把识别记录截图发给 Claude。",
                15, R.color.sub);
        button(c, "防止被系统关掉", false, new View.OnClickListener() {
            @Override public void onClick(View v) { keepAlive(); }
        });
        button(c, "识别记录", false, new View.OnClickListener() {
            @Override public void onClick(View v) { showLog(); }
        });
        update();
    }

    private void update() {
        boolean on = serviceEnabled();
        long now = System.currentTimeMillis();
        long at = store.releaseAt();
        enable.setVisibility(on && GuardService.running ? View.GONE : View.VISIBLE);
        status.setTextColor(getColor(on && GuardService.running ? R.color.text : R.color.warn));
        if (!on) {
            status.setText("还没开启");
            detail.setText("在无障碍设置里找到“早晚不刷”并打开（可能在“已下载的应用”或“已安装的服务”里）。");
            enable.setText("去开启");
        } else if (!GuardService.running) {
            status.setText("被系统停掉了");
            detail.setText("请在无障碍设置里把“早晚不刷”关掉再重新打开。");
            enable.setText("去重新打开");
        } else if (store.blockingNow()) {
            status.setText("拦截中");
            detail.setText(Rules.hhmm(store.end()) + " 解除");
        } else if (store.inWindow()) {
            status.setText("临时放行中");
            detail.setText("还剩 " + mmss(at + Rules.WAIT_MS + Rules.OPEN_MS - now));
        } else if (store.start() == store.end()) {
            status.setText("没有设置时段");
            detail.setText("开始和结束时间相同，不会拦截。");
        } else {
            status.setText("现在可以看");
            detail.setText(Rules.hhmm(store.start()) + " 开始拦截");
        }
        if (release != null) {
            if (Rules.waiting(now, at)) {
                releaseText.setText("再等 " + mmss(at + Rules.WAIT_MS - now) + "，之后放行 15 分钟。");
                release.setText("算了，不看了");
            } else if (Rules.released(now, at)) {
                releaseText.setText("放行中，到时间自动恢复拦截。");
                release.setText("提前结束放行");
            } else {
                releaseText.setText("真有需要时，申请后等 10 分钟，可以看 15 分钟。");
                release.setText("申请放行");
            }
        }
    }

    private interface Toggle { void set(boolean on); }

    /** 拦截时段内只能加强，不能放松。 */
    private void toggle(LinearLayout parent, String name, boolean on, final Toggle t) {
        final Switch sw = new Switch(this);
        sw.setText(name);
        sw.setTextSize(16);
        sw.setTextColor(getColor(R.color.text));
        sw.setMinHeight(dp(52));
        sw.setChecked(on);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean v) {
                if (!v && store.inWindow()) {
                    b.setChecked(true);
                    locked();
                    return;
                }
                t.set(v);
            }
        });
        parent.addView(sw, new LinearLayout.LayoutParams(-1, -2));
    }

    private void locked() {
        Toast.makeText(this, "拦截时段内不能放松设置，" + Rules.hhmm(store.end()) + " 以后再改", Toast.LENGTH_LONG).show();
    }

    private void pick(final boolean start) {
        if (store.inWindow()) { locked(); return; }
        int m = start ? store.start() : store.end();
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            @Override public void onTimeSet(TimePicker v, int hour, int min) {
                int t = hour * 60 + min;
                store.times(start ? t : store.start(), start ? store.end() : t);
                store.releaseAt(0);
                build();
            }
        }, m / 60, m % 60, true).show();
    }

    private void addApps() {
        final List<App> rest = new ArrayList<>();
        Set<String> blocked = store.blocked();
        for (App a : apps)
            if (!blocked.contains(a.pkg) && !Store.VIDEO_APPS.contains(a.pkg)) rest.add(a);
        String[] names = new String[rest.size()];
        for (int i = 0; i < names.length; i++) names[i] = rest.get(i).name;
        final boolean[] sel = new boolean[names.length];
        new AlertDialog.Builder(this).setTitle("选择要拦截的应用")
                .setMultiChoiceItems(names, sel, new DialogInterface.OnMultiChoiceClickListener() {
                    @Override public void onClick(DialogInterface d, int i, boolean v) { sel[i] = v; }
                })
                .setNegativeButton("取消", null)
                .setPositiveButton("添加", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        for (int i = 0; i < sel.length; i++) if (sel[i]) store.blocked(rest.get(i).pkg, true);
                        build();
                    }
                }).show();
    }

    private void keepAlive() {
        new AlertDialog.Builder(this).setTitle("防止被系统关掉")
                .setMessage("OPPO：在应用信息页的“耗电管理”里，允许自启动和完全后台行为。\n\n"
                        + "华为：打开“设置 → 应用和服务 → 应用启动管理”，关掉“早晚不刷”的自动管理，三个开关全部打开。\n\n"
                        + "两部都建议：打开多任务界面，把“早晚不刷”锁定，避免一键清理时被关掉。\n\n"
                        + "不同系统版本的菜单名称可能略有不同。")
                .setNegativeButton("关闭", null)
                .setPositiveButton("打开应用信息", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", getPackageName(), null)));
                    }
                }).show();
    }

    private void showLog() {
        StringBuilder sb = new StringBuilder();
        for (String s : GuardService.LOG) sb.append(s).append('\n');
        final String all = sb.length() == 0 ? "还没有记录。打开一次微信再回来看。" : sb.toString();
        new AlertDialog.Builder(this).setTitle("识别记录（只有页面名，没有聊天内容）")
                .setMessage(all).setNegativeButton("关闭", null)
                .setPositiveButton("复制", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                                .setPrimaryClip(ClipData.newPlainText("log", all));
                    }
                }).show();
    }

    // ---------- 系统信息 ----------

    private boolean serviceEnabled() {
        String s = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (s == null) return false;
        for (String x : s.split(":"))
            if (x.equals(getPackageName() + "/" + GuardService.class.getName())
                    || x.equals(getPackageName() + "/.GuardService")) return true;
        return false;
    }

    private void loadApps() {
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                PackageManager pm = app.getPackageManager();
                // 这些不允许拦截，免得把自己锁在外面
                Set<String> skip = new HashSet<>(Arrays.asList(app.getPackageName(), Rules.WECHAT,
                        "com.android.settings", "com.android.contacts", "com.android.dialer", "com.android.mms"));
                TelecomManager tm = (TelecomManager) app.getSystemService(TELECOM_SERVICE);
                if (tm != null) skip.add(tm.getDefaultDialerPackage());
                skip.add(Telephony.Sms.getDefaultSmsPackage(app));
                final List<App> out = new ArrayList<>();
                Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                for (ResolveInfo r : pm.queryIntentActivities(i, 0)) {
                    if (!skip.add(r.activityInfo.packageName)) continue;
                    App a = new App();
                    a.pkg = r.activityInfo.packageName;
                    a.name = String.valueOf(r.activityInfo.applicationInfo.loadLabel(pm));
                    out.add(a);
                }
                final Collator zh = Collator.getInstance(Locale.CHINA);
                Collections.sort(out, new Comparator<App>() {
                    @Override public int compare(App x, App y) { return zh.compare(x.name, y.name); }
                });
                h.post(new Runnable() {
                    @Override public void run() {
                        apps = out;
                        loaded = true;
                        if (!isFinishing()) build();
                    }
                });
            }
        }).start();
    }

    private void open(Intent i) {
        try { startActivity(i); }
        catch (ActivityNotFoundException e) { Toast.makeText(this, "打不开，请手动进入系统设置", Toast.LENGTH_LONG).show(); }
    }

    // ---------- 小工具 ----------

    private static String mmss(long ms) {
        long s = Math.max(0, (ms + 999) / 1000);
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        GradientDrawable g = new GradientDrawable();
        g.setColor(getColor(R.color.card));
        g.setCornerRadius(dp(16));
        c.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(12);
        root.addView(c, lp);
        return c;
    }

    private TextView text(ViewGroup p, String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(getColor(color));
        t.setLineSpacing(0, 1.15f);
        t.setPadding(0, 0, 0, dp(6));
        p.addView(t);
        return t;
    }

    private Button button(ViewGroup p, String s, boolean primary, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setGravity(Gravity.CENTER);
        b.setOnClickListener(l);
        b.setTextColor(getColor(primary ? R.color.onAccent : R.color.accent));
        b.setBackgroundTintList(ColorStateList.valueOf(getColor(primary ? R.color.accent : R.color.bg)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(54));
        p.addView(b, lp);
        return b;
    }
}
