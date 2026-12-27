#!/usr/bin/env bash
# Téléphone virtuel Android 14 pour essayer SMITH et exécuter les tests de gestes.
#
#   tools/vm.sh setup   télécharge JDK 17, SDK 35 et l'image Android (plusieurs Go, une fois)
#   tools/vm.sh start   démarre le téléphone virtuel
#   tools/vm.sh test    exécute les tests instrumentés
#   tools/vm.sh run     installe l'APK de debug et en fait l'accueil de la VM
#   tools/vm.sh shot F  capture l'écran dans F.png
#   tools/vm.sh stop    arrête la VM et son serveur adb
#
# Prérequis : Linux x86_64, /dev/kvm, Docker, curl, python3. Rien n'est installé dans le
# système : tout vit dans SMITH_VM_DIR (défaut ~/.cache/smith-vm), supprimable sans risque.
set -euo pipefail

ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
VM=${SMITH_VM_DIR:-$HOME/.cache/smith-vm}
NAME=smith-emu
SERIAL=emulator-5554
IMAGE="system-images;android-34;google_apis;x86_64"

export JAVA_HOME=$VM/jdk ANDROID_HOME=$VM/sdk ANDROID_SDK_ROOT=$VM/sdk
export ANDROID_AVD_HOME=$VM/avd ANDROID_USER_HOME=$VM/android-home
# Serveur adb dédié, limité à la VM (ni USB ni mDNS). `start` le lance directement : sous WSL,
# une connexion à un port local fermé peut rester suspendue, et adb attendrait sans fin.
export ANDROID_ADB_SERVER_PORT=5038 ADB_USB=0 ADB_LIBUSB=0 ADB_MDNS=0 ADB_MDNS_AUTO_CONNECT=0
export PATH=$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH

phone() { timeout 60 adb -s "$SERIAL" "$@"; }

setup() {
    mkdir -p "$VM/dl" "$ANDROID_AVD_HOME" "$ANDROID_USER_HOME" "$ANDROID_HOME/cmdline-tools"
    if [ ! -x "$JAVA_HOME/bin/java" ]; then
        mkdir -p "$JAVA_HOME"
        curl -fsSL "https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse" |
            tar xz -C "$JAVA_HOME" --strip-components=1
    fi
    local tools=$ANDROID_HOME/cmdline-tools/latest
    if [ ! -f "$tools/bin/sdkmanager" ]; then
        curl -fsSL -o "$VM/dl/tools.zip" https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
        python3 -I -m zipfile -e "$VM/dl/tools.zip" "$VM/dl/tools"
        mv "$VM/dl/tools/cmdline-tools" "$tools"
        chmod +x "$tools"/bin/*
    fi
    # Les licences Android sont à lire et accepter par la personne qui lance la commande.
    [ -d "$ANDROID_HOME/licenses" ] || "$tools/bin/sdkmanager" --sdk_root="$ANDROID_HOME" --licenses
    "$tools/bin/sdkmanager" --sdk_root="$ANDROID_HOME" "platforms;android-35" "build-tools;34.0.0" \
        platform-tools emulator "$IMAGE" </dev/null >"$VM/sdk.log" 2>&1 || { tail -c 600 "$VM/sdk.log"; exit 1; }
    if [ ! -f "$ANDROID_AVD_HOME/smith.avd/config.ini" ]; then
        echo no | "$tools/bin/avdmanager" create avd -n smith -k "$IMAGE" -d pixel_6 >/dev/null
        printf 'hw.ramSize=4096\nhw.gpu.enabled=yes\nhw.gpu.mode=swiftshader_indirect\n' \
            >>"$ANDROID_AVD_HOME/smith.avd/config.ini"
    fi
    docker build -q -t "$NAME" - <<'DOCKER'
FROM debian:bookworm-slim
RUN apt-get update && apt-get install -y --no-install-recommends \
    libgl1 libegl1 libpulse0 libnss3 libnspr4 libxcomposite1 libxcursor1 libxi6 libxtst6 \
    libasound2 libx11-xcb1 libxkbfile1 libxdamage1 libxrandr2 libdbus-1-3 libxcb-cursor0 \
    libdrm2 libgbm1 libfontconfig1 libxkbcommon0 libsm6 libice6 libc++1 ca-certificates \
    && rm -rf /var/lib/apt/lists/*
DOCKER
}

start() {
    if ! timeout 5 adb devices >/dev/null 2>&1; then
        setsid adb -P "$ANDROID_ADB_SERVER_PORT" nodaemon server start >"$VM/adb.log" 2>&1 </dev/null &
        echo $! >"$VM/adb.pid"
        sleep 2
    fi
    if [ -z "$(docker ps -q --filter "name=^$NAME\$")" ]; then
        docker run -d --rm --name "$NAME" --network host --device /dev/kvm \
            --user "$(id -u):$(id -g)" --group-add "$(stat -c %g /dev/kvm)" -v "$VM:$VM" \
            -e HOME="$ANDROID_USER_HOME" -e ANDROID_HOME -e ANDROID_SDK_ROOT -e ANDROID_AVD_HOME \
            -e ANDROID_USER_HOME -e ANDROID_ADB_SERVER_PORT "$NAME" \
            "$ANDROID_HOME/emulator/emulator" -avd smith -no-window -no-audio -no-boot-anim \
            -no-snapshot -gpu swiftshader_indirect -cores 6 >/dev/null
    fi
    for _ in $(seq 90); do
        if [ "$(timeout 5 adb -s "$SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; then
            echo "VM prête ($SERIAL)"
            return
        fi
        sleep 2
    done
    echo "La VM n'a pas démarré :" >&2
    docker logs --tail 20 "$NAME" >&2
    exit 1
}

case ${1:-} in
    setup) setup ;;
    start) start ;;
    test) "$ROOT/gradlew" -p "$ROOT" :app:connectedDebugAndroidTest "${@:2}" ;;
    run)
        "$ROOT/gradlew" -q -p "$ROOT" :app:assembleDebug
        phone install -r "$ROOT/app/build/outputs/apk/debug/app-debug.apk"
        phone shell 'cmd package set-home-activity fr.smith.android.debug/fr.smith.android.launcher.SmithHomeActivity
            wm dismiss-keyguard; input keyevent HOME'
        ;;
    shot) phone exec-out screencap -p >"${2:?nom du fichier}.png" ;;
    stop)
        docker stop "$NAME" >/dev/null || true
        [ ! -f "$VM/adb.pid" ] || { kill "$(cat "$VM/adb.pid")" 2>/dev/null || true; rm "$VM/adb.pid"; }
        ;;
    *) sed -n '2,13s/^# \{0,1\}//p' "${BASH_SOURCE[0]}"; exit 2 ;;
esac
