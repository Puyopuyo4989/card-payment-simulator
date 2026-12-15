#!/usr/bin/env bash
# E2E を流す（ADR 0016、お試し）。
# 1. E2E 専用の DB（PostgreSQL）を、まっさらな状態で作る（開発用の DB とはポートも中身も分ける）
# 2. Playwright が、verify で作った jar をポート 8081 で起動し、テストを流し、終わったらアプリを止める
# 3. 最後に DB のコンテナを消す（テストが失敗しても、途中で止めても消す）
#
# 前提：先に ./mvnw verify を流して target/*.jar を作っておく。verify と同時に流さない（CLAUDE.md、メモリ不足のおそれ）。
set -euo pipefail

cd "$(dirname "$0")/.."
ROOT_DIR="$(cd .. && pwd)"

DB_CONTAINER="card-payment-e2e-db"
# 版は compose.yaml から読み、ここには書かない（Dependabot が compose.yaml を上げれば E2E も同じ版になる。ADR 0019）
# テストの PostgresImage.java にも同じ読み方がある。書き方の決まりを変えるときは、両方を直す
DB_IMAGE="$(sed -n -E "s/^[[:space:]]*image:[[:space:]]*[\"']?(postgres:[^[:space:]\"']+)[\"']?[[:space:]]*$/\1/p" "$ROOT_DIR/compose.yaml")"
if [ "$(printf '%s\n' "$DB_IMAGE" | grep -c .)" != "1" ]; then
  echo "!! compose.yaml から postgres のイメージを1つに決められない：${DB_IMAGE:-（なし）}" >&2
  exit 1
fi
export E2E_DB_PORT="${E2E_DB_PORT:-5433}"

JAR="$(find "$ROOT_DIR/target" -maxdepth 1 -name '*.jar' ! -name '*.original' | head -n 1)"
if [ -z "$JAR" ]; then
  echo "!! target/*.jar がない。先に ./mvnw verify を流す" >&2
  exit 1
fi
export E2E_JAR="$JAR"

cleanup() {
  docker rm -f "$DB_CONTAINER" >/dev/null 2>&1 || true
}
trap cleanup EXIT

# 前の回の残りがあれば消してから作る（毎回まっさらにする）
cleanup
echo "==> E2E 用の DB を作る（localhost:${E2E_DB_PORT}）"
# 値は E2E の中だけで使う、架空の値（原則VII）。データは tmpfs に置き、コンテナを消すと残らない
docker run -d --rm --name "$DB_CONTAINER" \
  -e POSTGRES_DB=card_payment_e2e \
  -e POSTGRES_USER=card_payment_e2e \
  -e POSTGRES_PASSWORD=card_payment_e2e \
  -p "${E2E_DB_PORT}:5432" \
  --tmpfs /var/lib/postgresql \
  "$DB_IMAGE" >/dev/null

# 初期化の途中の一時的なサーバーは TCP を受け付けないので、-h 127.0.0.1 で本番のサーバーが動き出すのを待つ
for _ in $(seq 1 60); do
  if docker exec "$DB_CONTAINER" pg_isready -h 127.0.0.1 -U card_payment_e2e -d card_payment_e2e >/dev/null 2>&1; then
    break
  fi
  sleep 1
done
if ! docker exec "$DB_CONTAINER" pg_isready -h 127.0.0.1 -U card_payment_e2e -d card_payment_e2e >/dev/null 2>&1; then
  # 終わるとコンテナを消すので、理由を見られるように、消す前にログを出す
  echo "!! E2E 用の DB が 60 秒たっても接続を受け付けなかった。DB のコンテナのログ：" >&2
  docker logs "$DB_CONTAINER" >&2 2>&1 || echo "!! DB のコンテナがもうない（起動に失敗して止まった）" >&2
  exit 1
fi

echo "==> テストを流す"
npx playwright test "$@"
