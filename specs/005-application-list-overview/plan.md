# 実装計画：申込の一覧の、状態ごとの件数と自分の担当の絞り込み

**Branch**: `feature/application-list-overview` | **Date**: 2026-12-11 | **Spec**: [spec.md](spec.md)

**Input**: `specs/005-application-list-overview/spec.md` の機能仕様

**この計画の位置づけ**: 技術の前提は `docs/adr/` の ADR と、003・004 の計画に従う（research.md R1）。**新しく決める必要があることだけ**を [research.md](research.md) に書いた。

- **【決めてほしい】**（R2〜R4）：spec の「plan への引き継ぎ」の3つ。**2026-12-11 に、ユーザーが R2 案C・R3 案A・R4 案A に決めた**（下の「人が決めたこと」）。
- **【提案】**（R5〜R10）：AI の案。同じ日に、ユーザーがそのままでよいとした。

## 概要

申込の一覧の上に、すべての申込の状態ごとの件数を出す（US1）。一覧に、ログイン中の担当者が一度でも状態の変更・差し戻しをした申込だけを見る絞り込みを足す（US2）。

- 件数は、別の API（`GET /api/card-applications/status-counts`）で返し、画面は一覧と並べて呼ぶ。一覧に戻るたびに件数も取り直す（R2 案C）。
- 自分の担当は、一覧の API にパラメーター `mine` を足し、変更履歴の `staff_id` とログイン中の担当者の ID を比べて絞り込む（R3 案A・R5）。
- 表は変えない。索引も足さない（R4 案A）。かわりに、履歴1万行での速さを別に測る手順を用意し、索引を足す条件と SQL の下書きを残す（R4-1・R4-2）。
- 画面は、件数のリストと「担当」の選ぶ欄を足す。条件は今の `listQuery` で保ち、URL には残さない（R7・R8、spec FR-014）。

## 技術の前提（Technical Context）

| 項目 | 内容 | 根拠 |
|---|---|---|
| 言語／バージョン | Java 25、TypeScript（7.0 と 6.0 の互換を並べて入れている。ADR 0017）、Node.js 24 | これまでと同じ（R1） |
| 主なフレームワーク | Spring Boot 4.1 系（Web MVC・`JdbcClient`）、Spring Security、React 19.3.1 | ADR 0001・0014 |
| 追加する依存ライブラリ | なし | R1 |
| 保存 | PostgreSQL 18.6。表・列・索引は変えない（R3・R4 が案A のとき） | R3・R4 |
| テスト | JUnit 5 ＋ AssertJ、`@SpringBootTest` ＋ MockMvc ＋ `spring-security-test` ＋ Testcontainers（API）、Vitest（画面）。E2E は足さない | R9・R10 |
| カバレッジ | 行・分岐とも90%以上。新しい除外はない | 原則II、ADR 0006 |
| 動く場所 | 開発：WSL2 の devcontainer。本番：EC2 上の docker compose | ADR 0004・0009、docs/devcontainer-rebuild.md |
| 種類 | Web アプリ。API を1つ足し（件数）、一覧の API にパラメーターを1つ足す。1 jar | 原則V |
| 性能の目標 | 申込100件で、件数と一覧（自分の担当を含む）が1秒以内 | spec SC-004 |
| 制約 | 今の一覧の動きとテストを変えない。条件を URL に残さない。担当者の値をリクエストから受け取らない | spec FR-012〜FR-014、SC-005 |
| 規模 | API 1つ＋パラメーター1つ、画面の部品2つ（件数・担当の欄）、担当者は今1人 | spec |

NEEDS CLARIFICATION はない（spec の clarify で決まった）。plan で決めることは R2〜R4 の3つで、人が決める。

## Constitution Check

*Phase 0 の前に確認し、Phase 1 の設計のあとに再確認した。*

| 原則 | 確認すること | 結果（設計前） | 結果（設計後） |
|---|---|---|---|
| I. TDD必須 | テストを先に書く順で進められるか | OK：件数・自分の担当とも、API のテストを先に書ける | OK：リポジトリ → サービス → コントローラー → 画面の順に、どれもテストを先に書ける（下の「実装の順番」） |
| II. カバレッジ90% | 計測できる構成か | OK：ADR 0006 の設定のまま | OK：件数の失敗の表示、`mine` の 400、0件の状態に、それぞれテストを書く。新しい除外はない |
| III. 金額は BigDecimal | 金額を扱うか | 対象外：件数だけで、金額を扱わない | 対象外のまま |
| IV. ダミーだけ | 本物の個人情報を使わないか | OK：担当者名・氏名は架空の値 | OK：2人目の担当者も架空（R9）。件数の API は個人情報を返さない |
| V. API・1リポジトリ・1jar | 構成が変わらないか | OK | OK：画面と API は API だけでつなぐ |
| VI. 変更は PR | PR で入れるか | OK | OK：PR の前にスキル② |
| VII. 秘密情報をコミットしない | パスワードなどを入れないか | OK：新しい秘密の値はない | OK：2人目のテストの担当者のパスワードのハッシュも、テストの中だけの架空の値 |
| VIII. MVP の範囲外は作らない | 作りすぎていないか | OK：担当の割り当て・URL・グラフは作らない（spec Assumptions） | OK：索引も、効果が測れるまで足さない（R4 案A のとき）。E2E も足さない（R10） |
| IX. 日本語 | 文書は日本語か | OK | OK |

違反はない。Complexity Tracking は空。

## プロジェクトの構成

### 文書（この機能）

```text
specs/005-application-list-overview/
├── spec.md
├── plan.md              # この文書
├── research.md          # R1〜R10（R2〜R4 は【決めてほしい】）
├── data-model.md        # 使う列、サーバーと画面の型、「自分の担当」の決まり
├── quickstart.md        # 自動のテストと、手での確かめ方
├── contracts/
│   └── card-application-api-changes.md  # 件数の API、一覧の mine
├── checklists/requirements.md
└── tasks.md             # /speckit-tasks で作る
```

### ソースコード（変えるもの・足すもの）

```text
src/main/java/com/example/cardpayment/cardapplication/
├── domain/        StatusCount（新しく作る）
├── repository/    CardApplicationRepository（countByStatus を足す。search に担当者 ID の条件を足す）
├── service/       CardApplicationService（statusCounts を足す。search に担当者 ID を渡す）
└── web/           CardApplicationController（GET /status-counts を足す。一覧に mine を足し、LoggedInStaff から ID を取る）、
                   StatusCountsResponse（新しく作る）
src/test/java/com/example/cardpayment/cardapplication/
├── repository/…   件数（0件の状態を含む）、担当者 ID の絞り込み（004 より前の行、重ならないこと）
├── web/…          件数の API、mine の API（2人の担当者、組み合わせ、400、401）。今の一覧のテストは変えない
└── StaffFilterPerformanceTest  履歴1万行での速さ。-Dperf=true のときだけ動く（R4-1）
frontend/src/features/application/
├── api.ts・types.ts           statusCounts を足す。list と ListQuery に mine を足す
├── StatusCounts.tsx（新しく作る）  件数のリスト（読み込み中・失敗の表示を含む）
├── ApplicationList.tsx        件数を出す。「担当」の選ぶ欄を足す
├── ApplicationPage.tsx        listQuery は変えない（mine は省略できる値。ないときは「すべての担当」。data-model.md 3）
└── *.test.tsx                 件数、担当の欄、条件の保ち方（タブを押したとき・一覧に戻ったとき）
specs/003-card-application/   spec・contracts に、005 で足したもの（件数の API、mine）への参照を足す（実装の PR で）
```

移行（`db/migration`）は足さない。索引が要るようになったときの SQL の下書きは research.md R4-2。
`docs/sprint-plan.md` のバックログに、索引を足す条件を1行足す。

**Structure Decision**: 今のパッケージの分け方（機能ごとに `domain`・`repository`・`service`・`web`）のまま、申込管理（`cardapplication`）の中に足す。新しいパッケージは作らない。

## 設計の要点

### US1 と US2 を別々に作れるようにする

- US1（件数）は、新しい API と新しい画面の部品だけで、今の一覧の API に手を入れない（R2 案C のとき）。
- US2（自分の担当）は、今の一覧の API にパラメーターを足す。件数の API には関係しない。
- どちらを先に作っても、もう片方なしでテストが通る。

### 今の一覧を変えない（spec FR-013、SC-005）

- 今の一覧のテスト（`CardApplicationApiTest`・`CardApplicationSearchApiTest`、画面の `ApplicationList*.test.tsx`・`ApplicationPage.test.tsx`）は、**期待値を変えない**。
  `mine` を省略したときの動きが今と同じであることを、この変えないテストで確かめる。
- 画面のテストで、API を呼んだ回数や URL を確かめているものは、件数の API の呼び出しが増えるので、モックを足す必要がある。期待値（一覧の中身）は変えない。

### 担当者の ID はサーバーが決める（spec FR-012）

コントローラーが `@AuthenticationPrincipal LoggedInStaff` から ID を取り、`mine=true` のときだけサービスに渡す。リクエストから担当者を受け取るパラメーターは作らない。

## 実装の順番（tasks.md への引き継ぎ）

1. **US1**：件数のリポジトリ（0件の状態を足す）→ サービス → API（テスト → 実装）→ 画面の件数の部品（読み込み中・失敗・読み上げ）→ 一覧に置く
   → 状態の変更・差し戻し・新規登録のあとに一覧へ戻ったとき、件数を取り直すことの確かめ（R2 の追加の指示）。
2. **US2**：リポジトリの担当者 ID の条件（2人の担当者、004 より前の行、重ならないこと）→ サービス → API の `mine`（400 を含む）→ 画面の「担当」の欄と条件の保ち方。
3. 履歴1万行での速さを測るテスト（R4-1）を作って流し、結果を research.md R4-3 に書く。
4. 003 の spec・contracts に、005 への参照を足す。
5. quickstart のとおりに手で確かめる。PR の前にスキル②。

## 人が決めたこと

2026-12-11 に、ユーザーが3つとも AI の推奨に決めた。

| # | 内容 | 決まった案 | 反映したところ |
|---|---|---|---|
| 1 | R2 件数と一覧を同じ時点で出すか | 案C：件数を別の API にし、時点のずれは許す。**一覧に戻ったとき（状態の変更・差し戻し・新規登録のあと）は件数も取り直し、それをテストで確かめる** | contracts 1、research.md R2、tasks |
| 2 | R3 004 より前の履歴の見分け方 | 案A：`staff_id` で比べる。NULL の行は自然に外れる | data-model.md 1・4、research.md R3 |
| 3 | R4 担当者で探すための索引 | 案A：足さない。**気づく仕組みとして、履歴1万行での速さを測る手順（ふだんの verify とは別）、索引を足す条件（履歴1万行を超えたか、1秒を超えたら、担当者の番号と申込番号を組にした索引）、SQL の下書きを残す** | research.md R4-1〜R4-3、quickstart.md 4、`docs/sprint-plan.md` のバックログ |

同じ日に、ユーザーが次も決めた。

- AI の案の R7（担当の選ぶ欄）・R9（2人目の担当者はテストの中で架空に作る）・R10（E2E は足さない）は、そのままでよい。
- tasks の各タスクには、何を満たしたら完了かを書く。US1（件数）を先に作れるように並べる。

## Complexity Tracking

違反はないので、書くことはない。
