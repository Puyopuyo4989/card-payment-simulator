# クイックスタート（確かめ方）：申込管理の担当者のログイン

**Date**: 2026-12-03 | **Spec**: [spec.md](spec.md) | **Contracts**: [contracts/](contracts/)

この機能ができたことを、手で確かめる手順。research.md の R2〜R6 の案A（2026-12-03 にユーザーが決定）で書いている。値の例は、すべて架空のもの。
パスワードの例は書かない（自分で決め、どこにも書き残さない）。

## 1. 前提

- 003（申込管理）の quickstart の前提（Docker、`compose.yaml` の DB）がそろっている。
- `./mvnw verify` の前に、動かしているアプリ（`spring-boot:run`・`npm run dev`）を止める（CLAUDE.md）。

## 2. 手元で動かす

1. `.env`（コミットしない）に、最初の担当者の値を足す。項目の一覧は `.env.example`。

   ```text
   APP_INITIAL_STAFF_LOGIN_ID=test-staff-a
   APP_INITIAL_STAFF_NAME=テスト 担当A
   APP_INITIAL_STAFF_PASSWORD=<12〜64文字。半角の英数字と記号だけ>
   ```

2. DB を起動し（`docker compose up -d db`）、アプリを起動する（`.env` の値を環境変数として渡す）。
3. ログに「最初の担当者を作りました」が出る。もう一度起動すると、出ない（spec FR-014、SC-005）。

## 3. 起動が止まること（spec FR-015）

手元の DB で、担当者がまだいない状態にしてから確かめる（手元の DB を作り直す手順は、003 の quickstart）。

| 環境変数 | 期待すること |
|---|---|
| 3つとも消す | 起動が止まり、ログに3つの項目の名前が出る。値は出ない |
| パスワードを11文字にする | 起動が止まり、「12文字以上64文字以下」のログが出る。パスワードの値は出ない |
| パスワードに全角の文字を入れる | 起動が止まり、「半角の英数字と記号だけ」のログが出る |
| 担当者を作ったあとに、3つとも消す | 起動する（担当者がいれば値は要らない） |

## 4. 画面で確かめる（US1〜US3）

| # | 操作 | 期待すること | spec |
|---|---|---|---|
| 1 | ログインせずに「申込管理」タブを開く | ログインの画面が出る。一覧は出ない | US1-1 |
| 2 | 誤ったパスワード、存在しないログインIDでログインする | どちらも「ログインIDまたはパスワードが正しくありません」 | US1-3 |
| 3 | 何も入力せずにログインする | ログインIDとパスワードの両方に、入力を求めるメッセージ | US1-4 |
| 4 | 正しい値でログインする | 一覧と「ログイン中：テスト 担当A」が出る | US1-2 |
| 5 | 分割払い・リボ払いのタブで計算し、「申込管理」に戻る | 計算できる。ログインし直さずに一覧が出る | US1-6・7 |
| 6 | 申込を「審査中」→「否決」にし、差し戻す | 担当者名の入力欄がない。履歴の担当者名がすべて「テスト 担当A」 | US2-1〜4 |
| 7 | この機能の前に作った申込の詳細を開く | 前の履歴は、自己申告の名前のまま | US2-6 |
| 8 | ログアウトし、ブラウザの「戻る」を押す | 申込のデータは出ず、操作できない | US3-1 |
| 9 | ログインし、開発者ツールで Cookie `JSESSIONID` を消してから状態を変える | 変わらず、「ログインの期限が切れました」とログインの画面が出る（30分を待つ代わり） | US3-4・5 |
| 10 | ログインの前と後で、Cookie `JSESSIONID` の値を見比べる | 値が変わっている | FR-010 |

## 5. API で確かめる（contracts）

`curl` で確かめるときは、Cookie を保存するファイル（`-c`・`-b`）を使う。パスワードはコマンドの引数に書かず、プロンプトや標準入力で渡す。

ログインは**フォームの形**（`application/x-www-form-urlencoded`。contracts/auth-api.md 1）で送る。JSON で送ると、項目を読めず 400（ログインIDとパスワードの両方が「入力してください」）になる。

```bash
CJ=$(mktemp); B=http://localhost:8080
xsrf() { awk '$6=="XSRF-TOKEN"{print $7}' "$CJ"; }
curl -s -c "$CJ" -b "$CJ" -o /dev/null "$B/api/auth/me"   # 最初の CSRF のトークンを受け取る（401 でも届く）
read -rs -p 'パスワード: ' P; echo
printf '%s' "$P" | curl -s -i -c "$CJ" -b "$CJ" -H "X-XSRF-TOKEN: $(xsrf)" \
  --data-urlencode 'loginId=test-staff-a' --data-urlencode 'password@-' \
  "$B/api/auth/login"; unset P                              # 200 と担当者の JSON
```

- `printf '%s'` で、パスワードの後ろに改行を付けずに渡す（改行もパスワードの一部として送られるため）。
- ログインのあとは、トークンが付け替わる。`POST` のたびに `-H "X-XSRF-TOKEN: $(xsrf)"` で読み直す。終わったら `rm "$CJ"` で消す。

| # | 操作 | 期待すること |
|---|---|---|
| 1 | ログインせずに `GET /api/card-applications` | 401、Problem Details の `title` が「ログインが必要です」 |
| 2 | ログインして、`X-XSRF-TOKEN` を付けずに `POST /api/card-applications/{番号}/status-changes` | 403。状態は変わらない（spec FR-011） |
| 3 | ログインして、`staffName: "テスト 担当Z"` を入れて状態を変える | 200。履歴の担当者名は「テスト 担当A」（spec FR-019） |
| 4 | ログインせずに `POST /api/installment-simulations` | 今までどおり 200（spec FR-002） |
| 5 | `GET /actuator/health` | ログインなしで 200（CI のデプロイの確認が通る） |

## 6. パスワードを変える（spec FR-016、research.md R3 案A）

人が行う。パスワードは、コマンドの引数・シェルの履歴・ファイルに残さない。手元と EC2 で同じ手順を使う。違うのは `docker compose` の後ろだけ。

| 場所 | `docker compose` の後ろに付けるもの |
|---|---|
| 手元 | なし（`compose.yaml`） |
| EC2 | `-f compose.prod.yaml` |

**ハッシュをシェルのコマンドに書かない。** ハッシュには `$` が含まれる（`$2y$10$…`）。ダブルクォートの中に書くと、シェルが `$2`・`$10` などを変数として展開し、壊れたハッシュが保存される
（2026-12-07 に手元で起きた。`{bcrypt}y0r5…` の62文字が保存され、ログインできなくなった）。そのため、psql の中に入ってから UPDATE する（シェルを通さない）。

1. 新しいパスワード（12〜64文字、半角の英数字と記号だけ。ほかのサービスで使っていないもの。ADR 0015 の守る条件 2）を決める。
2. BCrypt のハッシュを作る（プロンプトで2回、パスワードを入力する）。

   ```bash
   docker run --rm -it httpd:2.4 htpasswd -nBC 10 ""
   ```

   出力は `ユーザー名:ハッシュ` の形。ユーザー名を空にしているので、`:$2y$10$…` と出る。
   **先頭の `ユーザー名:`（ここでは `:` だけ）を取り除いた残り**（`$2y$10$` で始まる60文字）がハッシュ。
3. psql に入る。ユーザー名と DB 名は、コンテナの中の環境変数（`POSTGRES_USER`・`POSTGRES_DB`）を使う。
   シングルクォートで囲んで、手元のシェルではなくコンテナの中で展開させる（手元のシェルに `DB_USERNAME` などがないと、`-U` と `-d` が空になり、`role "root" does not exist` になる）。

   ```bash
   docker compose exec db sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
   ```

   EC2 では `docker compose -f compose.prod.yaml exec db sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'`。
4. psql の中で、次を1行ずつ入力する。`<2のハッシュ>` と `<ログインID>` を置き換える。値は**シングルクォート**で囲む（psql はシングルクォートの中の `$` を展開しない）。

   ```sql
   BEGIN;
   UPDATE staff SET password_hash = '{bcrypt}<2のハッシュ>' WHERE login_id = '<ログインID>';
   SELECT login_id, left(password_hash, 12), length(password_hash) FROM staff WHERE login_id = '<ログインID>';
   ```

   次の3つがそろっていることを確かめる。

   | 確かめること | 期待する値 | 違ったら |
   |---|---|---|
   | UPDATE の結果 | `UPDATE 1` | `UPDATE 0` はログインIDが違う |
   | `left` | `{bcrypt}$2y$` | ハッシュの写し間違い（`:` が残っている、`$` が消えている など） |
   | `length` | `68`（`{bcrypt}` の8文字 ＋ ハッシュの60文字） | 同上 |

   そろっていれば `COMMIT;`、違っていれば `ROLLBACK;`（書き換える前に戻る）を入力する。最後に `\q` で psql を出る。
5. 新しいパスワードでログインでき、古いパスワードでは「ログインIDまたはパスワードが正しくありません」になることを確かめる。再起動は要らない。

- パスワードを変えても、ログイン中のセッションは残る（変える前にログインした画面は、そのまま使える）。**漏れた疑いでパスワードを変えるときは、再起動してログイン中のセッションを消す**（セッションは Tomcat のメモリにあるので、再起動で消える）。
  EC2 では `docker compose -f compose.prod.yaml restart app`。

- `.env` の `APP_INITIAL_STAFF_PASSWORD` は、担当者がいれば使われない。書き換えても、パスワードは変わらない（spec FR-014）。

## 7. EC2 へのデプロイの前に（spec の Assumptions）

**認証を入れた版をマージする前に**、人が行う。足さずにマージすると、デプロイのあとに起動が止まり、CI のデプロイのジョブの health の確認が失敗する。

1. EC2 の `.env` に、`APP_INITIAL_STAFF_LOGIN_ID`・`APP_INITIAL_STAFF_NAME`・`APP_INITIAL_STAFF_PASSWORD` を足す（ADR 0015 の守る条件 2 のとおり、使い回さないパスワード）。
2. マージしてデプロイしたあと、ログに「最初の担当者を作りました」が出たこと、ログインできることを確かめる。
3. 確かめたら、EC2 の `.env` から `APP_INITIAL_STAFF_PASSWORD` を消してよい（担当者がいれば使われない。平文のパスワードをサーバーに残さないため）。
   消したあと、アプリのコンテナを作り直して、起動することを確かめる（EC2 で今動いているイメージのタグを使う）。

   ```bash
   IMAGE_TAG=<動いているタグ> docker compose -f compose.prod.yaml up -d
   ```

   `docker compose restart` や EC2 のインスタンスの再起動では、`.env` を読み直さない（値はコンテナを作るときに入り、`restart: unless-stopped` で前の値のまま立ち上がる）。
   それでは、値がない状態を確かめたことにならない。コンテナの中の `APP_INITIAL_STAFF_PASSWORD` の長さが0であることも確かめる。

## 8. テスト

- `./mvnw verify`：バックエンドのテスト（ログイン・CSRF・401・403・最初の担当者・担当者名の自動の記録）とカバレッジ。
- `cd frontend && npm test`：画面のテスト（ログインの画面、期限切れ、担当者名の入力欄がないこと）。
- テストの担当者の値は、`TestcontainersConfiguration` が渡す（research.md R5 案A）。
