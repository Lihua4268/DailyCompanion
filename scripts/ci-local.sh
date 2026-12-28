#!/usr/bin/env bash
# 本地一键 CI：单元测试 + Debug/Release 构建。
# 用法：./scripts/ci-local.sh   （Linux / macOS / Git Bash）
# 可通过环境变量 JAVA_HOME / ANDROID_HOME 指定 JDK 17 与 Android SDK 35。
set -euo pipefail

cd "$(dirname "$0")/.."

echo "==> [1/3] JVM 单元测试 (testDebugUnitTest)"
./gradlew testDebugUnitTest --console=plain --stacktrace

echo "==> [2/3] 构建 Debug APK (assembleDebug)"
./gradlew assembleDebug --console=plain --stacktrace

echo "==> [3/3] 构建 Release APK (assembleRelease, R8)"
./gradlew assembleRelease --console=plain --stacktrace

echo
echo "✅ 全部通过"
echo "APK 输出：app/build/outputs/apk/"
echo "测试报告：app/build/reports/tests/testDebugUnitTest/index.html"
