#!/usr/bin/env bash
# 金額の決まり（money.yml）で、アプリのコードに小数（double・float）を使っていないかを確かめる（ADR 0018）。
# 引数：確かめるファイル（なければ src/main/java 全体）。
# 決まりに反するものがあれば、その場所を出して終了コード 1 で終わる。
#
# 使う場所：ファイルを変えたあとの hook（.claude/hooks/format_and_test.py）、lefthook の pre-commit、CI、スキル②。
# 公開されている決まり（ネットから取ってくるもの）は使わない。送信（--metrics）も止める。
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"

if ! command -v semgrep > /dev/null 2>&1; then
  echo "semgrep が入っていません。次で入れてください：bash tools/semgrep/install.sh（ADR 0018）" >&2
  exit 127
fi

if [ "$#" -eq 0 ]; then
  set -- "$ROOT/src/main/java"
fi

exec semgrep scan \
  --config "$ROOT/tools/semgrep/money.yml" \
  --metrics=off \
  --disable-version-check \
  --error \
  --quiet \
  "$@"
