#!/usr/bin/env bash
set -euo pipefail

VERSION="${DONORIN_VERSION:-v0.1}"
REPOSITORY='iksnrizal/DonorIn'

if [[ ! "$VERSION" =~ ^v[0-9]+\.[0-9]+([.][0-9]+)?$ ]]; then
    printf 'Versi tidak valid: %s\n' "$VERSION" >&2
    exit 1
fi

case "$(uname -s)" in
    Linux)
        ADOPTIUM_OS='linux'
        case "$(uname -m)" in
            x86_64|amd64) ADOPTIUM_ARCH='x64' ;;
            aarch64|arm64) ADOPTIUM_ARCH='aarch64' ;;
            *) printf 'Arsitektur Linux tidak didukung: %s\n' "$(uname -m)" >&2; exit 1 ;;
        esac
        APP_DATA="${XDG_DATA_HOME:-$HOME/.local/share}/donorin"
        ;;
    Darwin)
        ADOPTIUM_OS='mac'
        case "$(uname -m)" in
            x86_64|amd64) ADOPTIUM_ARCH='x64' ;;
            arm64|aarch64) ADOPTIUM_ARCH='aarch64' ;;
            *) printf 'Arsitektur macOS tidak didukung: %s\n' "$(uname -m)" >&2; exit 1 ;;
        esac
        APP_DATA="$HOME/Library/Application Support/DonorIn"
        ;;
    *)
        printf 'Installer ini hanya mendukung Linux dan macOS.\n' >&2
        exit 1
        ;;
esac

for command_name in curl tar find; do
    if ! command -v "$command_name" >/dev/null 2>&1; then
        printf 'Perintah %s diperlukan tetapi tidak ditemukan.\n' "$command_name" >&2
        exit 1
    fi
done

WORK_DIR="$(mktemp -d "${TMPDIR:-/tmp}/donorin-install.XXXXXX")"
trap 'rm -rf "$WORK_DIR"' EXIT

JAVA_BIN=''
is_java_25() {
    local candidate="$1"
    local version_output
    [[ -x "$candidate" ]] || return 1
    version_output="$("$candidate" -version 2>&1 || true)"
    printf '%s\n' "$version_output" | grep -Eq 'version "25([.]|")'
}

if [[ -n "${JAVA_HOME:-}" ]] && is_java_25 "$JAVA_HOME/bin/java"; then
    JAVA_BIN="$JAVA_HOME/bin/java"
elif command -v java >/dev/null 2>&1 && is_java_25 "$(command -v java)"; then
    JAVA_BIN="$(command -v java)"
elif [[ "$ADOPTIUM_OS" == 'mac' ]] && [[ -x /usr/libexec/java_home ]]; then
    SYSTEM_JAVA_HOME="$(/usr/libexec/java_home -v 25 2>/dev/null || true)"
    if [[ -n "$SYSTEM_JAVA_HOME" ]] && is_java_25 "$SYSTEM_JAVA_HOME/bin/java"; then
        JAVA_BIN="$SYSTEM_JAVA_HOME/bin/java"
    fi
fi

if [[ -z "$JAVA_BIN" && -d "$APP_DATA/runtime-25" ]]; then
    INSTALLED_JAVA="$(find "$APP_DATA/runtime-25" -type f -path '*/bin/java' -print | head -n 1)"
    if [[ -n "$INSTALLED_JAVA" ]] && is_java_25 "$INSTALLED_JAVA"; then
        JAVA_BIN="$INSTALLED_JAVA"
    fi
fi

if [[ -z "$JAVA_BIN" ]]; then
    printf 'JDK 25 tidak ditemukan; mengunduh Eclipse Temurin JDK 25 untuk %s/%s...\n' "$ADOPTIUM_OS" "$ADOPTIUM_ARCH"
    JDK_ARCHIVE="$WORK_DIR/jdk.tar.gz"
    JDK_EXTRACT="$WORK_DIR/jdk"
    JDK_HOME="$APP_DATA/runtime-25"
    mkdir -p "$JDK_EXTRACT" "$JDK_HOME"
    curl -fL --retry 3 \
        "https://api.adoptium.net/v3/binary/latest/25/ga/$ADOPTIUM_OS/$ADOPTIUM_ARCH/jdk/hotspot/normal/eclipse" \
        -o "$JDK_ARCHIVE"
    tar -xzf "$JDK_ARCHIVE" --strip-components=1 -C "$JDK_EXTRACT"
    DOWNLOADED_JAVA="$(find "$JDK_EXTRACT" -type f -path '*/bin/java' -print | head -n 1)"
    if [[ -z "$DOWNLOADED_JAVA" ]]; then
        printf 'JDK 25 berhasil diunduh tetapi bin/java tidak ditemukan.\n' >&2
        exit 1
    fi
    JAVA_RELATIVE_PATH="${DOWNLOADED_JAVA#"$JDK_EXTRACT"/}"
    cp -R "$JDK_EXTRACT/." "$JDK_HOME/"
    JAVA_BIN="$JDK_HOME/$JAVA_RELATIVE_PATH"
    if ! is_java_25 "$JAVA_BIN"; then
        printf 'JDK yang diunduh bukan versi 25 atau tidak dapat dijalankan.\n' >&2
        exit 1
    fi
fi

TOKEN="${GH_TOKEN:-${GITHUB_TOKEN:-}}"
if [[ -z "$TOKEN" ]] && command -v gh >/dev/null 2>&1; then
    TOKEN="$(gh auth token 2>/dev/null || true)"
fi
if [[ -n "$TOKEN" ]]; then
    umask 077
    printf 'machine api.github.com login x-access-token password %s\n' "$TOKEN" > "$WORK_DIR/netrc"
fi
unset TOKEN

SOURCE_DIR="$WORK_DIR/source"
mkdir -p "$SOURCE_DIR"
printf 'Mengunduh sumber DonorIn %s...\n' "$VERSION"
if [[ -f "$WORK_DIR/netrc" ]]; then
    curl -fL --retry 3 --netrc-file "$WORK_DIR/netrc" \
        -H 'Accept: application/vnd.github+json' \
        "https://api.github.com/repos/$REPOSITORY/tarball/$VERSION" \
        -o "$WORK_DIR/source.tar.gz"
else
    curl -fL --retry 3 \
        -H 'Accept: application/vnd.github+json' \
        "https://api.github.com/repos/$REPOSITORY/tarball/$VERSION" \
        -o "$WORK_DIR/source.tar.gz"
fi
tar -xzf "$WORK_DIR/source.tar.gz" --strip-components=1 -C "$SOURCE_DIR"

JAVA_HOME="$(cd "$(dirname "$JAVA_BIN")/.." && pwd)"
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"
printf 'Membangun DonorIn untuk sistem ini dengan JDK 25...\n'
(
    cd "$SOURCE_DIR"
    ./mvnw clean package
)

mkdir -p "$APP_DATA"
cp "$SOURCE_DIR/target/donorin.jar" "$APP_DATA/donorin.jar"

if [[ "$ADOPTIUM_OS" == 'linux' ]]; then
    LAUNCHER="$HOME/.local/bin/donorin"
    DESKTOP_FILE="${XDG_DATA_HOME:-$HOME/.local/share}/applications/donorin.desktop"
    mkdir -p "$(dirname "$LAUNCHER")" "$(dirname "$DESKTOP_FILE")"
    printf '#!/bin/sh\ncd "%s"\nexec "%s" -jar "%s/donorin.jar" "$@"\n' \
        "$APP_DATA" "$JAVA_BIN" "$APP_DATA" > "$LAUNCHER"
    chmod +x "$LAUNCHER"
    printf '[Desktop Entry]\nType=Application\nName=DonorIn\nComment=Aplikasi desktop pengelolaan donor darah\nExec="%s"\nTerminal=false\nCategories=Office;\n' \
        "$LAUNCHER" > "$DESKTOP_FILE"
    printf 'DonorIn %s terpasang. Jalankan dari menu aplikasi atau dengan: %s\n' "$VERSION" "$LAUNCHER"
else
    APP_BUNDLE="$HOME/Applications/DonorIn.app"
    mkdir -p "$APP_BUNDLE/Contents/MacOS" "$APP_BUNDLE/Contents/Resources"
    cp "$APP_DATA/donorin.jar" "$APP_BUNDLE/Contents/Resources/donorin.jar"
    printf '#!/bin/sh\ncd "%s"\nexec "%s" -jar "%s/Contents/Resources/donorin.jar" "$@"\n' \
        "$APP_DATA" "$JAVA_BIN" "$APP_BUNDLE" > "$APP_BUNDLE/Contents/MacOS/DonorIn"
    chmod +x "$APP_BUNDLE/Contents/MacOS/DonorIn"
    cat > "$APP_BUNDLE/Contents/Info.plist" <<'PLIST'
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
    <key>CFBundleExecutable</key>
    <string>DonorIn</string>
    <key>CFBundleIdentifier</key>
    <string>id.ac.unsil.donorin</string>
    <key>CFBundleName</key>
    <string>DonorIn</string>
    <key>CFBundlePackageType</key>
    <string>APPL</string>
</dict>
</plist>
PLIST
    printf 'DonorIn %s terpasang. Buka dengan: open "%s"\n' "$VERSION" "$APP_BUNDLE"
fi
