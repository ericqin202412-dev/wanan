[中文](README.md) | **English**

# 晚安 (Good Night)

An Android app that blocks short videos during the hours you choose, to help you sleep early and get up early. The app's interface is in Chinese.

## Features

- **Fixed hours**: 0:00–10:00 every day by default. Opening Douyin, Kuaishou, Bilibili and similar apps sends you back to the home screen, and opening WeChat Channels takes you straight back out. WeChat chats keep working. Once the period starts, settings can't be loosened.
- **Extra periods**: add more periods and pick the days of the week.
- **Emergency pass**: request one, wait 10 minutes, then watch for 15 minutes.
- **Daily check-ins**: early to bed at 23:30 and up at 7:30 by default. You can add one more.
- **Calendar**:
  - Gold moon: you kept to the fixed hours.
  - Outlined moon: a day made up later (one per week).
  - Grey moon: you used the emergency pass.
  - Short dash: blocking was switched off for part of the period.
  - Stars: that day's check-ins.
- **Rewards and encouragement**: write your own rewards for 3, 7, 21, 50 and 100 days, and edit the messages shown when an app is blocked.

- **Stays running**: shows an ongoing notification, and alerts you if the system stops it. It can also be set up to recover by itself.

The app has no internet permission. It only asks for notifications, background running and a check at startup. It uses an accessibility service to see which app and screen is open, and doesn't read the text on screen. All records stay on the phone.

## Install

Download the newest file in the `apk` folder (currently `晚安-1.4.apk`) and open it on your phone. Then tap “去开启” (Turn on) in the app and enable its accessibility service.

It needs Android 8.0 or later, or a HarmonyOS 4.x phone that can install APKs. It can't be installed on HarmonyOS 5 or later.

## Keep it running

On the 今天 (Today) page, finish the four steps in the “让它不容易被关掉” card: allow background running, allow notifications, turn on auto-launch, then lock the app in the recent apps screen. After that the app hides itself from recents, because swiping it away also stops the blocking.

**Automatic recovery (optional, needs a computer once).** If the phone still stops it, turn on USB debugging (on OPPO, also “禁止权限监控”, Disable permission monitoring), connect the phone, and run this with Google's [platform-tools](https://developer.android.com/tools/releases/platform-tools):

```
adb shell pm grant app.zaowan.guard android.permission.WRITE_SECURE_SETTINGS
```

Then turn both options off again. The permission can change some system settings; the app only uses it to switch its own accessibility service back on after the system stops it, never after you turn it off yourself. The code is in `KeepAlive.java`. To undo, use `revoke` instead of `grant`.

## Build it yourself

On Ubuntu 24.04:

```bash
sudo apt install aapt apksigner zipalign dalvik-exchange libandroid-23-java default-jdk
./build.sh
```

The APK is written to `out/zaowan.apk`. The build runs the tests in `test/` first.

The signing key, `sign.jks`, isn't in this repository. To install over an existing copy of the app, put the original `sign.jks` in the project root. Without it, the script creates a new key, and you have to uninstall the old version first, which erases its records.

## Known issues

- A WeChat update may stop the app from recognising Channels. “识别记录” (Recognition log) in the app lists recent WeChat screen names, and the matching rules are in `Rules.java`.
- Some phones close background apps. Allow the app to start automatically and run in the background.

## Terms of use

You may download and use the app for free, and pass it on unmodified. **Modifying it, publishing a modified version or using it commercially needs the author's permission first**: please [open an issue](https://github.com/ericqin202412-dev/wanan/issues) saying what you want to change and how you'll use it. To help improve the app, you can submit a pull request directly. See [LICENSE](LICENSE) for the full terms.

## More

- [Changelog](CHANGELOG.md) (in Chinese). Older APKs are in the `apk` folder.
- [Development notes](CLAUDE.md) (in Chinese): design decisions, code structure and release steps

![Sample calendar](docs/calendar.png)
