# API契約：申込管理の担当者のログイン

**状態**: 採用（2026-12-03）。research.md の R6 案A（ユーザーが決定）と提案（R8・R9・R14）で書いている。
**項目の意味とチェックのルール**: [data-model.md](../data-model.md) を参照。
**これまでの機能とそろえたこと**: エラーの形（RFC 9457 ＋ `errors[]`、`type` は `about:blank`）は 003 の contracts と同じ。

【2026-12-15 に変更】`instance`（呼ばれたパス）はなくなった。RFC 9457 の `instance` は「その1回のエラーを見分ける URI」で、
呼ばれたパスを入れるのは RFC と合わず、Spring Framework 7.1 も付けなくなったため。003 とそろえて、401・403 とログインのエラーからも外した（[ADR 0020](../../../docs/adr/0020-エラーの返事にinstanceを付けない.md)）。

- 例の値は、すべて架空のもの（spec の Assumptions、constitution 原則IV）。パスワードの例は書かない。
- 申込管理の API（`/api/card-applications/**`）の変わるところは、[card-application-api-changes.md](card-application-api-changes.md) に書く。

---

## 共通

### ログインが要るもの・要らないもの（research.md R14）

| パス | ログイン | CSRF のトークン |
|---|---|---|
| `POST /api/auth/login` | 要らない | 要る |
| `POST /api/auth/logout` | 要らない（していなくても 204） | 要る |
| `GET /api/auth/me` | 要る | ― |
| `/api/card-applications/**` | 要る | `POST` は要る |
| `POST /api/installment-simulations`・`POST /api/revolving-simulations` | 要らない | 要らない（research.md R6 案A） |
| `GET /actuator/health`、`/error`、静的なファイル（`/`・`/index.html`・`/assets/**` など） | 要らない | ― |
| 上のどれでもないもの | 要る | `POST` などは要る |

### CSRF のトークン（research.md R9）

- サーバーは、Cookie `XSRF-TOKEN`（`HttpOnly` なし。画面の JavaScript が読む）でトークンを渡す。
- 画面は、CSRF のトークンが要るリクエストに、ヘッダー `X-XSRF-TOKEN` でその値を付ける。
- ログインに成功したとき、トークンは付け替わる（Cookie `XSRF-TOKEN` が新しい値で届く）。画面は、送るたびに Cookie を読み直す。
- 最初のトークンは、画面が `GET /api/auth/me` を呼んだときに届く（401 のときも届く）。

### ログインしていないとき（401）

申込管理の API と `GET /api/auth/me` を、ログインせずに（ログアウトのあと・期限切れのあとも）呼んだとき。

```json
{
  "type": "about:blank",
  "title": "ログインが必要です",
  "status": 401,
  "detail": "ログインしてから、もう一度操作してください"
}
```

- 画面へのリダイレクト（302）はしない（spec FR-003）。
- 期限切れと、最初からログインしていないことは区別しない（research.md R9）。

### CSRF のトークンがない・合わないとき（403）

```json
{
  "type": "about:blank",
  "title": "画面を開き直してから、もう一度操作してください",
  "status": 403
}
```

- ログインしていない人が、トークンなしで申込管理の `POST` を送ったときは、403 になる（CSRF の確かめが先）。どちらにしても、変更は行わない。

---

## 1. ログインする（US1）

```text
POST /api/auth/login
Content-Type: application/x-www-form-urlencoded
X-XSRF-TOKEN: <Cookie XSRF-TOKEN の値>
```

### リクエスト

| 項目 | 必須 | 内容 |
|---|---|---|
| `loginId` | ○ | ログインID。前後の空白は取り除く |
| `password` | ○ | パスワード。空白を取り除かない |

### レスポンス：成功（200 OK）

```json
{ "loginId": "test-staff-a", "staffName": "テスト 担当A" }
```

- セッション ID が付け替わり（spec FR-010）、新しい Cookie `JSESSIONID` と `XSRF-TOKEN` が届く。

### レスポンス：未入力（400）

`errors[].field` は `loginId` → `password` の順。

```json
{
  "type": "about:blank",
  "title": "入力に誤りがあります",
  "status": 400,
  "errors": [
    { "field": "loginId", "message": "ログインIDを入力してください" },
    { "field": "password", "message": "パスワードを入力してください" }
  ]
}
```

### レスポンス：ログインできない（401）

ログインIDがない、パスワードが違う、パスワードが64文字を超える、のどれでも同じ（spec FR-005）。

```json
{
  "type": "about:blank",
  "title": "ログインIDまたはパスワードが正しくありません",
  "status": 401
}
```

---

## 2. ログアウトする（US3）

```text
POST /api/auth/logout
X-XSRF-TOKEN: <Cookie XSRF-TOKEN の値>
```

### レスポンス：成功（204 No Content）

- セッションを消し、Cookie `JSESSIONID` を消す。ログインしていなくても 204。

---

## 3. ログイン中の担当者（US1）

```text
GET /api/auth/me
```

### レスポンス：ログインしている（200 OK）

```json
{ "loginId": "test-staff-a", "staffName": "テスト 担当A" }
```

### レスポンス：ログインしていない（401）

「共通」の 401 と同じ。

---

## 4. 作らないもの

- 担当者の登録・変更・削除、パスワードの変更・再設定（spec FR-016）。
- ログインの回数制限（spec の Assumptions）。
- 役割・権限の一覧（spec FR-017）。
