#!/bin/sh
# 在模拟的安卓环境里跑一遍界面和服务。先运行根目录的 build.sh，并安装 libjavassist-java。
set -e
cd "$(dirname "$0")"
J=/usr/lib/android-sdk/platforms/android-23/android.jar; A=/usr/share/java/javassist.jar
O=../../out/sim; APP=../../out/cls
rm -rf $O; mkdir -p $O/cls $O/mock
javac -nowarn -encoding UTF-8 -cp $J:$APP -d $O/cls app/zaowan/guard/Sim.java
javac -encoding UTF-8 -cp $A -d $O/cls MockJar.java
java -cp $O/cls:$A:$APP MockJar $J $O/cls:$APP $O/mock
java -Dstdout.encoding=UTF-8 -Djava.awt.headless=true -XX:+UnlockDiagnosticVMOptions -XX:-BytecodeVerificationRemote -cp $O/mock:$O/cls:$APP:$J app.zaowan.guard.Sim
