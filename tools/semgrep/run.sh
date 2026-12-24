#!/usr/bin/env bash
# 金額の決まり（money.yml）で、アプリのコードに小数（double・float）を使っていないかを確かめる（ADR 0018）。
# 引数：確かめるファイル（なければ src/main/java 全体）。
# 決まりに反するものがあれば、その場所を出して終了コード 1 で終わる。
# 読めないファイル（文法の誤りなど）があれば、そのファイルを出して、0・1 以外の終了コード（--strict。今の版では 3）で終わる。
# 見つけたものと読めないファイルの両方があるときは、終了コード 1 で、両方を出す。
# 文法の誤り以外のエラー（ないファイルを渡したなど）は、「Semgrep がエラーで終わりました」の文と、終了コードと、Semgrep の元のエラーを出し、0 以外で終わる。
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

# errors を2つに分けて出す（どちらも、最後は 0 以外で終わる）。
#   - 文法の誤り（Syntax error・Lexical error・Other syntax error・PartialParsing）で読めなかったファイル
#   - それ以外のエラー（ないファイルを渡した、決まりのファイルが壊れた、時間切れなど）。終了コードと Semgrep の元のエラーを出す
# Semgrep が JSON を書かずに終わったとき（落ちたとき）も、0・1 以外なら、エラーで終わったことを出す（元のエラーは Semgrep 自身が上に出す）
set +e
python3 -I - "$report" "$code" << 'EOF' >&2
import json, sys

path, code = sys.argv[1], int(sys.argv[2])
errors = []
unreadable_report = False
try:
    with open(path, encoding="utf-8") as f:
        text = f.read()
    if text.strip():
        errors = json.loads(text).get("errors", [])
except (OSError, ValueError) as e:
    unreadable_report = True
    print(f"Semgrep の結果（JSON）を読めませんでした：{e}")

SYNTAX = {"Syntax error", "Lexical error", "Other syntax error", "PartialParsing"}


def kind_of(e):
    kind = e.get("type")
    return kind[0] if isinstance(kind, list) else kind


syntax = [e for e in errors if kind_of(e) in SYNTAX and e.get("path")]
others = [e for e in errors if e not in syntax]

if syntax:
    print("Semgrep が読めないファイルがあります（文法の誤りなど）。読めなかったところは調べていません（ADR 0018）：")
    for e in syntax:
        print(f"  {e['path']}：{kind_of(e)}")
if others or (code not in (0, 1) and not syntax):
    print(f"Semgrep がエラーで終わりました（終了コード {code}）。Semgrep の元のエラー（ADR 0018）：")
    for e in others:
        where = f"{e['path']}：" if e.get("path") else ""
        print(f"  {where}{kind_of(e)}：{e.get('message', '（メッセージなし）')}")
    if not others:
        print("  （結果の JSON にエラーの記録がありません。上の Semgrep の出力を見てください）")
# errors があるのに、または結果を読めないのに終了コードが 0 のとき（Semgrep の版で --strict の動きが変わったときなど）も、黙って通さない
sys.exit(1 if (errors or unreadable_report) and code == 0 else 0)
EOF
py=$?
set -e

if [ "$code" -eq 0 ] && [ "$py" -ne 0 ]; then
  exit 2
fi
exit "$code"
