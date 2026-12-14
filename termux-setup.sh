#!/data/data/com.termux/files/usr/bin/bash
# SonicOrbit için Termux derleme ortamını kurar (bir kez çalıştırılır).
# Not: ARM cihazlarda Google'ın aapt2 ikili dosyası çalışmaz; Termux'un aapt2 paketi kullanılır.
set -eu
PFX="${PREFIX:-/data/data/com.termux/files/usr}"
SDK="$HOME/android-sdk"
HERE="$(cd "$(dirname "$0")" && pwd)"

pkg update -y
pkg install -y openjdk-17 git wget unzip aapt2
export JAVA_HOME="$PFX/lib/jvm/java-17-openjdk"

mkdir -p "$SDK/cmdline-tools"
if [ ! -d "$SDK/cmdline-tools/latest" ]; then
  wget -q https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip -O "$HOME/cmdtools.zip"
  unzip -q "$HOME/cmdtools.zip" -d "$SDK/cmdline-tools"
  mv "$SDK/cmdline-tools/cmdline-tools" "$SDK/cmdline-tools/latest"
  rm -f "$HOME/cmdtools.zip"
fi

yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" --licenses >/dev/null || true
"$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" "platforms;android-34" "build-tools;34.0.0"

echo "sdk.dir=$SDK" > "$HERE/local.properties"
mkdir -p "$HOME/.gradle"
if ! grep -q aapt2FromMavenOverride "$HOME/.gradle/gradle.properties" 2>/dev/null; then
  echo "android.aapt2FromMavenOverride=$PFX/bin/aapt2" >> "$HOME/.gradle/gradle.properties"
fi

echo
echo "Kurulum bitti. Şimdi:  chmod +x gradlew && ./gradlew assembleDebug"
echo "(JAVA_HOME gerekirse: export JAVA_HOME=$JAVA_HOME)"
