import app.zaowan.guard.*;
import java.util.*;
public class RulesTest {
    static int n;
    static void ok(boolean b, String m) { n++; if (!b) throw new AssertionError(m); }
    public static void main(String[] a) {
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
        System.out.println(n + " checks passed");
    }
}
