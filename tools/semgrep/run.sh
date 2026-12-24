#!/usr/bin/env bash
# 金額の決まり（money.yml）で、アプリのコードに小数（double・float）を使っていないかを確かめる（ADR 0018）。
# 引数：確かめるファイル（なければ src/main/java 全体）。
# 決まりに反するものがあれば、その場所を出して終了コード 1 で終わる。
# 読めないファイル（文法の誤りなど）があれば、そのファイルを出して、0・1 以外の終了コード（--strict。今の版では 3）で終わる。
# 見つけたものと読めないファイルの両方があるときは、終了コード 1 で、両方を出す。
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

# --strict：Semgrep は、読めないファイルや読めないところを「注意」として扱うだけで、ほかに何もなければ
# 終了コード 0 で終わる（壊れたところの double を見逃したまま通る）。--strict で、注意でも 0 以外で終わらせる。
# --quiet だと読めなかったことが出ないので、--json-output の errors から、読めなかったファイルを出す
report="$(mktemp)"
trap 'rm -f "$report"' EXIT

set +e
semgrep scan \
  --config "$ROOT/tools/semgrep/money.yml" \
  --metrics=off \
  --disable-version-check \
  --error \
  --strict \
  --quiet \
  --json-output="$report" \
  "$@"
code=$?
set -e

if [ -s "$report" ]; then
  python3 -I - "$report" << 'EOF' >&2
import json, sys

with open(sys.argv[1], encoding="utf-8") as f:
    errors = json.load(f).get("errors", [])
if errors:
    print("Semgrep が読めないファイルがあります（文法の誤りなど）。読めなかったところは調べていません（ADR 0018）：")
    for e in errors:
        kind = e.get("type")
        kind = kind[0] if isinstance(kind, list) else kind
        print(f"  {e.get('path', '（ファイル不明）')}：{kind}")
EOF
fi

exit "$code"
