import app.zaowan.guard.*;
import java.util.*;
public class RulesTest {
    static int n;
    static void ok(boolean b, String m) { n++; if (!b) throw new AssertionError(m); }
    static void days() {
        ok(Days.weekday(0) == 3, "1970-01-01 Thu");
        long D = 20000, mid = D * 1440;   // 某天零点
        int wd = Days.weekday((int) D);
        Days.Period p = new Days.Period(14 * 60, 16 * 60, 1 << wd);
        ok(p.active(mid + 840) && !p.active(mid + 960) && !p.active(mid + 1440 + 840), "period day");
        Days.Period x = new Days.Period(23 * 60, 60, 1 << wd);
        ok(x.active(mid + 1380) && x.active(mid + 1440 + 59) && !x.active(mid + 30) && !x.active(mid + 1440 + 60), "cross");
        List<Days.Period> l = Days.parse("840,960,127;1380,60,3;");
        ok(l.size() == 2 && Days.format(l).equals("840,960,127;1380,60,3;") && Days.parse("").isEmpty(), "parse");
        l = Days.parse("0,600,127;600,720,127;");
        ok(Days.activeUntil(mid + 5, l) == mid + 720 && Days.nextStart(mid + 800, l) == mid + 1440, "merge");
        ok(Days.nextStart(mid, Days.parse("60,60,127;")) == -1, "never");
        ok(Days.fixedDay(mid + 1420, 1410, 600) == D + 1 && Days.fixedDay(mid + 5, 1410, 600) == D && Days.fixedDay(mid + 5, 0, 600) == D, "fixed day");
        ok(Days.broke((int) D, 0, 600, mid + 590, mid + 700) && !Days.broke((int) D, 0, 600, mid + 599, mid + 700), "grace");
        ok(Days.broke((int) D, 1410, 600, mid - 20, mid - 10) && !Days.broke((int) D, 0, 600, mid + 601, mid + 1400), "broke cross");
        ok(Days.checkInDay(mid + 1410 - 120, 1410) == D && Days.checkInDay(mid + 1425, 1410) == D && Days.checkInDay(mid + 1426, 1410) == Days.NO_DAY, "sleep");
        ok(Days.checkInDay(mid + 1400, 10) == D + 1 && Days.checkInDay(mid + 5, 1435) == D - 1, "around midnight");
        ok(Days.remindDay(mid + 1394, 1410, 0) == Days.NO_DAY && Days.remindDay(mid + 1395, 1410, 0) == D, "remind sleep");
        ok(Days.remindDay(mid + 330, 450, 1) == D, "remind wake");
        ok(Days.nextGoal(0) == 3 && Days.nextGoal(3) == 7 && Days.nextGoal(100) == 0, "goals");
    }
    static void services() {
        String me = "app.zaowan.guard", x = me + "/app.zaowan.guard.GuardService", o = "com.a/.S", p = "my.app.zaowan.guard/.S";
        ok(Rules.hasService(x, me) && Rules.hasService(o + ":" + x, me) && !Rules.hasService(p, me)
                && !Rules.hasService(null, me) && !Rules.hasService("", me), "has service");
        ok(Rules.withoutService(o + ":" + x + ":" + p, me).equals(o + ":" + p) && Rules.withoutService(x, me).isEmpty()
                && Rules.withoutService(null, me).isEmpty(), "without service");
    }
    public static void main(String[] a) {
        services();
        for (int m = 0; m < 1440; m++) {
            ok(Rules.inWindow(m, 0, 600) == (m < 600), "0-10 @" + m);
            ok(Rules.inWindow(m, 1410, 600) == (m >= 1410 || m < 600), "23:30-10 @" + m);
            ok(!Rules.inWindow(m, 60, 60), "empty");
        }
        long t = 1_000_000_000L;
        ok(!Rules.released(t, 0) && !Rules.waiting(t, 0), "no request");
        ok(Rules.waiting(t + 599_999, t) && !Rules.released(t + 599_999, t), "wait");
        ok(Rules.released(t + 600_000, t) && !Rules.waiting(t + 600_000, t), "open");
        ok(Rules.released(t + 1_499_999, t) && !Rules.released(t + 1_500_000, t), "close");
        ok(!Rules.released(t - 5, t) && !Rules.waiting(t - 5, t), "clock back");
        ok(Rules.hhmm(0).equals("0:00") && Rules.hhmm(605).equals("10:05"), "fmt");
        Set<String> bl = new HashSet<>(Arrays.asList("dy"));
        Tracker k = new Tracker();
        String W = Rules.WECHAT, L = "com.tencent.mm.ui.LauncherUI", F = "com.tencent.mm.plugin.finder.ui.FinderHomeAffinityUI";
        ok(k.check(bl, true) == 0, "init");
        k.onWindow(W, L); ok(k.check(bl, true) == 0, "chat ok");
        k.onScroll(W); ok(k.check(bl, true) == 0, "chat scroll ok");
        k.onWindow(W, F); ok(k.check(bl, true) == 2 && k.check(bl, false) == 0, "finder");
        k.onWindow(W, "android.widget.FrameLayout"); ok(k.check(bl, true) == 2, "popup in finder");
        k.onWindow("launcher", "x"); ok(k.check(bl, true) == 0, "home");
        k.onScroll(W); ok(k.check(bl, true) == 2, "back to finder via sidebar");
        k.onWindow(W, L); k.onScroll(W); ok(k.check(bl, true) == 0, "left finder");
        k.onWindow("dy", "Main"); ok(k.check(bl, true) == 1, "douyin");
        k.onWindow("maps", "M"); ok(k.check(bl, true) == 0, "other");
        k.onScroll("dy"); ok(k.check(bl, true) == 1, "douyin floating");
        k.left(); ok(k.check(bl, true) == 0, "no repeat on home screen");
        k.onWindow("dy", "Main"); ok(k.check(bl, true) == 1, "reopen");
        k.onWindow(W, F); k.left(); ok(k.check(bl, true) == 0, "after back");
        k.onScroll(W); ok(k.check(bl, true) == 2, "still in finder");
        k.onWindow(W, L); ok(k.check(bl, true) == 0, "back in chats");
        days();
        System.out.println(n + " checks passed");
    }
}
