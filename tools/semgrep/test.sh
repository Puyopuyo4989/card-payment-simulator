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
# Semgrep が読めなかったファイル（版を上げて読み方が変わったときなど）があれば、.semgrepignore のせいにせず、その中身を出して止める。
# 読めないところがあると run.sh は --strict で 0・1 以外になり、ふつうは上で止まる。
# ここに来るのは、読めないところがあっても、ほかで見つけたものがあり、run.sh が終了コード 1 で終わったとき
# （わなの1つが途中だけ読めず、ほかのわなや読めた部分で見つけたとき。2026-12-24 に確かめた）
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

# 3. 文法が壊れていて Semgrep が読めないファイルで、黙って通らないか（run.sh の --strict）。
# syntax-check/ の2つ（閉じかっこが足りないもの、途中が壊れたもの）を1つずつ run.sh に渡し、
# 終了コードが 0 でも 1（見つけた）でもないことと、読めないファイルがあると分かる文が出ることを確かめる
expected_broken=2
actual_broken="$(find "$DIR/syntax-check" -name '*.java' 2> /dev/null | wc -l)"
if [ "$actual_broken" -ne "$expected_broken" ]; then
  echo "文法の壊れたファイル（tools/semgrep/syntax-check/ の下の .java）が ${actual_broken} 個です。${expected_broken} 個のはずです（ADR 0018）" >&2
  exit 1
fi
for f in "$DIR"/syntax-check/*.java; do
  set +e
  out="$(bash "$DIR/run.sh" "$f" 2>&1)"
  code=$?
  set -e
  if [ "$code" -eq 0 ] || [ "$code" -eq 1 ]; then
    echo "文法の壊れたファイル $(basename "$f") で、run.sh が終了コード ${code} で終わりました。読めないファイルで止まっていません（ADR 0018）" >&2
    echo "$out" >&2
    exit 1
  fi
  if ! printf '%s' "$out" | grep -q 'Semgrep が読めないファイルがあります'; then
    echo "文法の壊れたファイル $(basename "$f") で止まりましたが、読めないファイルがあると分かる文が出ていません（ADR 0018）" >&2
    echo "$out" >&2
    exit 1
  fi
done
echo "文法の壊れたファイル ${expected_broken} 個とも、読めないファイルとして止まりました（--strict）"

# 4. 文法の誤り以外のエラー（ここでは、ないファイルを渡す）で、0 以外で止まり、
# 「読めないファイル」ではなく、エラーで終わったと分かる文と、Semgrep の元のエラーを出すか
missing="$DIR/syntax-check/does-not-exist.java"
set +e
out="$(bash "$DIR/run.sh" "$missing" 2>&1)"
code=$?
set -e
if [ "$code" -eq 0 ] || [ "$code" -eq 1 ]; then
  echo "ないファイルを渡したときに、run.sh が終了コード ${code} で終わりました。エラーで止まっていません（ADR 0018）" >&2
  echo "$out" >&2
  exit 1
fi
if printf '%s' "$out" | grep -q 'Semgrep が読めないファイルがあります'; then
  echo "ないファイルを渡したときに、「読めないファイル」の文が出ました。文法の誤りと見分けていません（ADR 0018）" >&2
  echo "$out" >&2
  exit 1
fi
if ! printf '%s' "$out" | grep -q "Semgrep がエラーで終わりました（終了コード ${code}）"; then
  echo "ないファイルを渡したときに、エラーで終わったと分かる文（終了コードつき）が出ていません（ADR 0018）" >&2
  echo "$out" >&2
  exit 1
fi
if ! printf '%s' "$out" | grep -q 'does-not-exist.java'; then
  echo "ないファイルを渡したときに、Semgrep の元のエラー（ファイル名を含む）が出ていません（ADR 0018）" >&2
  echo "$out" >&2
  exit 1
fi
echo "ないファイルを渡したときは、エラーで終わったと分かる文と、Semgrep の元のエラーを出して止まりました"
