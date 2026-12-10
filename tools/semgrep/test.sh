#!/usr/bin/env bash
# 金額の決まり（money.yml）のテスト（ADR 0018）。money.java の「ruleid:」「ok:」のとおりに見つけるかを確かめる。
# 使う場所：lefthook の pre-commit（tools/semgrep/ を変えたとき）、CI。
set -euo pipefail

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

if ! command -v semgrep > /dev/null 2>&1; then
  echo "semgrep が入っていません。次で入れてください：bash tools/semgrep/install.sh（ADR 0018）" >&2
  exit 127
fi

cd "$DIR"
exec semgrep --test --metrics=off --disable-version-check --config money.yml money.java
