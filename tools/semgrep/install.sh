#!/usr/bin/env bash
# Semgrep を、版とハッシュを固定して入れる（ADR 0018）。作業環境を作るとき（post-create.sh）と CI で使う。
# 版は requirements-pip.txt・requirements.txt で決めている（作りなおし方は lock.py）。
#
# 入れる場所：$SEMGREP_VENV（ふだんは ~/.local/share/card-payment-simulator/semgrep）の venv。
# semgrep のコマンドは $SEMGREP_BIN_DIR（ふだんは ~/.local/bin）に置く。
set -euo pipefail

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
VENV="${SEMGREP_VENV:-$HOME/.local/share/card-payment-simulator/semgrep}"
BIN_DIR="${SEMGREP_BIN_DIR:-$HOME/.local/bin}"

python3 -m venv --clear "$VENV"
# まず pip を固定した版にする（ハッシュを確かめる）。--no-deps で、書いていない部品は入れない
"$VENV/bin/python" -m pip install --quiet --disable-pip-version-check \
  --require-hashes --no-deps -r "$DIR/requirements-pip.txt"
"$VENV/bin/python" -m pip install --quiet --disable-pip-version-check \
  --require-hashes --no-deps --only-binary=:all: -r "$DIR/requirements.txt"

mkdir -p "$BIN_DIR"
ln -sf "$VENV/bin/semgrep" "$BIN_DIR/semgrep"
echo "semgrep $("$BIN_DIR/semgrep" --version --disable-version-check) を入れた（$BIN_DIR/semgrep）"
