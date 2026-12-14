# API の契約（変わるところ）：申込の一覧の、状態ごとの件数と自分の担当の絞り込み

**Feature**: [spec.md](../spec.md) | **Research**: [research.md](../research.md)

> research.md の R2 は案C（件数を別の API にする）に決まった（2026-12-11、ユーザー）。

共通の決まり（状態の値・エラーの形・ログインが要ること・401）は、[003 の契約](../../003-card-application/contracts/card-application-api.md) の「共通」と、
[004 の契約](../../004-staff-auth/contracts/auth-api.md) のとおり。どちらも GET なので、CSRF のトークンは要らない。

## 1. 状態ごとの件数（新しく作る。US1）

```text
GET /api/card-applications/status-counts
```

パラメーターはない。すべての申込を数える（spec FR-002）。

### レスポンス：成功（200 OK）

4つの状態を、状態が進む順で返す。0件の状態も入れる（spec FR-004）。

```json
{
  "counts": [
    { "status": "APPLIED", "count": 3 },
    { "status": "UNDER_REVIEW", "count": 5 },
    { "status": "APPROVED", "count": 2 },
    { "status": "REJECTED", "count": 0 }
  ]
}
```

### レスポンス：ログインしていない（401）

004 の契約と同じ。

## 2. 申込の一覧（パラメーターを足す。US2）

003 の契約の 2・6 の一覧に、パラメーター `mine` を足す。**応答の形は変えない。**

```text
GET /api/card-applications?mine=true
GET /api/card-applications?mine=true&status=UNDER_REVIEW&keyword=タロウ&page=1
```

| パラメーター | 必須 | 内容 |
|---|---|---|
| `mine` | － | `true` なら、ログイン中の担当者が一度でも状態の変更・差し戻しをした申込だけ（spec FR-007・FR-008）。省略・空・`false` なら、すべての担当（今と同じ） |

- 担当者は、サーバーがログイン中の担当者から決める。担当者を指定するパラメーターはない（spec FR-012）。
- `status`・`keyword`・`page` と組み合わせたときは、すべての条件に合う申込だけを返す（spec FR-009）。`totalItems`・`totalPages` も、その条件で数える。
- 並び順とページ分けは今と同じ（spec FR-010）。同じ申込は1回だけ返す。

### レスポンス：入力エラー（400）に足すもの

| 項目 | 当てはまる場合 | メッセージ |
|---|---|---|
| `mine` | `true`・`false`・空のどれでもない | 担当は true か false を指定してください |

ほかの項目の誤りといっしょのときは、`errors[]` を `status` → `keyword` → `page` → `mine` の順に並べる（今のコントローラーの確かめる順に、`mine` を最後に足す）。

## 3. 変えないもの

- 一覧の応答の形（`items`・`page`・`totalPages`・`totalItems`）と、今のパラメーター（`status`・`keyword`・`page`）の意味とメッセージ。
- 詳細・登録・状態の変更・差し戻しの API。
