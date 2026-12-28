package app.zaowan.guard;

import java.util.Set;

/** 记住当前在哪个应用、是否停在视频号里。 */
public final class Tracker {
    public static final int NONE = 0, APP = 1, WECHAT_VIDEO = 2;

    private String pkg = "";
    private boolean inWeChatVideo;

    public String pkg() { return pkg; }

    public void onWindow(String p, String cls) {
        pkg = p;
        if (Rules.WECHAT.equals(p)) {
            if (Rules.isWeChatVideo(cls)) inWeChatVideo = true;
            else if (Rules.isWeChatPage(cls)) inWeChatVideo = false;
        }
    }

    /** 某个应用正在被滑动：分屏、小窗和侧边栏返回时靠它发现。 */
    public void onScroll(String p) { pkg = p; }

    /** 已经执行过退出：忘掉前台应用，等新的事件再判断，避免在桌面上反复误触发。 */
    public void left() { pkg = ""; }

    public int check(Set<String> blocked, boolean blockWeChatVideo) {
        if (Rules.WECHAT.equals(pkg)) return inWeChatVideo && blockWeChatVideo ? WECHAT_VIDEO : NONE;
        return blocked.contains(pkg) ? APP : NONE;
    }
}
