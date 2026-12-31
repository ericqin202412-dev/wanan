# 开发笔记

写给以后接手更新的人或 Claude。请用中文交流，每次更新直接给出能安装的 APK。

## 产品决定（用户确认过的）
- 每天有固定时段，默认 0:00–10:00，开始后只能加强不能放松，过了时间才能改。
- 固定时段里**保留**紧急放行：等 10 分钟，看 15 分钟。
- 其他时间可以自由加自选时段。
- 目标是早睡早起；要有日历记录、奖励和激励语。
- 激励语共 8 句（`Store.java` 的 `WORDS`），用户还没最终确认语气。
- 只拦微信里的视频号，不影响聊天。
- 使用许可用自己写的说明（`LICENSE`），不用 MIT：修改、发布修改版和商用都要先经用户同意。放宽许可前先问用户。

## 设计决定（开发时定的）
- 被拦后退出来也算守住；用过放行的那天是灰月亮，不计入累计；断了不清零。
- 不申请联网权限；`canRetrieveWindowContent=false`，不读屏幕文字。1.3 起为了防止被系统关掉，申请了前台服务、通知、忽略电池优化、开机广播。`WRITE_SECURE_SETTINGS` 只有用户用电脑授权才生效，用来自动恢复。
- 自动恢复只处理“无障碍开关开着但服务没在运行”。用户自己关掉的不要恢复。
- `targetSdkVersion` 停在 33：34 起前台服务必须声明类型，而 Ubuntu 的 aapt 不认识 `specialUse`。
- 包名 `app.zaowan.guard` 不能改，否则无法覆盖安装。

## 代码结构
- `Rules.java`：时段、放行、微信页面识别。纯逻辑。
- `Days.java`：日历、打卡、自选时段的计算。纯逻辑。时间用“本地第几分钟”。
- `Tracker.java`：当前在哪个应用、是否在视频号里。
- `Store.java`：本地存储，默认拦截名单和激励语也在这里。
- `GuardService.java`：无障碍服务，执行退出、显示拦截页和提醒。
- `KeepAlive.java`、`WatchReceiver.java`：常驻通知、每 15 分钟检查一次、被停掉后的提醒和自动恢复。API 24/26 的方法用反射调用。
- `MainActivity.java`、`MonthView.java`：界面和月历。

## 限制
- 用 Ubuntu 自带的 API 23 `android.jar` 编译，不用 Gradle。只能调用 API 23 就有的方法，例如没有 `java.time` 和 `Math.floorMod`；不要用 lambda（旧版 dx 不支持）。
- 视频号靠页面类名前缀 `com.tencent.mm.plugin.finder.` 识别，微信改版可能失效。请用户在“设置 → 识别记录”截图，再改 `Rules.isWeChatVideo`。
- 鸿蒙 5 及以上不能装 APK。原生鸿蒙的 `MANAGE_SCREEN_TIME_GUARD` 权限只给企业开发者，所以没做鸿蒙版；这类手机建议用系统的“健康使用设备 → 停用时间”。
- 用户随时能关掉无障碍或卸载，系统层面拦不住，只能记录。

## 目标机型
ColorOS 16（安卓 16）和 HarmonyOS 4.2。用户在真机上装了 1.2，反馈每天都会被系统停掉（2026-12-30），1.3 针对这个问题。**1.3 还没有真机结果**，先问用户是否还会被停掉、拦截抖音和视频号是否有效。用户后来说华为手机是 HarmonyOS 6，装不了。

## 发布新版本
1. 把原来的 `sign.jks` 放到项目根目录。它**不在本仓库里**，保存在私有仓库 `ericqin202412-dev/wanan-key`，用户手里的“晚安 源代码.zip”中也有一份。没有它就不能覆盖安装，用户得卸载重装并丢失记录。不要把它提交到本仓库（公开的）。
2. 在 `AndroidManifest.xml` 里增加 `versionCode` 和 `versionName`。
3. 运行 `./build.sh`，再运行 `test/sim/run.sh`，应以 `ALL OK` 结束（模拟测试用的是当前时间，临近零点偶尔可能误报）。
4. 核对签名：`apksigner verify --print-certs out/zaowan.apk`，SHA-256 应为
   `cfad2e05e6741386a37e0bf01c17c3f54e2d35b87cdf5047f9cdeae9ee8fc117`。
5. 复制为 `apk/晚安-版本号.apk`，更新 `README.md` 和 `README.en.md` 里的版本号，更新 `CHANGELOG.md`（写上对应的提交号），提交并推送。
