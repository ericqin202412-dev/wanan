package app.zaowan.guard;

/** 不依赖安卓系统的判断逻辑，可以在电脑上直接测试。 */
public final class Rules {
    public static final String WECHAT = "com.tencent.mm";
    public static final long WAIT_MS = 10 * 60_000L;
    public static final long OPEN_MS = 15 * 60_000L;

    private Rules() {}

    /** 向下取整的除法和取余。 */
    public static long div(long a, long b) { return (a - mod(a, b)) / b; }
    public static long mod(long a, long b) { return (a % b + b) % b; }
    public static int mod(int a, int b) { return (a % b + b) % b; }

    /** 时间用“当天第几分钟”表示；起止相同视为不拦截；支持跨零点。 */
    public static boolean inWindow(int now, int start, int end) {
        if (start == end) return false;
        return start < end ? (now >= start && now < end) : (now >= start || now < end);
    }

    /** 视频号（含转发到聊天里的视频号视频、直播）以及看一看里的视频页。 */
    public static boolean isWeChatVideo(String cls) {
        if (cls == null) return false;
        return cls.startsWith("com.tencent.mm.plugin.finder.")
                || cls.startsWith("com.tencent.mm.plugin.topstory.ui.video.");
    }

    /** 是微信的一个完整页面，而不是弹窗、菜单之类。 */
    public static boolean isWeChatPage(String cls) {
        return cls != null && cls.startsWith("com.tencent.mm.")
                && (cls.endsWith("UI") || cls.endsWith("Activity"));
    }

    /** 系统里已开启的无障碍服务用冒号隔开，每项是“包名/类名”。 */
    public static boolean hasService(String list, String pkg) {
        return list != null && (":" + list).contains(":" + pkg + "/");
    }
    public static String withoutService(String list, String pkg) {
        StringBuilder b = new StringBuilder();
        if (list != null) for (String x : list.split(":"))
            if (x.length() > 0 && !x.startsWith(pkg + "/")) b.append(b.length() == 0 ? "" : ":").append(x);
        return b.toString();
    }

    /** 安卓 ApplicationExitInfo 的原因编号。 */
    public static String exitReason(int r) {
        switch (r) {
            case 1: return "自己退出";
            case 2: return "被系统强行结束";
            case 3: return "内存不够被清理";
            case 4: case 5: return "程序出错";
            case 6: return "没有响应";
            case 9: return "耗电或占用过多被清理";
            case 10: return "被划掉或强行停止";
            case 14: return "被系统冻结";
            case 16: return "更新了版本";
            default: return "原因 " + r;
        }
    }

    /** 紧急放行：申请后先等 10 分钟，再开放 15 分钟。 */
    public static boolean released(long now, long requestedAt) {
        long d = now - requestedAt;
        return requestedAt > 0 && d >= WAIT_MS && d < WAIT_MS + OPEN_MS;
    }

    public static boolean waiting(long now, long requestedAt) {
        long d = now - requestedAt;
        return requestedAt > 0 && d >= 0 && d < WAIT_MS;
    }

    public static String hhmm(int m) {
        return m / 60 + ":" + (m % 60 < 10 ? "0" : "") + m % 60;
    }
}
