#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT_DIR"

log() {
  printf '\n[%s] %s\n' "$(date '+%H:%M:%S')" "$*"
}

die() {
  printf '错误: %s\n' "$*" >&2
  exit 1
}

find_java_home() {
  if [[ -n "${JAVA_HOME:-}" && -x "${JAVA_HOME}/bin/java" ]]; then
    echo "$JAVA_HOME"
    return 0
  fi

  local candidates=(
    "/Applications/Android Studio.app/Contents/jbr/Contents/Home"
    "/Applications/Android Studio Preview.app/Contents/jbr/Contents/Home"
    "/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"
    "/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home"
    "/usr/local/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"
    "/usr/local/opt/openjdk/libexec/openjdk.jdk/Contents/Home"
  )

  local candidate
  for candidate in "${candidates[@]}"; do
    if [[ -x "${candidate}/bin/java" ]]; then
      echo "$candidate"
      return 0
    fi
  done

  if command -v /usr/libexec/java_home >/dev/null 2>&1; then
    /usr/libexec/java_home 2>/dev/null && return 0
  fi

  return 1
}

find_android_sdk() {
  if [[ -n "${ANDROID_HOME:-}" && -d "$ANDROID_HOME" ]]; then
    echo "$ANDROID_HOME"
    return 0
  fi
  if [[ -n "${ANDROID_SDK_ROOT:-}" && -d "$ANDROID_SDK_ROOT" ]]; then
    echo "$ANDROID_SDK_ROOT"
    return 0
  fi
  if [[ -f "$ROOT_DIR/local.properties" ]]; then
    local sdk_dir
    sdk_dir="$(grep -E '^sdk\.dir=' "$ROOT_DIR/local.properties" | head -n1 | cut -d= -f2- | sed 's/\\:/:/g')"
    if [[ -n "$sdk_dir" && -d "$sdk_dir" ]]; then
      echo "$sdk_dir"
      return 0
    fi
  fi
  if [[ -d "$HOME/Library/Android/sdk" ]]; then
    echo "$HOME/Library/Android/sdk"
    return 0
  fi
  return 1
}

JAVA_HOME="$(find_java_home || true)"
[[ -n "$JAVA_HOME" ]] || die "未找到 Java，请安装 JDK 17 或 Android Studio。"
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"

ANDROID_SDK="$(find_android_sdk || true)"
[[ -n "$ANDROID_SDK" ]] || die "未找到 Android SDK，请配置 ANDROID_HOME 或 local.properties。"
export ANDROID_HOME="$ANDROID_SDK"
export ANDROID_SDK_ROOT="$ANDROID_SDK"

ADB="$ANDROID_SDK/platform-tools/adb"
[[ -x "$ADB" ]] || die "未找到 adb: $ADB"

GRADLEW="$ROOT_DIR/gradlew"
[[ -x "$GRADLEW" ]] || die "未找到 gradlew，请在项目根目录执行。"

log "Java: $("$JAVA_HOME/bin/java" -version 2>&1 | head -n1)"
log "Android SDK: $ANDROID_SDK"

log "检查已连接设备..."
DEVICE_COUNT="$("$ADB" devices | awk 'NR>1 && $2=="device" {count++} END {print count+0}')"
[[ "$DEVICE_COUNT" -gt 0 ]] || die "没有可用 Android 设备，请连接手机并开启 USB 调试。"

log "构建 injector (debug)..."
"$GRADLEW" :injector:assembleDebug

INJECTOR_APK_DIR="$ROOT_DIR/injector/build/outputs/apk/debug"
INJECTOR_APK="$(find "$INJECTOR_APK_DIR" -maxdepth 1 -type f -name '*.apk' | sort | tail -n1)"
[[ -n "$INJECTOR_APK" && -f "$INJECTOR_APK" ]] || die "injector APK 未生成: $INJECTOR_APK_DIR"

log "injector APK: $INJECTOR_APK"

log "构建并安装 app (debug)..."
"$GRADLEW" :app:installDebug

APP_APK_DIR="$ROOT_DIR/app/build/outputs/apk/debug"
APP_APK="$(find "$APP_APK_DIR" -maxdepth 1 -type f -name '*.apk' | sort | tail -n1)"
if [[ -n "$APP_APK" && -f "$APP_APK" ]]; then
  log "app APK: $APP_APK"
fi

log "安装完成。"
"$ADB" shell monkey -p com.jimo.app -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 || true
log "已尝试启动 com.jimo.app"
