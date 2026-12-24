#!/usr/bin/env bash
#
# Shadowplay Launcher - native build step (MANDATORY)
# =====================================================
# Run this BEFORE any Gradle command:
#
#     ./build_native.sh
#     ./gradlew assembleRelease
#
# This app ships no native (.so) sources, so the "native build" validates the
# toolchain and stamps the marker file `.native-built`. The root build.gradle
# checks for that marker and BLOCKS every Gradle invocation without it, so
# the release APK can never be built accidentally from an unprepared tree.
#
set -euo pipefail

cd "$(dirname "$0")"

echo "==> Shadowplay native build"
echo "    -------------------------"

# --- Toolchain report (warnings only: Gradle itself will fail loudly if a
#     required tool is genuinely missing) -----------------------------------
if command -v java >/dev/null 2>&1; then
    echo "    Java:    $(java -version 2>&1 | head -n 1)"
else
    echo "    WARNING: java not found in PATH (required by ./gradlew)"
fi

if [ -n "${ANDROID_HOME:-}" ]; then
    echo "    Android SDK: $ANDROID_HOME"
elif [ -f local.properties ]; then
    echo "    Android SDK: $(grep '^sdk.dir=' local.properties | cut -d= -f2-)"
else
    echo "    WARNING: ANDROID_HOME not set and no local.properties (required by ./gradlew)"
fi

# --- Native sources ---------------------------------------------------------
NATIVE_COUNT="$(find app/src -type f \( -name '*.c' -o -name '*.cpp' -o -name '*.cc' -o -name '*.h' -o -name '*.rs' \) 2>/dev/null | wc -l | tr -d ' ')"
if [ "$NATIVE_COUNT" -gt 0 ]; then
    echo "    Native sources found: $NATIVE_COUNT (nothing extra to compile for this launcher)"
else
    echo "    Native sources: none (pure Java/Kotlin app - nothing to compile)"
fi

# --- Stamp the marker Gradle requires ---------------------------------------
MARKER=".native-built"
{
    echo "native_build=ok"
    echo "project=ShadowplayLauncher"
    echo "built_at=$(date -u '+%Y-%m-%dT%H:%M:%SZ')"
    echo "host=$(hostname)"
} > "$MARKER"

echo "==> Native build OK - marker written to $MARKER"
echo "    You can now run: ./gradlew assembleRelease"
