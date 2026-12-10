#!/bin/sh
# Minimal Gradle wrapper for Blank Notepad.
# Downloads Gradle 8.9 once into ~/.gradle/wrapper/dists and runs it.
# No wrapper jar needed. Requires Java 17, curl or wget, and unzip.
set -e

GRADLE_VERSION="8.9"
DIST_URL="https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip"
GRADLE_USER_HOME="${GRADLE_USER_HOME:-$HOME/.gradle}"
INSTALL_DIR="$GRADLE_USER_HOME/wrapper/dists/gradle-${GRADLE_VERSION}-bin"
GRADLE_HOME="$INSTALL_DIR/gradle-${GRADLE_VERSION}"

if [ ! -x "$GRADLE_HOME/bin/gradle" ]; then
  echo "Downloading Gradle $GRADLE_VERSION..."
  TMP_DIR="$(mktemp -d)"
  trap 'rm -rf "$TMP_DIR"' EXIT
  if command -v curl >/dev/null 2>&1; then
    curl -L -o "$TMP_DIR/gradle.zip" "$DIST_URL"
  elif command -v wget >/dev/null 2>&1; then
    wget -O "$TMP_DIR/gradle.zip" "$DIST_URL"
  else
    echo "ERROR: curl or wget is required to download Gradle." >&2
    exit 1
  fi
  mkdir -p "$INSTALL_DIR"
  unzip -q -o "$TMP_DIR/gradle.zip" -d "$INSTALL_DIR"
fi

if [ -z "$JAVA_HOME" ] && ! command -v java >/dev/null 2>&1; then
  echo "ERROR: Java 17 is required. Set JAVA_HOME or put java on your PATH." >&2
  exit 1
fi

exec "$GRADLE_HOME/bin/gradle" "$@"
