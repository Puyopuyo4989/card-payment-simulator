# データモデル：申込の一覧の、状態ごとの件数と自分の担当の絞り込み

**Feature**: [spec.md](spec.md) | **Research**: [research.md](research.md)

> research.md の R2〜R4 は**まだ決まっていない**。この文書は推奨の案（R2 案C・R3 案A・R4 案A）で仮に書いてある。

## 1. 表

**表は変えない。移行（Flyway の V5）は足さない**（R3 案A・R4 案A のとき）。

使う表と列（003 data-model.md 1、004 data-model.md 1）：

| 表 | 列 | この機能での使い方 |
|---|---|---|
| `card_application` | `status` | 状態ごとの件数を数える（`GROUP BY status`） |
| `card_application_status_history` | `application_number` | 申込ごとに、自分の履歴があるかを探す（今の索引を使う。R4） |
| `card_application_status_history` | `staff_id` | ログイン中の担当者の ID と比べる。NULL（004 より前の行）は等しくならないので、自分の担当にならない（R3） |
| `card_application_status_history` | `staff_name` | **使わない**（spec FR-008。名前の文字では判定しない） |

R4 で案B・C に決まったときは、`V5__status_history_staff_id_index.sql` で索引を足す（列と行は変えない）。

## 2. 型（サーバー）

| 型 | 種類 | 中身 | 使うところ |
|---|---|---|---|
| `StatusCount` | 新しく作る（record） | `status`（`ApplicationStatus`）、`count`（`long`） | 件数の API の1項目 |
| `StatusCounts`（またはリスト） | 新しく作る | 4つの `StatusCount`。状態が進む順。0件の状態も入れる | リポジトリ → サービス → コントローラー |
| `CardApplicationSearchResult` | 今のまま | 変えない | 一覧 |
| 一覧の検索の条件 | 引数を足す | 今の `status`・`keyword`・`page` に、`Optional<Long>` の「自分の担当の担当者 ID」を足す（空ならすべての担当） | `CardApplicationService.search`・`CardApplicationRepository.search` |

- 件数の `count` は件数で、金額ではない（constitution 原則III の対象外）。
- 自分の担当の担当者 ID は、コントローラーが `LoggedInStaff` から取り出して渡す。リクエストから受け取らない（spec FR-012）。

## 3. 型（画面）

| 型 | 変え方 |
|---|---|
| `ListQuery` | `mine: boolean` を足す。最初は `false` |
| `StatusCount`（新しく作る） | `{ status: ApplicationStatus; count: number }` |
| 件数の API の結果 | 成功・失敗・ログインしていない（`unauthorized`）の3つ。今の `ApiOutcome` の形に合わせる |

## 4. 「自分の担当」の決まり（spec FR-007・FR-008）

ある申込が、ログイン中の担当者 S の「自分の担当」になるのは、次を満たすときだけ。

- その申込の変更履歴に、`staff_id = S の ID` の行が1行以上ある。

次のときは、自分の担当にならない。

- 履歴が0行（登録しただけ）。
- 履歴が `staff_id` NULL の行（004 より前）だけ。`staff_name` が S の名前と同じでもならない。
- 履歴がほかの担当者の行だけ。

1件の申込が、2人以上の担当者の「自分の担当」になることがある（spec FR-007）。
