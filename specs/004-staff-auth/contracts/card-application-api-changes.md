# API契約の変更：カードの申込管理（004 のログインによる）

**状態**: 案（2026-12-03）。人がレビューして決めたら、実装の PR で
[003 の contracts](../../003-card-application/contracts/card-application-api.md) に書き込む（spec の Q3: A と同じく、実装の PR で直す）。

## 1. すべての申込管理の API に共通

- ログインが要る。ログインしていないときは 401（[auth-api.md](auth-api.md)「共通」）。今までの 400・404・409 より先に返す。
- `POST`（登録・状態の変更・差し戻し）は、CSRF のトークン（ヘッダー `X-XSRF-TOKEN`）が要る。ないときは 403。
- 003 の contracts の冒頭の「認証はない（ADR 0010）。担当者名は、リクエストに書かれた文字をそのまま保存する」は、
  「ログインが要る（ADR 0014）。担当者名は、ログイン中の担当者の名前を保存する」に変わる。

## 2. 状態を変える（003 contracts 4）

### リクエスト

| 項目 | 今 | 変わったあと |
|---|---|---|
| `toStatus` | ○ | ○（変わらない） |
| `staffName` | ○ 担当者名（自己申告） | **なくなる。** 送られても使わない（spec FR-019）。エラーにもしない |
| `rejectionReason` | `REJECTED` のときだけ | 変わらない |
| `version` | ○ | 変わらない |

```json
{
  "toStatus": "REJECTED",
  "rejectionReason": "テスト用の否決理由",
  "version": "1"
}
```

### 確かめる順番

ログイン（401）→ CSRF（403）→ JSON → 入力（400）→ 申込があるか（404）→ version（409）→ 遷移（400）→ 保存（0行なら 409）。

### 入力エラー（400）

- `errors[].field` は `toStatus` → `rejectionReason` → `version` の順（`staffName` がなくなる）。
- メッセージの一覧から「担当者名を入力してください」「担当者名は50文字以内で入力してください」がなくなる。

### 成功（200 OK）

- `history` の最後の行の `staffName` は、ログイン中の担当者の名前（spec FR-018）。

## 3. 差し戻す（003 contracts 7）

### リクエスト

| 項目 | 今 | 変わったあと |
|---|---|---|
| `staffName` | ○ 担当者名（自己申告） | **なくなる。** 送られても使わない（spec FR-019） |
| `correctionReason` | ○ | 変わらない |
| `version` | ○ | 変わらない |

- `errors[].field` は `correctionReason` → `version` の順。
- `history` の最後の行の `staffName` は、ログイン中の担当者の名前。

## 4. 変わらないもの

- 登録（contracts 1）・一覧（2・6）・詳細（3）のリクエストと応答の形。詳細の `history[].staffName` もそのまま（この機能の前の行は、自己申告の名前のまま。spec FR-020）。
- 404・409 の応答の形。
