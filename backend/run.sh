#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
SRC_DIR="$SCRIPT_DIR/src/main/java"
OUT_DIR="$SCRIPT_DIR/out"

rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR"

JAVA_FILES=$(rg --files "$SRC_DIR" -g "*.java")
if [ -z "$JAVA_FILES" ]; then
  echo "No Java source files found in $SRC_DIR"
  exit 1
fi

javac --release 17 -encoding UTF-8 -d "$OUT_DIR" $JAVA_FILES
java -cp "$OUT_DIR" com.tangyan.tetris.backend.TetrisAuthServer "$@"
