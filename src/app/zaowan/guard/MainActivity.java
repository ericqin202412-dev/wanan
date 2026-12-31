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
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.provider.Telephony;
import android.telecom.TelecomManager;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

public class MainActivity extends Activity {
    private static final class App { String pkg, name; }

    private Store store;
    private final Handler h = new Handler(Looper.getMainLooper());
    private List<App> apps = new ArrayList<>();
    private boolean loaded;
    private LinearLayout root, tabs;
    private ScrollView scroll;
    private int tab, monthShift, notRunning;
    private TextView status, detail, releaseText;
    private Button enable, release;
    private boolean lastWindow;
    private String lastKey = "";

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            // 刚打开时服务可能还在启动，持续 10 秒没运行才算被停
            notRunning = GuardService.running ? 0 : notRunning + 1;
            if (notRunning == 3 && KeepAlive.enabled(MainActivity.this) && KeepAlive.canHeal(MainActivity.this))
                KeepAlive.heal(getApplicationContext());
            if (notRunning == 10) store.off(false);
            store.noteRelease();
            store.settle();
            if (store.inWindow() != lastWindow || !key().equals(lastKey)) build(); else update();
            h.postDelayed(this, 1_000);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        KeepAlive.catchCrash(this);
        store = new Store(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        scroll = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(24));
        scroll.addView(root);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        tabs = new LinearLayout(this);
        tabs.setPadding(dp(8), dp(4), dp(8), dp(4));
        tabs.setBackgroundColor(getColor(R.color.card));
        page.addView(tabs, new LinearLayout.LayoutParams(-1, -2));
        setContentView(page);
    }

    /** 打卡状态或日期变了就重画。 */
    private String key() {
        StringBuilder b = new StringBuilder();
        long now = Store.localNow();
        for (int i = 0; i < Store.HABITS; i++) {
            int d = Days.checkInDay(now, store.habitTime(i));
            b.append(d).append(d != Days.NO_DAY && store.checked(d, i)).append(' ');
        }
        b.append(KeepAlive.unrestricted(this)).append(KeepAlive.canNotify(this)).append(store.flag("vendor")).append(store.flag("lock")).append(' ');
        return b.append(Days.day(now)).append(' ').append(store.total()).toString();
    }

    @Override protected void onResume() {
        super.onResume();
        KeepAlive.schedule(getApplicationContext());
        KeepAlive.hide(this, store.flag("lock"));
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
        final int y = scroll.getScrollY();
        root.removeAllViews();
        tabs.removeAllViews();
        lastWindow = store.inWindow();
        lastKey = key();
        status = null;
        release = null;
        String[] names = {"今天", "日历", "设置"};
        for (int i = 0; i < 3; i++) {
            final int n = i;
            Button b = new Button(this);
            b.setText(names[i]);
            b.setTextSize(16);
            b.setTextColor(getColor(i == tab ? R.color.onAccent : R.color.sub));
            b.setBackgroundTintList(ColorStateList.valueOf(getColor(i == tab ? R.color.accent : R.color.card)));
            b.setStateListAnimator(null);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { tab = n; monthShift = 0; build(); scroll.scrollTo(0, 0); }
            });
            tabs.addView(b, new LinearLayout.LayoutParams(0, dp(52), 1));
        }
        if (tab == 0) today(); else if (tab == 1) calendar(); else settings();
        scroll.post(new Runnable() {
            @Override public void run() { scroll.scrollTo(0, y); }
        });
    }

    private void today() {
        LinearLayout c = card();
        status = text(c, "", 26, R.color.text);
        detail = text(c, "", 15, R.color.sub);
        enable = button(c, "去开启", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (KeepAlive.canHeal(MainActivity.this)) KeepAlive.heal(getApplicationContext());
                else open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
        });

        if (!KeepAlive.unrestricted(this) || !KeepAlive.canNotify(this) || !store.flag("vendor") || !store.flag("lock")) {
            c = card();
            text(c, "让它不容易被关掉", 18, R.color.text);
            text(c, "手机省电时会停掉后台应用。把下面的都设好，就不用每天重新打开了。", 15, R.color.sub);
            steps(c, false);
        }

        c = card();
        final int total = store.total(), due = store.unclaimed(), next = Days.nextGoal(total);
        text(c, "已守住 " + total + " 天", 22, R.color.text);
        if (due > 0) {
            String r = store.reward(due);
            text(c, "满 " + due + " 天了，" + (r.isEmpty() ? "给自己一个奖励吧。" : "说好的奖励：" + r), 16, R.color.text);
            button(c, "已经兑现", true, new View.OnClickListener() {
                @Override public void onClick(View v) { store.claim(due); build(); }
            });
        } else if (next > 0) {
            String r = store.reward(next);
            text(c, "再守 " + (next - total) + " 天就满 " + next + " 天" + (r.isEmpty() ? "" : "，奖励：" + r), 15, R.color.sub);
            if (r.isEmpty()) button(c, "写下 " + next + " 天的奖励", false, new View.OnClickListener() {
                @Override public void onClick(View v) { editReward(next); }
            });
        } else {
            text(c, "所有目标都达成了。", 15, R.color.sub);
        }

        boolean any = false;
        for (int i = 0; i < Store.HABITS; i++) any |= store.habitOn(i);
        if (any) {
            c = card();
            text(c, "每日打卡", 18, R.color.text);
            for (int i = 0; i < Store.HABITS; i++) if (store.habitOn(i)) habitRow(c, i);
        }

        if (lastWindow) {
            c = card();
            text(c, "紧急放行", 18, R.color.text);
            releaseText = text(c, "", 15, R.color.sub);
            release = button(c, "", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    long now = System.currentTimeMillis();
                    boolean busy = Rules.waiting(now, store.releaseAt()) || Rules.released(now, store.releaseAt());
                    store.noteRelease();
                    store.releaseAt(busy ? 0 : now);
                    update();
                }
            });
        }
        update();
    }

    /** 防止被系统关掉的几步。all 为 false 时只列没设好的。 */
    private void steps(LinearLayout c, boolean all) {
        boolean battery = KeepAlive.unrestricted(this), notify = KeepAlive.canNotify(this), vendor = store.flag("vendor");
        if (all || !battery) button(c, "允许后台运行" + (battery ? "　已设好" : ""), !battery, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (KeepAlive.unrestricted(MainActivity.this)) { appInfo(); return; }
                open(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.fromParts("package", getPackageName(), null)));
            }
        });
        if (all || !notify) button(c, "允许显示通知" + (notify ? "　已设好" : ""), !notify, new View.OnClickListener() {
            @Override public void onClick(View v) {
                // 安卓 13 起要先弹窗询问；问过一次以后系统可能不再弹，直接去设置页
                if (Build.VERSION.SDK_INT >= 33 && !store.flag("asked")) {
                    store.flag("asked", true);
                    requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
                } else {
                    open(new Intent("android.settings.APP_NOTIFICATION_SETTINGS")
                            .putExtra("android.provider.extra.APP_PACKAGE", getPackageName()));
                }
            }
        });
        if (all || !vendor) button(c, "允许自启动" + (vendor ? "　已设好" : ""), !vendor, new View.OnClickListener() {
            @Override public void onClick(View v) { keepAlive(); }
        });
        boolean lock = store.flag("lock");
        if (all || !lock) button(c, "锁定后台" + (lock ? "　已设好" : ""), !lock, new View.OnClickListener() {
            @Override public void onClick(View v) { lockTask(); }
        });
    }

    /** 先锁定再隐藏：隐藏后多任务里没有卡片，就锁不了了。 */
    private void lockTask() {
        KeepAlive.hide(this, false);
        new AlertDialog.Builder(this).setTitle("锁定后台")
                .setMessage("在多任务界面把“晚安”划掉，守护也会一起停掉。锁定后就不容易误关。\n\n"
                        + "1. 先点“去锁定”关掉这个窗口。\n2. 打开多任务界面，点“晚安”卡片上的“•••”，选“锁定”。\n"
                        + "3. 回到这里再点一次“锁定后台”，选“已经锁定”。\n\n"
                        + "之后“晚安”会从多任务里隐藏，免得顺手划掉。要打开它，点桌面图标就行。")
                .setNegativeButton("去锁定", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { store.flag("lock", false); build(); }
                })
                .setPositiveButton("已经锁定", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        store.flag("lock", true);
                        KeepAlive.hide(MainActivity.this, true);
                        build();
                    }
                }).show();
    }

    private void appInfo() {
        open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
    }

    private void habitRow(LinearLayout c, final int i) {
        final int t = store.habitTime(i);
        final int d = Days.checkInDay(Store.localNow(), t);
        text(c, store.habit(i) + "　" + Rules.hhmm(t), 16, R.color.text);
        if (d == Days.NO_DAY) {
            text(c, "打卡时间 " + Rules.hhmm(Rules.mod(t - Days.OPEN_BEFORE, 1440)) + "–"
                    + Rules.hhmm((t + Days.OPEN_AFTER) % 1440), 15, R.color.sub);
        } else if (store.checked(d, i)) {
            text(c, "已打卡", 15, R.color.accent);
        } else {
            button(c, "打卡", true, new View.OnClickListener() {
                @Override public void onClick(View v) { store.check(d, i); build(); }
            });
        }
    }

    private void calendar() {
        Calendar m = Calendar.getInstance();
        m.set(Calendar.DAY_OF_MONTH, 1);
        m.set(Calendar.HOUR_OF_DAY, 12);
        m.add(Calendar.MONTH, monthShift);
        int first = Days.day(Store.local(m.getTimeInMillis()));
        LinearLayout c = card();
        text(c, m.get(Calendar.YEAR) + " 年 " + (m.get(Calendar.MONTH) + 1) + " 月", 20, R.color.text);
        MonthView v = new MonthView(this);
        v.show(store, first, m.getActualMaximum(Calendar.DAY_OF_MONTH), Days.day(Store.localNow()));
        c.addView(v, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout row = new LinearLayout(this);
        c.addView(row, new LinearLayout.LayoutParams(-1, -2));
        half(row, "上个月", new View.OnClickListener() {
            @Override public void onClick(View x) { monthShift--; build(); }
        });
        half(row, monthShift < 0 ? "下个月" : "已是本月", new View.OnClickListener() {
            @Override public void onClick(View x) { if (monthShift < 0) { monthShift++; build(); } }
        });

        c = card();
        text(c, "金月亮：守住了\n空心月亮：补签\n灰月亮：用过紧急放行\n短横线：守护被关掉过\n星星：当天打的卡", 15, R.color.sub);
        text(c, "被拦下后退出来，照样算守住。断一天，累计天数也不清零。", 15, R.color.sub);

        c = card();
        text(c, "补签", 18, R.color.text);
        final int d = store.canMakeUp();
        text(c, "每周一次，补最近 7 天里没守住或用过放行的一天。", 15, R.color.sub);
        if (d == Days.NO_DAY) text(c, "现在没有需要补的，或本周已经用过。", 15, R.color.sub);
        else button(c, "补签 " + date(d), true, new View.OnClickListener() {
            @Override public void onClick(View x) { store.makeUp(d); build(); }
        });
    }

    private static String date(int d) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.setTimeInMillis(d * 86_400_000L);
        return (c.get(Calendar.MONTH) + 1) + " 月 " + c.get(Calendar.DAY_OF_MONTH) + " 日";
    }

    private void settings() {
        LinearLayout c = card();
        text(c, "固定时段（每天）", 18, R.color.text);
        button(c, "开始　" + Rules.hhmm(store.start()), false, new View.OnClickListener() {
            @Override public void onClick(View v) { pick(true); }
        });
        button(c, "结束　" + Rules.hhmm(store.end()), false, new View.OnClickListener() {
            @Override public void onClick(View v) { pick(false); }
        });

        c = card();
        text(c, "自选时段", 18, R.color.text);
        final List<Days.Period> ps = store.custom();
        if (ps.isEmpty()) text(c, "比如下午专心工作的两小时。", 15, R.color.sub);
        for (int i = 0; i < ps.size(); i++) {
            final int n = i;
            Days.Period p = ps.get(i);
            button(c, Rules.hhmm(p.start) + "–" + Rules.hhmm(p.end) + "　" + week(p.mask), false, new View.OnClickListener() {
                @Override public void onClick(View v) { deletePeriod(n); }
            });
        }
        button(c, "添加时段", false, new View.OnClickListener() {
            @Override public void onClick(View v) { addPeriod(); }
        });

        c = card();
        text(c, "每日打卡", 18, R.color.text);
        for (int i = 0; i < Store.HABITS; i++) {
            final int n = i;
            if (i == 2 && store.habit(2).isEmpty()) {
                button(c, "添加一项", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { nameHabit(); }
                });
                continue;
            }
            Switch sw = plainSwitch(c, store.habit(i), store.habitOn(i));
            sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(CompoundButton b, boolean on) { store.habitOn(n, on); }
            });
            button(c, "时间　" + Rules.hhmm(store.habitTime(i)), false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    time(store.habitTime(n), store.habit(n) + "时间", new Pick() {
                        @Override public void set(int t) { store.habitTime(n, t); build(); }
                    });
                }
            });
            if (i == 2) button(c, "改名字", false, new View.OnClickListener() {
                @Override public void onClick(View v) { nameHabit(); }
            });
        }

        c = card();
        text(c, "激励语", 18, R.color.text);
        for (int i = 0; i < Store.GROUPS.length; i++) {
            final int g = i;
            button(c, Store.GROUPS[i] + "（" + store.words(i).split("\\s*\n\\s*").length + " 句）", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    edit(Store.GROUPS[g] + "：每行一句，清空则恢复默认", store.words(g), true, new Text() {
                        @Override public void set(String s) { store.words(g, s); build(); }
                    });
                }
            });
        }

        c = card();
        text(c, "奖励", 18, R.color.text);
        for (final int g : Days.GOALS) {
            String r = store.reward(g);
            button(c, g + " 天　" + (r.isEmpty() ? "还没写" : r), false, new View.OnClickListener() {
                @Override public void onClick(View v) { editReward(g); }
            });
        }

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

        c = card();
        text(c, "防止被系统关掉", 18, R.color.text);
        steps(c, true);
        text(c, KeepAlive.canHeal(this) ? "自动恢复：已开启。万一被停掉，会自己重新打开。"
                : "自动恢复：未开启。需要连一次电脑，步骤见 GitHub 说明。", 15, R.color.sub);

        c = card();
        text(c, "没拦住怎么办", 18, R.color.text);
        text(c, "先把上面“防止被系统关掉”的几步设好。如果只是视频号拦不住，多半是微信改了页面，打开一次视频号，再把运行记录截图发给 Claude。如果又被停掉了，也把运行记录截图发来，里面有系统记下的原因。",
                15, R.color.sub);
        button(c, "运行记录", false, new View.OnClickListener() {
            @Override public void onClick(View v) { showLog(); }
        });
        text(c, "版本 " + version(), 15, R.color.sub);
    }

    private interface Pick { void set(int minute); }
    private interface Text { void set(String s); }

    private void time(int m, String title, final Pick p) {
        TimePickerDialog d = new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            @Override public void onTimeSet(TimePicker v, int hour, int min) { p.set(hour * 60 + min); }
        }, m / 60, m % 60, true);
        d.setTitle(title);
        d.show();
    }

    private void edit(String title, String value, boolean multi, final Text t) {
        final EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | (multi ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
        e.setText(value);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(e, new LinearLayout.LayoutParams(-1, -2));
        new AlertDialog.Builder(this).setTitle(title).setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { t.set(e.getText().toString().trim()); }
                }).show();
    }

    private void editReward(final int g) {
        edit("守住 " + g + " 天，奖励自己什么？", store.reward(g), false, new Text() {
            @Override public void set(String s) { store.reward(g, s); build(); }
        });
    }

    private void nameHabit() {
        edit("想坚持的事，比如看书", store.habit(2), false, new Text() {
            @Override public void set(String s) { store.habit(2, s); store.habitOn(2, !s.isEmpty()); build(); }
        });
    }

    private static final String[] WEEK = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};

    private static String week(int mask) {
        if (mask == 127) return "每天";
        if (mask == 31) return "工作日";
        if (mask == 96) return "周末";
        StringBuilder b = new StringBuilder("周");
        for (int i = 0; i < 7; i++) if ((mask >> i & 1) == 1) b.append(WEEK[i].charAt(1));
        return b.toString();
    }

    private void addPeriod() {
        time(14 * 60, "几点开始", new Pick() {
            @Override public void set(final int s) {
                time((s + 120) % 1440, "几点结束", new Pick() {
                    @Override public void set(final int e) {
                        if (s == e) {
                            Toast.makeText(MainActivity.this, "开始和结束不能相同", Toast.LENGTH_LONG).show();
                            return;
                        }
                        final boolean[] on = {true, true, true, true, true, true, true};
                        new AlertDialog.Builder(MainActivity.this).setTitle("哪几天（开始后不能删）")
                                .setMultiChoiceItems(WEEK, on, new DialogInterface.OnMultiChoiceClickListener() {
                                    @Override public void onClick(DialogInterface d, int i, boolean v) { on[i] = v; }
                                })
                                .setNegativeButton("取消", null)
                                .setPositiveButton("添加", new DialogInterface.OnClickListener() {
                                    @Override public void onClick(DialogInterface d, int w) {
                                        int mask = 0;
                                        for (int i = 0; i < 7; i++) if (on[i]) mask |= 1 << i;
                                        if (mask == 0) return;
                                        List<Days.Period> l = store.custom();
                                        l.add(new Days.Period(s, e, mask));
                                        store.custom(l);
                                        build();
                                    }
                                }).show();
                    }
                });
            }
        });
    }

    private void deletePeriod(final int n) {
        if (store.inWindow()) { locked(); return; }
        new AlertDialog.Builder(this).setTitle("删除这个时段？")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (store.inWindow()) { locked(); return; }
                        List<Days.Period> l = store.custom();
                        if (n < l.size()) l.remove(n);
                        store.custom(l);
                        build();
                    }
                }).show();
    }

    private void half(LinearLayout row, String s, View.OnClickListener l) {
        Button b = button(row, s, false, l);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, dp(54), 1));
    }

    private void update() {
        if (status == null) return;
        boolean on = KeepAlive.enabled(this);
        long now = System.currentTimeMillis();
        long at = store.releaseAt();
        enable.setVisibility(on && GuardService.running ? View.GONE : View.VISIBLE);
        status.setTextColor(getColor(on && GuardService.running ? R.color.text : R.color.warn));
        if (!on) {
            status.setText("还没开启");
            detail.setText("在无障碍设置里找到“晚安”并打开（可能在“已下载的应用”或“已安装的服务”里）。");
            enable.setText("去开启");
        } else if (!GuardService.running) {
            status.setText("被系统停掉了");
            boolean auto = KeepAlive.canHeal(this);
            detail.setText(auto ? "正在自动恢复，几秒后还没好就点下面的按钮。" : "点下面的按钮，进“已下载的应用 → 晚安”，把开关关掉再打开。那里显示“无法运行”也是这样处理。");
            enable.setText(auto ? "立即恢复" : "去重新打开");
        } else if (store.blockingNow()) {
            status.setText("拦截中");
            detail.setText(store.until() + " 解除，微信聊天和电话照常用");
        } else if (store.inWindow()) {
            status.setText("临时放行中");
            detail.setText("还剩 " + mmss(at + Rules.WAIT_MS + Rules.OPEN_MS - now));
        } else {
            long next = Days.nextStart(Store.localNow(), store.all());
            status.setText(next < 0 ? "没有设置时段" : "现在可以看");
            detail.setText(next < 0 ? "去“设置”里选好时间才会拦截。" : Rules.hhmm(Days.minute(next)) + " 开始拦截");
        }
        if (release != null) {
            if (Rules.waiting(now, at)) {
                releaseText.setText("再等 " + mmss(at + Rules.WAIT_MS - now) + "，之后放行 15 分钟。");
                release.setText("算了，不看了");
            } else if (Rules.released(now, at)) {
                releaseText.setText("放行中，到时间自动恢复拦截。");
                release.setText("提前结束放行");
            } else {
                releaseText.setText("真有需要时，申请后等 10 分钟，可以看 15 分钟。固定时段里用了，当天是灰月亮。");
                release.setText("申请放行");
            }
        }
    }

    private interface Toggle { void set(boolean on); }

    /** 拦截时段内只能加强，不能放松。 */
    private void toggle(LinearLayout parent, String name, boolean on, final Toggle t) {
        Switch sw = plainSwitch(parent, name, on);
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
    }

    private Switch plainSwitch(LinearLayout parent, String name, boolean on) {
        Switch sw = new Switch(this);
        sw.setText(name);
        sw.setTextSize(16);
        sw.setTextColor(getColor(R.color.text));
        sw.setMinHeight(dp(52));
        sw.setChecked(on);
        parent.addView(sw, new LinearLayout.LayoutParams(-1, -2));
        return sw;
    }

    private void locked() {
        Toast.makeText(this, "拦截时段内不能放松设置，" + store.until() + " 以后再改", Toast.LENGTH_LONG).show();
    }

    private void pick(final boolean start) {
        if (store.inWindow()) { locked(); return; }
        time(start ? store.start() : store.end(), start ? "几点开始" : "几点结束", new Pick() {
            @Override public void set(int t) {
                if (store.inWindow()) { locked(); return; }
                store.settle();
                store.times(start ? t : store.start(), start ? store.end() : t);
                store.releaseAt(0);
                build();
            }
        });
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
        new AlertDialog.Builder(this).setTitle("允许自启动")
                .setMessage("OPPO：点“打开应用信息”，进“耗电管理”，把完全允许后台行为、允许自启动、允许关联启动都打开；有“管理闲置应用”的话关掉它。\n\n"
                        + "华为：打开“设置 → 应用和服务 → 应用启动管理”，关掉“晚安”的自动管理，三个开关全部打开。\n\n"
                        + "不要在应用信息页点“强行停止”。\n\n"
                        + "不同系统版本的菜单名称可能略有不同。")
                .setNegativeButton("都设好了", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { store.flag("vendor", true); build(); }
                })
                .setPositiveButton("打开应用信息", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { appInfo(); }
                }).show();
    }

    private String version() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (Exception e) { return "?"; }
    }

    private void showLog() {
        StringBuilder sb = new StringBuilder();
        for (String s : GuardService.LOG) sb.append(s).append('\n');
        String crash = store.crash();
        final String all = "版本 " + version() + " · 安卓 " + Build.VERSION.RELEASE + " · " + Build.MODEL + "\n\n"
                + "最近停止的原因：\n" + KeepAlive.exits(this)
                + (crash.isEmpty() ? "" : "\n出错记录：\n" + crash + "\n")
                + "\n页面记录（没有聊天内容）：\n" + (sb.length() == 0 ? "还没有。打开一次微信再回来看。" : sb.toString());
        new AlertDialog.Builder(this).setTitle("运行记录")
                .setMessage(all).setNegativeButton("关闭", null)
                .setPositiveButton("复制", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                                .setPrimaryClip(ClipData.newPlainText("log", all));
                    }
                }).show();
    }

    // ---------- 系统信息 ----------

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
