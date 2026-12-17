# 実装計画：申込の詳細に出す審査の目安

**Branch**: `feature/screening-guide` | **Date**: 2026-12-17 | **Spec**: [spec.md](spec.md)

**Input**: `specs/006-screening-guide/spec.md` の機能仕様

**この計画の位置づけ**: 技術の前提は `docs/adr/` の ADR と、003〜005 の計画に従う（research.md R1）。**新しく決める必要があることだけ**を [research.md](research.md) に書いた。

- **【決めてほしい】**（R2・R3・R9）：**2026-12-17 に、ユーザーが R2 案B・R3 案A・R9 案A に決め、R3 の文の言い回しを直した**（下の「人が決めたこと」）。
- **【提案】**（R4〜R8）：AI の案。同じ日に、ユーザーがそのままでよいとした。

## 概要

申込に「希望する利用枠」「ほかの借入の毎月の返済額」「勤続年数」の3項目を足し、申込の詳細に「審査の目安」（よさそう・要注意・きびしい と理由の文）を出す。目安は参考で、状態は変えない。

- 3項目は、移行で NULL を許す列として足す。前からある申込は NULL のまま「未登録」と出し、目安は「出せない」にする（R4）。
- 目安は、4つの値だけを受け取る純粋な処理で出す。`BigDecimal` の掛け算・引き算・大小の比べだけで、割り算・丸めはしない（R5、spec FR-004・FR-007）。
- 目安は別の API（`GET /api/card-applications/{applicationNumber}/screening-guide`）で返し、画面は詳細と並べて呼ぶ（R2 案B）。
- 理由の文はサーバーが作り、画面はそのまま出す（R3 案A）。
- 画面は、詳細に「審査の目安」の区切りを足す。色は使わず、文字で段階と理由を出し、「参考であること」「決めるのは担当者」の2文をいつも出す（R7）。

## 技術の前提（Technical Context）

| 項目 | 内容 | 根拠 |
|---|---|---|
| 言語／バージョン | Java 25、TypeScript（7.0 と 6.0 の互換を並べて入れている。ADR 0017）、Node.js 24 | これまでと同じ（R1） |
| 主なフレームワーク | Spring Boot 4.2 系（Web MVC・`JdbcClient`）、Spring Security、React 19 | ADR 0001・0014 |
| 追加する依存ライブラリ | なし | R1 |
| 保存 | PostgreSQL 18。`card_application` に3列を足す（移行 V5）。目安は保存しない | R4、spec FR-001 |
| テスト | JUnit 5 ＋ AssertJ（目安の計算は DB なし）、`@SpringBootTest` ＋ MockMvc ＋ Testcontainers（API・移行）、Vitest（画面）。E2E は足さない | R5・R8 |
| カバレッジ | 行・分岐とも90%以上。新しい除外はない | 原則II、ADR 0006 |
| 動く場所 | 開発：WSL2 の devcontainer。本番：EC2 上の docker compose | ADR 0004・0009 |
| 種類 | Web アプリ。API を1つ足し（目安）、登録と詳細の API に3項目を足す。1 jar | 原則V |
| 性能の目標 | 申込の詳細（目安を含む）が1秒以内 | spec SC-006 |
| 制約 | 金額は `BigDecimal`、割り算・丸めなし。性別・国籍・年齢・氏名・電話番号・勤務先名を目安に使わない。目安で状態を変えない・操作を止めない | spec FR-004〜FR-008a |
| 規模 | API 1つ＋項目3つ、移行1つ、画面の部品1つ（目安）、登録のフォームと詳細の表示の変更 | spec |

NEEDS CLARIFICATION はない（spec の clarify で決まった）。plan で決めること（R2・R3・R9）は、2026-12-17 に人が決めた。

## Constitution Check

*Phase 0 の前に確認し、Phase 1 の設計のあとに再確認した。*

| 原則 | 確認すること | 結果（設計前） | 結果（設計後） |
|---|---|---|---|
| I. TDD必須 | テストを先に書く順で進められるか | OK：目安の決まりは spec の表がそのままテストの期待値になる | OK：目安の計算 → 移行 → 登録の入力チェック → 目安の API → 画面の順に、どれもテストを先に書ける（下の「実装の順番」） |
| II. カバレッジ90% | 計測できる構成か | OK：ADR 0006 の設定のまま | OK：計算の4つの条件と下げる分岐、未登録、API の 401・404、画面の読み込み中・失敗・未登録に、それぞれテストを書く。新しい除外はない |
| III. 金額は BigDecimal | 金額の型と端数 | OK：spec FR-004 (d)・FR-007 に端数が出ないことと丸めないことが書いてある | OK：金額の2列は `numeric`、サーバーは `BigDecimal`。掛け算・引き算・`compareTo` だけ（R5）。画面は金額を計算しない（R3 案A）。PR の前にスキル① |
| IV. ダミーだけ | 本物の個人情報を使わないか | OK：spec FR-012 | OK：例とテストの値は架空（contracts の例、quickstart の申込）。理由の文に氏名などを出さない（R3） |
| V. API・1リポジトリ・1jar | 構成が変わらないか | OK | OK：画面と API は API だけでつなぐ |
| VI. 変更は PR | PR で入れるか | OK | OK：PR の前にスキル② |
| VII. 秘密情報をコミットしない | 秘密の値を足すか | OK：足さない | OK |
| VIII. MVP の範囲外は作らない | 作りすぎていないか | OK：一覧への表示・保存・集計・自動の変更は作らない（spec Assumptions） | OK：色分けもしない（R7）。E2E も足さない（R8） |
| IX. 日本語 | 文書は日本語か | OK | OK |

違反はない。Complexity Tracking は空。

## プロジェクトの構成

### 文書（この機能）

```text
specs/006-screening-guide/
├── spec.md
├── plan.md              # この文書
├── research.md          # R1〜R9（R2・R3・R9 は人が決めた）
├── data-model.md        # 足す列、サーバーと画面の型、目安の決まり
├── quickstart.md        # 自動のテストと、手での確かめ方
├── contracts/
│   └── card-application-api-changes.md  # 登録・詳細に足す項目、目安の API
├── checklists/requirements.md
└── tasks.md             # /speckit-tasks で作る
```

### ソースコード（変えるもの・足すもの）

```text
src/main/resources/db/migration/
└── V5__screening_guide_fields.sql（新しく作る）  3列と制約（R4）
src/main/java/com/example/cardpayment/cardapplication/
├── domain/        ScreeningGuide・ScreeningLevel（新しく作る。4つの値から目安を出す純粋な処理。R5）、
│                  NewCardApplication・CardApplication（3項目を足す）
├── repository/    CardApplicationRepository（3列の保存と読み込み）
├── service/       CardApplicationService（screeningGuide を足す。申込を読み、なければ 404）
└── web/           CardApplicationRequest・CardApplicationInputValidator（3項目と R6 のメッセージ）、
                   CardApplicationDetailResponse（3項目）、
                   CardApplicationController（GET /{applicationNumber}/screening-guide を足す）、
                   ScreeningGuideResponse（新しく作る）
src/test/java/com/example/cardpayment/cardapplication/
├── domain/…       目安の計算（spec US1 場面5〜7、上限、SC-004）
├── repository/…   3列の保存・読み込み、移行の制約（SchemaMigrationTest）
└── web/…          登録の3項目の入力チェック、目安の API（4つの状態、未登録、401、404、状態と履歴が変わらないこと）
frontend/src/features/application/
├── api.ts・types.ts             screeningGuide を足す。登録と詳細の型に3項目を足す
├── ScreeningGuide.tsx（新しく作る）  目安の区切り（読み込み中・失敗・未登録・2文の表示）
├── ApplicationDetail.tsx        3項目の表示（「未登録」を含む）と、目安の区切りを置く
├── ApplicationForm.tsx          3項目の入力欄
└── *.test.tsx                   上のそれぞれ
frontend/src/shared/formatYen.ts  今あるものを使う（円の3桁区切り。変えない。2026-12-17 に案A で決定）
e2e/tests/api.ts                 登録のデータに3項目を足す（R8）
specs/003-card-application/      spec の Updated の行と、contracts 1・3 の注記（R9）
```

**Structure Decision**: 今のパッケージの分け方（機能ごとに `domain`・`repository`・`service`・`web`）のまま、申込管理（`cardapplication`）の中に足す。新しいパッケージは作らない。

## 設計の要点

### 目安は4つの値だけから出す（spec FR-008・FR-008a、SC-004）

目安の計算の処理は、年収・希望する利用枠・ほかの借入の毎月の返済額・勤続年数の4つだけを引数に取る。申込ごと渡さないので、氏名・生年月日・電話番号・勤務先名を使えない形になる。SC-004 は、これに加えて、除いた情報だけが違う2件の申込を API で比べるテストでも確かめる。

### 目安で状態を変えない（spec FR-005、SC-003）

目安の API は読むだけで、状態・version・変更履歴に触らない。状態を変える API と、その確かめの順番は変えない。目安の API を呼んだ前後で、詳細が同じであることをテストで確かめる。

### 今の動きを変えない（spec SC-007）

- 詳細・一覧・状態の変更・差し戻し・件数のテストは、期待値を変えない。
- 登録のテストとデータ（E2E を含む）は、3項目を足す。これは spec SC-007 で直してよいとしたもの。

## 実装の順番（tasks.md への引き継ぎ）

1. 目安の計算（domain）：spec US1 場面5〜7 の表と区切り、上限、勤続年数で下げる分岐、理由の文（テスト → 実装）。
2. 移行 V5 と、リポジトリの3列の保存・読み込み（移行の制約のテストを含む）。
3. 登録：入力チェックの3項目（R6）→ API → 画面の入力欄。詳細の返事と画面に3項目（「未登録」を含む）。今の登録のテストと E2E のデータに3項目を足す。
4. 目安の API（4つの状態、未登録、401、404、状態と履歴が変わらないこと、SC-004）。
5. 画面の目安の区切り（読み込み中・失敗・未登録・2文・読み上げ）と、詳細への配置。
6. 003 の spec・contracts の注記（R9）。
7. quickstart のとおりに手で確かめる。PR の前にスキル②（その中でスキル①）。

## 人が決めたこと

2026-12-17 に、ユーザーが3つとも AI のおすすめに決めた。

| # | 内容 | 決まった案 | 反映したところ |
|---|---|---|---|
| 1 | R2 目安をどの API で返すか | 案B：目安だけの API を足す（目安が失敗しても詳細と操作を出せる。状態の変更の返事を変えずに済む） | contracts 3、research.md R2 |
| 2 | R3 理由の文をどこで作るか、文の言い回し | 案A：サーバーが文を作る。**文は、数字をかっこに入れる形にユーザーが直した**（例：「希望する利用枠（800,000円）は、返済に回せる額（2,760,000円）の5分の1を超え、3分の1以下です。」） | research.md R3 の表、contracts 3 |
| 3 | R9 003 の spec に Updated の行を足す時期 | 案A：実装の PR で足す（文書とコードを同じ PR で変える。spec Assumptions の「plan で行う」も、これに合わせて直した） | research.md R9、tasks |

同じ日に、ユーザーが次も決めた。

- AI の案の R4〜R8（3列は空のままでよい列にする、「未登録」の表示、色で分けない、入力チェックのメッセージ、今のテストへの影響）は、そのままでよい。
- tasks の各タスクには、何を満たしたら完了かを書く。目安の計算（サーバー）を先に作れるように並べる。

## Complexity Tracking

違反はないので、書くことはない。
