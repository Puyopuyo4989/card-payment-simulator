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

# requirements.txt は Python 3.12 で決めた（lock.py は、動かした Python に合う部品の組を選ぶ）。
# ほかの版では、要る部品の組や配布ファイルが変わることがあるので、入れる前に止める。
# 作業環境（Ubuntu 24.04 の python3）と CI（runs-on: ubuntu-24.04）は 3.12
EXPECTED_PYTHON="3.12"
ACTUAL_PYTHON="$(python3 -c 'import sys; print(f"{sys.version_info[0]}.{sys.version_info[1]}")')"
if [ "$ACTUAL_PYTHON" != "$EXPECTED_PYTHON" ]; then
  echo "python3 が ${ACTUAL_PYTHON} です。requirements.txt は Python ${EXPECTED_PYTHON} で決めています（ADR 0018）。" >&2
  echo "Python を上げるときは、その版で lock.py を動かして requirements を作りなおしてください" >&2
  exit 1
fi

python3 -m venv --clear "$VENV"
# まず pip を固定した版にする（ハッシュを確かめる）。--no-deps で、書いていない部品は入れない
"$VENV/bin/python" -m pip install --quiet --disable-pip-version-check \
  --require-hashes --no-deps --only-binary=:all: -r "$DIR/requirements-pip.txt"
"$VENV/bin/python" -m pip install --quiet --disable-pip-version-check \
  --require-hashes --no-deps --only-binary=:all: -r "$DIR/requirements.txt"
# --no-deps では、部品がそろっているかを pip が確かめないので、ここで確かめる（足りなければ失敗する）
"$VENV/bin/python" -m pip check --disable-pip-version-check

mkdir -p "$BIN_DIR"
ln -sf "$VENV/bin/semgrep" "$BIN_DIR/semgrep"
echo "semgrep $("$BIN_DIR/semgrep" --version --disable-version-check) を入れた（$BIN_DIR/semgrep）"
