#!/usr/bin/env bash
# 金額の決まり（money.yml）のテスト（ADR 0018）。
#   1. money.java の「ruleid:」「ok:」のとおりに見つけるか（semgrep --test）
#   2. フォルダを渡したときに、Semgrep がもとから見ない名前（build・dist・vendor・test・tests）の
#      フォルダも見るか（リポジトリの一番上の .semgrepignore が効いているか）。ignore-check/ のわなを、
#      CI と同じ入口（run.sh）でフォルダごと確かめ、全部見つけることを確かめる
# 使う場所：lefthook の pre-commit（tools/semgrep/ を変えたとき）、CI。
set -euo pipefail

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

if ! command -v semgrep > /dev/null 2>&1; then
  echo "semgrep が入っていません。次で入れてください：bash tools/semgrep/install.sh（ADR 0018）" >&2
  exit 127
fi

(cd "$DIR" && semgrep --test --metrics=off --disable-version-check --config money.yml money.java)

# 2. わなは1ファイルに1つ（build・dist・vendor・test・tests の5つ）。見つけたファイルの数が5なら通る。
# わなのファイルがなくなったときに「0個中0個」で通らないよう、数は決めて書き、ファイルの数も確かめる。
# run.sh は見つけると終了コード 1 で終わるので、終了コードではなく JSON の中身で数える
expected=5
actual_traps="$(find "$DIR/ignore-check" -name '*.java' 2> /dev/null | wc -l)"
if [ "$actual_traps" -ne "$expected" ]; then
  echo "わなのファイル（tools/semgrep/ignore-check/ の下の .java）が ${actual_traps} 個です。${expected} 個のはずです（ADR 0018）" >&2
  exit 1
fi
set +e
json="$(bash "$DIR/run.sh" --json "$DIR/ignore-check")"
code=$?
set -e
if [ "$code" -ne 0 ] && [ "$code" -ne 1 ]; then
  echo "run.sh が失敗しました（終了コード $code）" >&2
  exit "$code"
fi
# Semgrep が読めなかったファイル（版を上げて読み方が変わったときなど）があれば、.semgrepignore のせいにせず、その中身を出して止める
errors="$(printf '%s' "$json" | python3 -I -c 'import json, sys; print("\n".join(e.get("message", str(e)) for e in json.load(sys.stdin)["errors"]))')"
if [ -n "$errors" ]; then
  echo "Semgrep が、わなのファイルを読むときにエラーを出しました：" >&2
  echo "$errors" >&2
  exit 1
fi
found="$(printf '%s' "$json" | python3 -I -c 'import json, sys; print(len({r["path"] for r in json.load(sys.stdin)["results"]}))')"
if [ "$found" -ne "$expected" ]; then
  echo "フォルダを渡したときに、わなを ${expected} 個中 ${found} 個しか見つけませんでした。" >&2
  echo "Semgrep がもとから見ない名前のフォルダを飛ばしています。リポジトリの一番上の .semgrepignore を確かめてください（ADR 0018）" >&2
  exit 1
fi
echo "フォルダを渡したときも、わなを ${found} 個すべて見つけました（.semgrepignore）"
