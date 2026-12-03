# データモデル（Phase 1）：申込管理の担当者のログイン

**Date**: 2026-12-03 | **Spec**: [spec.md](spec.md) | **Research**: [research.md](research.md)

この文書は、research.md の R2 案A・R3 案A・R4 案A・R5 案A・R6 案A（2026-12-03 にユーザーが決定）で書いている。

## 1. 表（Flyway の `V4__staff.sql`）

V1〜V3 は適用済みなので書き換えない（ADR 0011）。

### 1.1 担当者 `staff`（新しく作る）

| 列 | 型 | 制約 | 意味 |
|---|---|---|---|
| `id` | `bigint` | `GENERATED ALWAYS AS IDENTITY PRIMARY KEY` | 担当者の ID。画面と API には出さない |
| `login_id` | `varchar(50)` | `NOT NULL UNIQUE`、`CHECK (login_id ~ '^[A-Za-z0-9._-]{1,50}$')` | ログインID（spec FR-015）。大文字・小文字を区別する |
| `staff_name` | `varchar(50)` | `NOT NULL`、`CHECK (length(staff_name) BETWEEN 1 AND 50)` | 担当者名（spec FR-015）。前後の空白を取り除いた値 |
| `password_hash` | `varchar(100)` | `NOT NULL` | `{bcrypt}` ＋ BCrypt のハッシュ（research.md R4）。パスワードそのものは持たない（spec FR-012） |
| `created_at` | `timestamptz` | `NOT NULL` | 作った日時 |

- 行を作るのは、起動のときの最初の担当者だけ（3）。この機能のコードは、行を変えも消しもしない（パスワードの書き換えは、人の手順。quickstart.md 6）。
- `password_hash` の長さ：`{bcrypt}`（8文字）＋ BCrypt（60文字）＝ 68 文字。方式を変えるときの余裕を見て 100 にする。

### 1.2 状態の変更履歴 `card_application_status_history`（列を1つ足す）

| 列 | 型 | 制約 | 意味 |
|---|---|---|---|
| `staff_id`（足す） | `bigint` | `NULL` を許す、`REFERENCES staff (id)` | 操作した担当者（research.md R2 案A）。この機能の前の行は `NULL`（自己申告） |
| `staff_name`（今のまま） | `varchar(50)` | `NOT NULL` | この機能のあとは、操作したときのログイン中の担当者名の写し。前の行は自己申告の名前のまま（spec FR-020） |

- 既存の行は書き換えない（`staff_id` は `NULL` で足される）。
- 外部キーは `ON DELETE` を指定しない（既定の `NO ACTION`）。変更履歴がある担当者の行は消せない（research.md R3）。
- `staff_id` の索引は作らない（担当者ごとに履歴を探す画面はない）。

## 2. 担当者（ドメイン）

| 型 | 中身 | 使うところ |
|---|---|---|
| `Staff` | `id`・`loginId`・`staffName`・`passwordHash` | 担当者の表の1行。`toString` で `passwordHash` を出さない |
| `LoggedInStaff`（ログイン中の担当者） | `id`・`loginId`・`staffName` | セッションに置く。Spring Security の `UserDetails` の実装（`getPassword()` はログインのあとは消す） |
| `Operator`（操作した担当者） | `id`・`staffName` | 状態の変更と差し戻しに渡し、変更履歴の `staff_id`・`staff_name` にする |

- 今の `StatusHistoryEntry` の `staffName` に、`staffId`（`Long`。古い行は `null`）を足す。
- `CardApplication.changeStatus(to, staffName, …)`・`correct(staffName, …)` は、`staffName` の文字の代わりに `Operator` を受ける。
- サービスの `changeStatus`・`correct` も同じ。コントローラーは、リクエストではなく、ログイン中の担当者（`@AuthenticationPrincipal`）から `Operator` を作る（spec FR-018・FR-019）。

## 3. 最初の担当者の値（`app.initial-staff.*`）

起動のときに、担当者の表が0行のときだけ確かめる（spec FR-014・FR-015）。1行以上あるときは、値を読まない。

| 項目 | プロパティ／環境変数 | 確かめること（前から順に） | 誤りのときのログ（値は出さない） |
|---|---|---|---|
| ログインID | `app.initial-staff.login-id`／`APP_INITIAL_STAFF_LOGIN_ID` | 前後の空白を取り除く → 空なら「ない」 → 半角英数字と `.`・`_`・`-` だけで1〜50文字 | 「APP_INITIAL_STAFF_LOGIN_ID がありません」／「APP_INITIAL_STAFF_LOGIN_ID は半角英数字と . _ - だけで、50文字以内にしてください」 |
| 担当者名 | `app.initial-staff.name`／`APP_INITIAL_STAFF_NAME` | 前後の空白（全角も）を取り除く → 空なら「ない」 → 50文字以内（コードポイント） | 「APP_INITIAL_STAFF_NAME がありません」／「APP_INITIAL_STAFF_NAME は50文字以内にしてください」 |
| パスワード | `app.initial-staff.password`／`APP_INITIAL_STAFF_PASSWORD` | 空白を取り除かない → 空なら「ない」 → 半角の英数字と記号（`!`〜`~`）だけ → 12〜64文字 | 「APP_INITIAL_STAFF_PASSWORD がありません」／「APP_INITIAL_STAFF_PASSWORD は半角の英数字と記号だけ（空白なし）にしてください」／「APP_INITIAL_STAFF_PASSWORD は12文字以上64文字以下にしてください」 |

- 誤りは、3項目まとめて1つの例外で出し、起動を止める（どれを直せばよいかが一度で分かるように）。
- パスワードの条件「半角の英数字と記号だけ」は research.md R4 案A（spec FR-015 に足した。2026-12-03）。
- 作ったときは「最初の担当者を作りました」とだけログに出す（ログインID・名前は出さない）。

## 4. ログインの入力

| 項目 | 名前（フォーム） | 確かめること | 応答 |
|---|---|---|---|
| ログインID | `loginId` | 前後の空白を取り除く。空なら未入力 | 未入力：400、`errors[]` に「ログインIDを入力してください」 |
| パスワード | `password` | 空白を取り除かない。空なら未入力。空白だけも未入力（spec US1-4） | 未入力：400、`errors[]` に「パスワードを入力してください」 |

- 未入力がなければ照合する。ログインIDがない、パスワードが違う、パスワードが64文字を超える（照合しない。research.md R4）は、すべて 401 と
  「ログインIDまたはパスワードが正しくありません」（spec FR-005）。
- `errors[]` の順番は `loginId` → `password`。メッセージに入力の値を入れない。

## 5. ログイン（セッション）

| 項目 | 値 | 根拠 |
|---|---|---|
| 置き場所 | Tomcat のメモリ | research.md R7 |
| 期限 | 最後に使ってから30分（`server.servlet.session.timeout=30m`） | spec FR-008、research.md R12 |
| ログインしたとき | セッション ID を付け替える（Spring Security の既定 `changeSessionId`）。CSRF のトークンも付け替える | spec FR-010、research.md R8 |
| ログアウトしたとき | セッションを消す。Cookie `JSESSIONID` を消す | spec FR-007 |
| 同時ログイン | 数を制限しない | spec のエッジケース |
| Cookie | `HttpOnly`、`SameSite=Lax`、`Secure` なし | research.md R7、ADR 0015 |

## 6. 変わらないもの

- 申込の表（`card_application`）、否決の理由・差し戻しの理由の列と制約（V2・V3）、`version` による楽観ロック、409。
- 詳細の API の応答の `history[].staffName`（表示する名前）。`staffId` は応答に出さない（画面で使わない）。
