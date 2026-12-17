---
description: "申込の詳細に出す審査の目安のタスク一覧"
---

# タスク：申込の詳細に出す審査の目安

**Input**: `specs/006-screening-guide/` の設計文書

**Prerequisites**: [plan.md](plan.md)、[spec.md](spec.md)、[research.md](research.md)、[data-model.md](data-model.md)、
[contracts/card-application-api-changes.md](contracts/card-application-api-changes.md)、[quickstart.md](quickstart.md)

**Tests**: constitution 原則I（TDD必須）により、すべての本番コードの前に、失敗するテストを書く。テストのタスクは、対応する実装のタスクより前に置いている。
進め方は Superpowers の test-driven-development に従う（ADR 0007）。

**red の決まり**（`docs/ai-review-log.md` #139 と、その下の「red はテスト1件ずつ見る」。人が決めたこと）：

- **コンパイルが通らないことだけで、red とみなさない。** 型・項目・メソッドを足すところは、コンパイルの失敗から始めてよい。
- そのあと、コンパイルを通す**最小の形**（項目だけ足す、中身のないメソッドで例外を投げる・null を返す、など）を作り、
  **テストを流して、新しいテストが1件ずつ、期待値の違いか例外で落ちること**を確かめてから、本当の実装を書く。
- 1件ずつの red を見られなかったテストは、その理由をタスクの下に書き、人に報告する。

**完了の条件**: 各タスクの「**完了の条件**」をすべて満たしたら、印（`[x]`）を付ける。
満たせないとき・plan と違う事実が分かったときは、印を付けずに作業を止め、人に報告する。

**Organization**: ユーザーストーリーは US1 の1つだけ。US1 の中を、**目安の計算（サーバー）を最初に作れる順**に分けた（2026-12-17 にユーザーが指示）。

| フェーズ | 内容 |
|---|---|
| Phase 1 | 始める前の確かめ（ブランチと、今の verify が通ること） |
| Phase 2 | Foundational：なし（ユーザーストーリーが1つなので、土台も US1 の中に置いた） |
| Phase 3 | US1 申込の詳細で審査の目安を見る（P1）🎯 MVP。3-A 目安の計算 → 3-B 3項目の保存 → 3-C 登録と詳細の API → 3-D 目安の API → 3-E 画面 |
| Phase 4 | 仕上げ：003 の文書、verify、手での確かめ、PR の前の確認 |

## 書き方：`[ID] [P?] [Story] 内容`

- **[P]**：並行して進められる（別のファイルで、終わっていないタスクに依存しない）
- **[Story]**：どのユーザーストーリーのタスクか（US1）

## パスの決まり

- `{main}` ＝ `src/main/java/com/example/cardpayment`、`{test}` ＝ `src/test/java/com/example/cardpayment`、`{ca}` ＝ `cardapplication`
- `{fe}` ＝ `frontend/src/features/application`。フロントのテストは対象のファイルの隣に `*.test.ts(x)` で置く

## 全タスクで守ること

- **作業を始める前と、コミットの前に、`git branch --show-current` が `feature/screening-guide` であることを確かめる**（CLAUDE.md）。
- **今のテストの期待値を変えない**（spec SC-007）。今のテストに手を入れてよいのは、次の3つだけ。期待値を変えたくなったら、作業を止めて人に報告する。
  (a) 申込を作るデータ（`NewCardApplication`・`CardApplication` の組み立て、登録のリクエスト、画面のモックの詳細）に3項目を足す、
  (b) 登録の入力の誤りのテストで、3項目が空だと誤りが増える分を、3項目に正しい値を入れて今の期待値のままにする、
  (c) 画面のテストに、目安の API（`screeningGuide`）のモックを足す。
- **金額は `BigDecimal`**。`double`・`float`・割り算（`divide`）・丸め（`setScale`・`RoundingMode`）を、目安の計算に使わない（spec FR-004 (d)・FR-007、constitution 原則III、ADR 0005）。
  画面は金額を計算しない（表示の整形だけ）。
- **目安の計算に、氏名（漢字・カナ）・生年月日（年齢）・電話番号・勤務先名を使わない。理由の文にも出さない**（spec FR-008）。
- **目安で状態・version・変更履歴を変えない。状態の変更・差し戻しの操作を止めない・隠さない・確認を足さない**（spec FR-005）。
- **文は spec・research.md・contracts の文を一字一句そのまま使う**（理由の文は research.md R3 の表、入力の誤りのメッセージは R6 の表、画面の2文と読み込みの文は R7）。テストの期待値も写す。
- **データは架空のものだけ**（spec FR-012、原則IV。例：氏名「テスト　タロウ」、担当者名「テスト 担当A」）。
- **範囲外は作らない**（原則VIII、spec Assumptions）：一覧への目安の表示、目安の保存・集計、目安を変更履歴に残すこと、目安による状態の自動の変更、目安の色分け（research.md R7）、
  3項目をあとから入れる・直す手段、E2E のテストを足すこと（research.md R8）。
- 色と部品は `tokens.css`・`index.css` の既存のものだけを使う。`styles/contrast.test.ts` を通す。
- `./mvnw verify` の前に、動かしているアプリ（`spring-boot:run`・`npm run dev`）を止める（CLAUDE.md）。
- `docs/sprint-plan.md` の「実績」の表と `docs/ai-review-log.md` には書き足さない（CLAUDE.md）。

---

## Phase 1: 始める前の確かめ

- [x] T001 ブランチが `feature/screening-guide` であること、`git status` に、コミットしていない変更がないことを確かめ、`./mvnw verify` を流す（場所：リポジトリの根）。
  **完了の条件**：verify が通った（テスト・カバレッジ・フォーマット・ESLint・Error Prone）。通らなければ、何もせずに止めて報告する。
  **結果（2026-12-17）**：verify が通った（1分44秒）。

---

## Phase 2: Foundational

ユーザーストーリーが US1 の1つだけなので、土台（表の3列など）も US1 の中に置いた。**このフェーズのタスクはない。**

---

## Phase 3: User Story 1 - 申込の詳細で審査の目安を見る (Priority: P1) 🎯 MVP

**Goal**: 申込に3項目（希望する利用枠・ほかの借入の毎月の返済額・勤続年数）を足し、申込の詳細に、審査の目安（3段階と理由の文）と、「参考であること」「決めるのは担当者」の2文を出す（spec FR-001〜FR-012）。

**Independent Test**: FR-004 の区切りに当たる架空の申込を登録して詳細を開き、決まりどおりの段階と理由が出ること、状態と変更履歴が変わらないこと、
3項目のない前からの申込では「未登録」と「目安を出せません」が出ることで確かめる。

### 3-A 目安の計算（サーバー。DB なし）— 最初に作る

- [x] T002 [US1] `{test}/{ca}/domain/ScreeningGuideTest.java` を書く（DB なしの JUnit。data-model.md 3）。
  型の形：目安の結果は record `ScreeningGuide(ScreeningLevel level, String reason)`。計算は、**4つの値だけを引数に取る**静的メソッド
  `ScreeningGuide.evaluate(BigDecimal annualIncome（万円）, BigDecimal desiredCreditLimit（万円）, BigDecimal otherMonthlyRepayment（円）, int yearsOfService)` とする。
  3項目が未登録のときの `NOT_AVAILABLE` は、このテストの対象外（T013・T015 のサービスで扱う）。テストの中身：
  (1) spec US1 場面5 の表：年収300・ほかの返済20000・利用枠 30／50／80／100 × 勤続年数 1 と 0 の8通り → 表の段階（よさそう・要注意／よさそう・要注意／要注意・要注意／きびしい・きびしい）、
  (2) spec US1 場面6 の区切り（勤続1年）：年収500・返済0・利用枠100 → `GOOD`、利用枠101 → `CAUTION`；年収300・返済0・利用枠100 → `CAUTION`、利用枠101 → `DIFFICULT`、
  (3) spec US1 場面7：年収0（利用枠1・勤続10）→ `DIFFICULT`；年収100・返済83334（年額1,000,008円 ≧ 1,000,000円）→ `DIFFICULT`；返済の年額が年収とちょうど同じ（年収120・返済100000）→ `DIFFICULT`（返済に回せる額 0円）、
  (4) 上限：年収9999・返済0・利用枠999・勤続0 と 80 → 勤続0 は `CAUTION`、勤続80 は `GOOD`；年収0・返済9999999・利用枠999 → `DIFFICULT`、
  (5) 理由の文（research.md R3 の表を一字一句）：5つの条件それぞれ1つずつ。例：年収300・返済20000・利用枠80・勤続3 →
  「希望する利用枠（800,000円）は、返済に回せる額（2,760,000円）の5分の1を超え、3分の1以下です。」。順1 のマイナスの例（年収100・返済100000 → 「返済に回せる額（−200,000円）は、0円以下です。」）と、0円の例（「返済に回せる額（0円）は、0円以下です。」）、
  (6) 勤続年数だけを 0 と 1〜80 で変えても、`DIFFICULT` かどうかが変わらない（spec FR-008a・SC-004）：(1)〜(4) の各組で、勤続0 と勤続1 の結果を比べる。
  **完了の条件**：(1)〜(6) のテストがある。期待値は spec と research.md R3 から写し、計算して作っていない。
  コンパイルの失敗のあと、`ScreeningLevel` と、例外を投げるだけの `evaluate` を置いてテストを流し、**(1)〜(6) が1件ずつ落ちる**ことを確かめた（red の決まり）。
  **結果（2026-12-17）**：
  - コンパイルが通らないことを確かめた。
  - 仮の `evaluate` は、例外を投げる形では Error Prone（`DoNotCallSuggester`）がコンパイルを止めた。そのため、`new ScreeningGuide(null, null)` を返す形にした。
  - テストは37件で、(1)〜(5) の24件が1件ずつ落ちた。
  - (6) の13件は、仮の形では両方とも「きびしい」でないため通ってしまい、red を見られなかった。そこで T003 のあとにミューテーションで確かめた。
    - 勤続0年で「よさそう」を「きびしい」にする誤り → 4件が落ちた
    - 勤続0年なら最初から「きびしい」にする誤り → 7件が落ちた
    - 勤続0年なら最初から「要注意」にする誤り → 6件が落ちた
    - 13件とも、どれかの誤りで落ちた。誤りの形は元に戻した。
- [x] T003 [US1] `{main}/{ca}/domain/ScreeningLevel.java`（`GOOD`・`CAUTION`・`DIFFICULT`・`NOT_AVAILABLE`）と `{main}/{ca}/domain/ScreeningGuide.java` の `evaluate` を実装する（data-model.md 3 の計算の決まり）。
  円にそろえる（× 10,000、× 12）→ 段階（順1〜4。上から最初に当てはまったもの）→ 勤続0年で `GOOD` だけを `CAUTION` に下げる → 理由の文、の順。
  金額の3桁区切りは、理由の文を作るこのクラスの中で行う（`BigDecimal` を整数のまま区切る。マイナスは「−」（U+2212）を前に付ける）。
  **完了の条件**：T002 が通る。`ScreeningGuide.java` に `double`・`float`・`divide`・`setScale`・`RoundingMode` がない（`grep` で確かめる）。`evaluate` の引数は4つだけで、申込ごと受け取らない。
  **結果（2026-12-17）**：
  - T002 の37件が通った。
  - grep で、`double`・`float`・`divide`・`setScale`・`RoundingMode` がないことを確かめた。
  - 3桁区切りは `DecimalFormat` を使わず（中で丸めの設定を持つため）、`toBigIntegerExact`（整数でなければ例外）で自分で区切った。
  - スキル①は、6つの確認とも通過だった。

### 3-B 3項目の保存（移行と、申込の型）

- [x] T004 [P] [US1] `{test}/{ca}/repository/SchemaMigrationTest.java` に足す（今のテストは変えない）：
  (1) Flyway が V5 を当てている、
  (2) 3列の範囲：`desired_credit_limit` は `numeric(3, 0)`・`BETWEEN 1 AND 999`（0 と 1000 は入らない、1 と 999 は入る）、
  `other_monthly_repayment` は `numeric(7, 0)`・`BETWEEN 0 AND 9999999`（-1 と 10000000 は入らない、0 と 9999999 は入る）、
  `years_of_service` は `smallint`・`BETWEEN 0 AND 80`（-1 と 81 は入らない、0 と 80 は入る）、
  (3) 3列とも NULL の行は入る（この機能より前の申込）、
  (4) 1列か2列だけ NULL の行は入らない（「3列とも NULL か、3列とも NULL でない」）。
  **完了の条件**：(1)〜(4) のテストがあり、V5 がない状態で、1件ずつ落ちることを確かめた。
  **結果（2026-12-17）**：新しく足した18件（V5・型・範囲の中3・範囲の外6・すべて NULL・一部だけ NULL 6）が、V5 がない状態で1件ずつ落ちた。今の41件は通った。
- [x] T005 [US1] `src/main/resources/db/migration/V5__screening_guide_fields.sql` を作る（data-model.md 1）。V2〜V4 は書き換えない（ADR 0011）。
  列のコメントに、単位（万円・円・年）と、NULL はこの機能より前の申込であることを書く。
  **完了の条件**：T004 が通る。今の `SchemaMigrationTest` のテストも、変えずに通る。
  **結果（2026-12-17）**：`SchemaMigrationTest` の59件が通った。制約には、あとで V6 から名前で変えられるよう、名前を付けた（V3 と同じ考え方）。
- [x] T006 [US1] 3項目の保存と読み込みのテストを、本番のコードより先に書く：
  `{test}/{ca}/repository/CardApplicationRepositoryTest.java` に (1) 3項目を入れて登録した申込を読むと、3項目が同じ値で返る（上限の 999・9999999・80 と、0 を含む）、
  (2) 3列が NULL の行（SQL で直接入れる。この機能より前の申込）を読むと、3項目が null で返り、ほかの項目は今までどおり返る、
  `{test}/{ca}/domain/CardApplicationTest.java` に (3) 状態の変更・差し戻しのあとも、3項目が同じ値のまま、を足す。
  **完了の条件**：(1)〜(3) のテストがあり、3項目が型にないためコンパイルが通らないことを確かめた（ここではまだ red とみなさない。T007 で1件ずつの red を見る）。
  **結果（2026-12-17）**：(1) は上限と下限の2件、(2) は1件、(3) は状態の変更と差し戻しの2件を足した。`CardApplicationTest` の組み立ての値に、(a) の範囲で3項目（80・20000・3）を足した。コンパイルが通らないことを確かめた。
- [x] T007 [US1] `{main}/{ca}/domain/NewCardApplication.java` と `{main}/{ca}/domain/CardApplication.java` に3項目を足す（コンパイルを通す最小の形）
  （`desiredCreditLimit`：`BigDecimal`（万円）、`otherMonthlyRepayment`：`BigDecimal`（円）、`yearsOfService`：`Integer`（年）。`CardApplication` では3つとも null になりうる）。
  この時点では、本番のコードで2つの型を組み立てるところ（リポジトリの読み込み、`CardApplication` の状態を変えたときの組み立て）は、3項目に null を渡すだけにする。保存の SQL も変えない。
  `toString` に3項目を出さない（今の決まりのまま）。
  今のテストで2つの型を組み立てているところ（`CardApplicationRepositoryTest`・`CardApplicationSearchRepositoryTest`・`MineSearchRepositoryTest`・`StatusCountRepositoryTest`・
  `CardApplicationTest`・`CardApplicationServiceTest`・`PersonalDataToStringTest` など）は、上の (a) の範囲で架空の値（例：利用枠 50・返済 0・勤続 3）を足す。
  **完了の条件**：`./mvnw test-compile` が通る。テストを流して、**T006 の (1)・(3) が1件ずつ、期待値の違いで落ちる**ことを確かめた（(2) は null を返すので、この時点で通ってよい。通ったことを書く）。
  今のテストの期待値を1つも変えていない。
  **結果（2026-12-17）**：
  - 仮の null は、リポジトリの読み込み・状態を変えたときの組み立てに加えて、登録の入力チェック（`CardApplicationInputValidator`）にも渡した（analyze の U1。2026-12-17 にユーザーが「実装のときに直す」と決めた）。
  - (1) の2件と (3) の2件が、1件ずつ期待値の違いで落ちた。(2) は null を返すので、この時点で通った。
  - 型を組み立てている今のテスト（tasks に書いたものと、`MineFilterApiTest`・`CardApplicationSearchApiTest`・`StatusCountsApiTest`・`SecurityConfigTest`・`SessionSettingsTest`）に、(a) の範囲で 50・0・3 を足した。期待値は変えていない。
- [x] T008 [US1] `{main}/{ca}/repository/CardApplicationRepository.java` の登録と読み込みに3列を足し、`CardApplication` の状態を変えたときの組み立て（`withStatus`）で3項目を引き継ぐ。
  **完了の条件**：T006 の (1)〜(3) が通る。今のリポジトリ・ドメインのテストは、期待値を変えずに通る。
  **結果（2026-12-17）**：リポジトリ・ドメイン・サービス・toString のテスト101件が通った。`./mvnw verify` も通った（1分5秒）。
  null の3項目でも保存できるよう、保存のパラメーターには型（NUMERIC・SMALLINT）を指定した。

### 3-C 登録と詳細の API に3項目を足す

- [x] T009 [P] [US1] `{test}/{ca}/web/CardApplicationInputValidatorTest.java` に足す（research.md R6）。3項目それぞれに：
  (1) 空・空白だけ → 必須のメッセージ、(2) 小数（`1.5`）・負の数（`-1`）・数字以外（`abc`・全角の `１０`）→ 形式のメッセージ、(3) 範囲の外 → 範囲のメッセージ、
  (4) 境目は通る（利用枠 1・999、返済 0・9999999、勤続 0・80）、(5) 前後の空白（全角スペースを含む）を取って読む。メッセージは research.md R6 の表を一字一句：
  「希望する利用枠を入力してください」「希望する利用枠は半角数字（万円単位の整数）で入力してください」「希望する利用枠は1万円以上999万円以下で入力してください」、
  「ほかの借入の毎月の返済額を入力してください（借入がないときは0）」「ほかの借入の毎月の返済額は半角数字（円単位の整数）で入力してください」「ほかの借入の毎月の返済額は0円以上9,999,999円以下で入力してください」、
  「勤続年数を入力してください（1年未満は0）」「勤続年数は半角数字（年単位の整数）で入力してください」「勤続年数は0年以上80年以下で入力してください」。
  今のテストのリクエストには、上の (a)(b) の範囲で3項目の正しい値を足す。
  **完了の条件**：(1)〜(5) のテストがある。`CardApplicationRequest` に3項目を足す（コンパイルを通す最小の形。validator は読まない）と、(1)〜(5) が1件ずつ落ちることを確かめた。
  今のテストの期待値（6項目のメッセージと数）を変えていない。
  **結果（2026-12-17）**：
  - 新しいテストを44件足した。中身は、3項目それぞれの「未入力・受け付ける値・形式の誤り・範囲の外」と、登録の内容に変わること・前後の空白・誤りの順番（年収のあと、勤務先名の前）・メッセージに値を入れないこと。
  - リクエストに3項目を足しただけの状態で、44件が1件ずつ落ちた。今のテストは通った。
  - 今のリクエストのデータ（`valid()` と各 `with…`、空白・順番・値を入れないのテスト、`CardApplicationInputValidatorTimeZoneTest`、`PersonalDataToStringTest`）に、(a)(b) の範囲で 50・0・3 を足した。
- [x] T010 [US1] `{main}/{ca}/web/CardApplicationInputValidator.java` に3項目のチェック（年収と同じ「必須 → 形式 → 範囲」）を足し、`NewCardApplication` に渡す。メッセージに入力の値を入れない。
  **完了の条件**：T009 と、今の `CardApplicationInputValidatorTest`・`CardApplicationInputValidatorTimeZoneTest` が通る。
  **結果（2026-12-17）**：
  - 3つのテストクラスの139件が通った。
  - 誤りは画面の並びの順（年収のあと、勤務先名の前）に返す。
  - 勤続年数は、範囲を確かめたあとで `Integer.valueOf` で数に変える。
- [x] T011 [US1] `{test}/{ca}/web/CardApplicationApiTest.java` に足す（contracts 1・2）：
  (1) 3項目を付けて登録 → 201、本文に `desiredCreditLimit`・`otherMonthlyRepayment`・`yearsOfService` が整数の number で入る、
  (2) 3項目のない登録 → 400、`errors[]` に3項目の必須のメッセージ、
  (3) 3列が NULL の行の詳細 → 200、3項目が `null`、
  (4) 状態の変更・差し戻しの成功の返事にも3項目が入り、目安（`level`・`reason`）は入らない。
  今のテストの登録のリクエストには (a) で3項目を足す。
  **完了の条件**：(1)〜(4) のテストがあり、`CardApplicationDetailResponse` に3項目がない状態で、(1)・(3)・(4) が1件ずつ落ちることを確かめた（(2) は T010 で通っていてよい。通ったことを書く）。
  **結果（2026-12-17）**：
  - (1)・(3)・(4) の3件が、1件ずつ落ちた。(2) は T010 の入力チェックで、すでに通った。
  - 今の登録の JSON（`CardApplicationApiTest`・`SecurityConfigTest`・`ConcurrentStatusChangeTest`）に、(a)(b) の範囲で3項目を足した。数値で送るテストには数値で足した。
- [x] T012 [US1] `{main}/{ca}/web/CardApplicationDetailResponse.java` に3項目を足す。
  **完了の条件**：T011 が通る。`CardApplicationApiTest`・`CardApplicationSearchApiTest`・`MineFilterApiTest`・`StatusCountsApiTest`・`ConcurrentStatusChangeTest`・
  `SecurityConfigTest`・`SessionSettingsTest` が、期待値を変えずに通る。
  **結果（2026-12-17）**：
  - 上のテストと `PersonalDataToStringTest` の125件が通った。`PersonalDataToStringTest` は、詳細の返事の組み立てに (a) で3項目を足した。
  - `./mvnw verify` も通った（3分21秒）。

### 3-D 目安の API（contracts 3）

- [x] T013 [US1] `{test}/{ca}/service/CardApplicationServiceTest.java` に足す：(1) `screeningGuide(applicationNumber)` が、申込の4つの値から `ScreeningGuide.evaluate` の結果を返す、
  (2) 3項目が null の申込 → `NOT_AVAILABLE` と、research.md R3 の未登録の文「目安に使う項目（希望する利用枠・ほかの借入の毎月の返済額・勤続年数）が登録されていないため、目安を出せません。」、
  (3) 申込がない → `ApplicationNotFoundException`（詳細と同じ）、(4) 呼んでも、リポジトリの更新・履歴の追加を呼ばない。
  **完了の条件**：(1)〜(4) のテストがある。例外を投げるだけの `screeningGuide` を置いて、(1)〜(4) が1件ずつ落ちることを確かめた。
  **結果（2026-12-17）**：
  - 仮の形は、T002 と同じ理由（Error Prone）で、空の結果を返す形にした。(1)〜(3) が1件ずつ落ちた。
  - (4)「状態を変えず履歴も足さない」は、仮の形が何もしないので通ってしまい、red を見られなかった。そこで T015 のあとに、目安を出すときにわざと履歴を足す誤った形を作り、(4) が落ちることを確かめた（誤った形は元に戻した）。
  - T015 で、data-model.md 3 の「どれか1つでも null なら計算しない」の分岐のため、(5)「3項目のどれか1つだけが null なら目安を出せない」（3件）を足した。実装のあとに足したテストなので、2つの誤った形で確かめた。
    - 最初の項目だけを見る形 → 2件が落ちた
    - 最後の項目だけを見る形 → 2件が落ちた
    - 3件とも、どちらかで落ちた。誤った形は元に戻した。
- [x] T014 [US1] `{test}/{ca}/web/ScreeningGuideApiTest.java` を書く（`@SpringBootTest` ＋ MockMvc ＋ Testcontainers。ログインは `StaffAuthentication.asTestStaff`。`@BeforeEach` で `CardApplicationTables.clear(jdbcClient)`）：
  (1) 年収300・返済20000・利用枠80・勤続3 の申込 → `GET /api/card-applications/{n}/screening-guide` が 200、`{"level":"CAUTION","reason":"希望する利用枠（800,000円）は、返済に回せる額（2,760,000円）の5分の1を超え、3分の1以下です。"}`、
  (2) 同じ内容で状態が 申込・審査中・承認・否決 の4件 → 4件とも同じ `level` と `reason`（spec US1 場面9・FR-006）、
  (3) 3列が NULL の行 → `NOT_AVAILABLE` と未登録の文、
  (4) ない申込番号 → 404（詳細の 404 と同じ形）、
  (5) ログインしていない → 401（spec FR-010）、
  (6) 3回呼んだ前後で、詳細の `status`・`version`・`history` が同じ（spec FR-005・SC-003）。目安が `DIFFICULT` の審査中の申込で、目安を呼んだあとに承認（`POST …/status-changes`、`toStatus: APPROVED`、CSRF 付き）が今までどおりできる（spec US1 場面4）、
  (7) 生年月日・氏名・電話番号・勤務先名だけが違う2件（例：生年月日 1950-01-01 と 2000-01-01、勤務先名「テスト株式会社」と「見本商事」）→ 同じ `level` と `reason`（spec SC-004）、
  (8) 本文が `level` と `reason` の2つの項目だけで、氏名・生年月日・電話番号・勤務先名の値が含まれない（spec FR-008）、
  (9) 一覧（`GET /api/card-applications`）の各行に `level`・`reason` がない（spec FR-011）。
  **完了の条件**：(1)〜(9) のテストがあり、API がない状態で (1)〜(4)・(6)〜(8) が1件ずつ落ちることを確かめた。(5)・(9) は、今の作りでもすでに通ってよい（通ったことを書く）。
  **結果（2026-12-17）**：
  - 最初に流したとき、落ちたのは6件だった。(7)「個人情報だけが違う2件で同じ目安」が、API がないために2件とも同じ 404 の本文になり、通ってしまった。
  - (7) に「1件目の目安が CAUTION で出ている」ことの確かめを足して流し直した。(1)〜(4)・(6)〜(8) の7件が1件ずつ落ちた。
  - (5)（401）と (9)（一覧に出さない）は、今の作りで通った。
- [x] T015 [US1] `{main}/{ca}/service/CardApplicationService.java` の `screeningGuide` を実装し、`{main}/{ca}/web/ScreeningGuideResponse.java`（`level`・`reason`）を作り、
  `{main}/{ca}/web/CardApplicationController.java` に `GET /{applicationNumber}/screening-guide` を足す。読むだけで、更新・履歴の追加をしない。
  **完了の条件**：T013・T014 が通る。今のコントローラー・サービスのテストが、期待値を変えずに通る。`./mvnw verify` のカバレッジ（行・分岐とも90%以上）が通る。
  **結果（2026-12-17）**：
  - 目安の API とサービス・申込の API のテスト108件が通った。
  - `./mvnw verify` も、カバレッジを含めて通った（1分11秒）。
  - サービスは、申込の4つの値だけを `ScreeningGuide.evaluate` に渡す。

### 3-E 画面

- [x] T016 [P] [US1] `{fe}/api.test.ts` に足す（`fetch` をモック）：(1) `screeningGuide(applicationNumber)` が `GET /api/card-applications/{n}/screening-guide` を呼び、
  200 → `{ kind: 'success', result: { level, reason } }`、404 → `{ kind: 'notFound' }`、401 → `{ kind: 'unauthorized' }`、500・ネットワークの誤り → `{ kind: 'unexpectedError' }`（今の `getDetail` と同じ形）、
  (2) `register` が3項目を送る。今のテストの登録のデータには (a) で3項目を足す。
  **完了の条件**：テストがあり、`screeningGuide` を例外を投げるだけの形で置いて、1件ずつ落ちることを確かめた。
  **結果（2026-12-17）**：
  - (1) の6件（呼び出し方・URL への埋め込み・404・401・500・通信の失敗）が、例外を投げるだけの形で1件ずつ落ちた。
  - (2) の `register` は、受け取った値をそのまま送る作りなので、red を見られなかった。登録のデータに (a) で3項目を足しただけで通った。
- [x] T017 [P] [US1] **取りやめ（2026-12-17 にユーザーが決定、案A）**。円の3桁区切りは、今ある `frontend/src/shared/formatYen.ts`（「20,000円」の形。テストは `frontend/src/shared/formatYen.test.ts`）を使い、申込管理のフォルダに新しく作らない。
  もとは「`{fe}/formatYen.test.ts` を書く」だった。実装の途中で、同じ働きの部品がすでにあると分かったため（同じものを2つ作ると、直すときにずれるおそれがある）。
- [x] T018 [P] [US1] `{fe}/ScreeningGuide.test.tsx` を書く（新しい部品 `ScreeningGuide`。表示だけを受け持ち、読み込みは親が行う。props は「読み込み中」「成功（`level`・`reason`）」「失敗」のどれか。research.md R7）：
  (1) 見出し「審査の目安」がある、
  (2) `CAUTION` → 「審査の目安：要注意」が1つの文として読める要素にあり（2026-12-17 に T033 で「要注意」だけに変更）、その下に `reason` の文がそのまま出る。`GOOD` →「よさそう」、`DIFFICULT` →「きびしい」、
  (3) `NOT_AVAILABLE` → 段階の名前を出さず、`reason` の文だけを出す、
  (4) どの場合も（読み込み中・失敗・未登録を含む）、2文「この目安は、研修用の簡単な参考です。本物の審査の計算（割賦販売法の支払可能見込額など）ではありません。」「承認・否決を決めるのは担当者です。」が出る（spec FR-003・SC-005）、
  (5) 読み込み中は「審査の目安を読み込み中です」、失敗は「審査の目安を表示できませんでした」、
  (6) 段階によって `className`・`style` が変わらない（色で分けない。spec FR-009、research.md R7）、
  (7) ボタン・リンクがない（目安から状態を変える操作を出さない。spec FR-005）。
  **完了の条件**：(1)〜(7) のテストがあり、何も出さない `ScreeningGuide` を置いて、1件ずつ落ちることを確かめた（(6)・(7) は、何も出さない形でも通ってよい。通ったことを書く）。
  **結果（2026-12-17）**：
  - 何も出さない形で、(1)〜(5) の13件が1件ずつ落ちた。
  - (6) の1件と (7) の6件は、その形で通った。
  - (6) は T022 のあとに、段階ごとに class を変える誤った形を作り、落ちることを確かめた（誤った形は元に戻した）。
- [x] T019 [P] [US1] `{fe}/ApplicationForm.test.tsx` に足す：(1) 年収のあと、勤務先名の前に、「希望する利用枠（万円）」「ほかの借入の毎月の返済額（円）」「勤続年数（年）」の欄がこの順にあり、どれも必須の表示と `inputMode="numeric"` がある、
  (2) 入力した値が文字列のまま `register` に渡る、(3) API が3項目の誤りを返すと、それぞれの欄の下にメッセージが出て、欄と結び付く（今の6項目と同じ作り）。
  **完了の条件**：テストがあり、今の `ApplicationForm.tsx` のままで1件ずつ落ちることを確かめた。今のテストの期待値は (a)(b) の範囲でしか変えていない。
  **結果（2026-12-17）**：
  - (1)〜(3) の3件が、今の形で1件ずつ落ちた。
  - 今のテストは、次の3か所を変えた。どれも、今の形では落ちることを確かめた。
    - 「入力欄は6つだけ」を9つに直した。(a)(b) の範囲の外なので、ユーザーに確かめた。2026-12-17 にユーザーが決定した。理由は、spec で3項目を足すと決めたことによる、意図した変更だから。
    - 「入力したままの文字列で登録」と「空のまま登録」の2件で、送る中身に3項目を足した。登録のリクエストのデータなので (a) に当たる。
- [x] T020 [US1] `{fe}/ApplicationDetail.test.tsx` に足す（`./api` の `getDetail` と `screeningGuide` をモック）：
  (1) 3項目が「80万円」「20,000円」「3年」と出る、(2) 3項目が `null` → 3つとも「未登録」、
  (3) 目安の区切りが、申込の項目のあと、状態の変更のフォームの前にある（2026-12-17 に T032 で「申込の項目のすぐ下、変更履歴の前」に変更）、
  (4) `screeningGuide` が失敗しても、詳細の項目・変更履歴・状態の変更のフォームは出る（spec エッジケース）、
  (5) 状態を変えたあとに、`screeningGuide` を呼び直さない（目安は変わらないため。research.md R2 の理由2）、
  (6) `screeningGuide` が 401 → 今の詳細と同じく、ログインの期限切れの処理を呼ぶ。
  今のテストには (c) で `screeningGuide` のモックを足す。
  **完了の条件**：(1)〜(6) のテストがあり、今の `ApplicationDetail.tsx` のままで1件ずつ落ちることを確かめた（(5) は、今の形でも通ってよい。通ったことを書く）。今のテストの期待値を変えていない。
  **結果（2026-12-17）**：
  - (1)〜(6) の6件が、今の形で1件ずつ落ちた。(5) は、今の形では目安を1回も呼ばないので落ちた。
  - 今のテスト「全項目・状態・日時を出す」は、詳細の項目の一覧を全部比べている。そのため、期待値に3項目の行を足した。(a)(b)(c) の範囲の外なので、ユーザーに確かめた。2026-12-17 にユーザーが決定し、spec SC-007 に一文を足した。
  - 足したあと、今の形で落ちることを確かめた。
- [x] T021 [US1] `{fe}/types.ts`・`{fe}/api.ts`（`screeningGuide` と、登録・詳細の3項目）を実装する。円の表示には、今ある `frontend/src/shared/formatYen.ts` を使う（T017 の取りやめ。案A）。
  **完了の条件**：T016 が通る。（型の確かめ `npm run build` は、モックのデータを直す T025 で確かめる。テストのファイルも型の確かめの対象なので、ここではまだ通らない。）
- [x] T022 [US1] `{fe}/ScreeningGuide.tsx` を実装する（research.md R7）。色の変数は既存のものだけ。
  **完了の条件**：T018 と `styles/contrast.test.ts` が通る。
- [x] T023 [US1] `{fe}/ApplicationForm.tsx` に3項目の欄を足す（placeholder を付けるときは架空の値）。
  **完了の条件**：T019 と、今の `ApplicationForm.test.tsx` が通る。
  **結果（2026-12-17）**：
  - 登録のフォームのテストと、登録の画面のテストの62件が通った。
  - T025 のモックのデータを先に直したので、この時点で、画面のテスト465件・`npm run lint`・型の確かめ・`npm run coverage`（行・分岐とも100%）・`./mvnw verify`（1分4秒）が通った。
- [x] T024 [US1] `{fe}/ApplicationDetail.tsx` に、3項目の表示（「未登録」を含む）と、`screeningGuide` の読み込み（詳細と並べて呼ぶ）と `ScreeningGuide` の配置を足す。
  **完了の条件**：T020 と、今の `ApplicationDetail.test.tsx` が通る。
  **結果（2026-12-17）**：
  - 画面のテスト471件が通った。
  - 目安は、どの申込のものかと組にして持つ。別の申込に切り替えたら、読み終わるまで「読み込み中」にする。effect の中で state を同期的に戻すと、ESLint（`react-hooks/set-state-in-effect`）が止めるため。
  - 円の表示は、今ある `shared/formatYen` を使った。
- [x] T025 [US1] 今の画面のテストのモックのデータ（`frontend/src/App.test.tsx`・`{fe}/ApplicationPage.test.tsx`・`{fe}/CorrectionForm.test.tsx`・`{fe}/StatusChangeForm.test.tsx`）に、(a)(c) の範囲で3項目と目安のモックを足す。
  **完了の条件**：`cd frontend && npm run lint` と `npm run build`（テストのファイルを含む型の確かめ）と `npm run coverage` が通り、カバレッジは行・分岐とも90%以上。今の画面のテストの期待値を変えていない。
  **結果（2026-12-17）**：
  - 4ファイルと `ApplicationDetail.test.tsx` に、(a) で3項目、(c) で目安のモックを足した。
  - `npm run lint` と `npm run coverage`（471件。行・分岐とも100%）が通った。型の確かめは `./mvnw verify` の中の `npm run build` で通った。
  - 期待値を変えたのは、ユーザーに確かめた T019・T020 の2か所だけ。
- [x] T026 [US1] `e2e/tests/api.ts` の登録のデータに、3項目の架空の値を足す（research.md R8。E2E のテストは足さない）。
  **完了の条件**：アプリを止めて、`cd e2e && npm test`（`e2e/README.md` の手順）で E2E のテストが通る。流せない環境のときは、流せなかったことと理由を報告する。
  **結果（2026-12-17）**：
  - 動いているアプリがないことを確かめてから、`cd e2e && npm test` を流した。5件が通った（12秒）。
  - E2E 用の DB は片づいていた。

**Checkpoint**: US1 が動く。詳細で目安・理由・2文が出て、状態と変更履歴は変わらない。

---

## Phase 4: 仕上げ（003 の文書・verify・手での確かめ・PR の前の確認）

- [x] T027 [P] `specs/003-card-application/spec.md` に「Updated」の行（日付、006 で3項目を足して FR-001 の6項目が9項目になったこと、US1 の6項目の受け入れの条件も9項目にそろうこと、[006 spec](../006-screening-guide/spec.md) へのリンク、ブランチ `feature/screening-guide`）を足し、
  `specs/003-card-application/contracts/card-application-api.md` の 1・3 に「006 で足した項目は [006 の contracts](../../006-screening-guide/contracts/card-application-api-changes.md) を見る」の注記を足す（research.md R9 案A）。
  **完了の条件**：2つのファイルから 006 の文書へリンクで辿れる。003 のほかの要件の文は変えていない。
  **結果（2026-12-17）**：
  - 003 の spec に「Updated」の行を1つ足した。
  - 003 の contracts の 1・3 の頭に、注記を1つずつ足した。
  - リンク先（006 の spec と contracts）があることを確かめた。003 の要件の文は変えていない。
- [x] T028 動かしているアプリを止めて、`./mvnw verify` を流す（場所：リポジトリの根）。
  **完了の条件**：verify が通った（テスト・カバレッジ行と分岐90%以上・フォーマット・ESLint・Error Prone）。テストの JVM が止まったときは、CLAUDE.md の手順で証拠を残して報告する。
  **結果（2026-12-17）**：
  - 動いているアプリがないことを確かめてから流した。`./mvnw verify` が通った（1分46秒）。
  - テストの JVM は止まらなかった。
- [ ] T029 quickstart.md 3 の手での確かめ（1〜6）を、人が行う。AI は、架空の申込を登録する手順と、確かめる項目の一覧を用意する。
  **完了の条件**：人が 1〜6 を確かめ、結果（SC-006 の1秒以内、SC-001 の10秒以内を含む）をこの tasks.md のこのタスクの下に書いた。
- [ ] T030 スキル②（pre-pr-check）を流す。金額の計算に関わるファイル（`ScreeningGuide.java` など）が変わっているので、その中でスキル①も使う。
  **完了の条件**：スキル②の結果の一覧ができ、問題があれば直したか、直さない理由を人が決めた。PR の作成と push は、人の指示を待つ。

### 画面の確かめとレビューのあとの直し（2026-12-17 にユーザーが決定）

- [x] T031 [US1] 目安の結果（`ScreeningGuide`）と目安のレスポンス（`ScreeningGuideResponse`）の `toString` で、段階だけを出し、理由の文を出さない（003 research.md R11-1 の4。T030 のコードレビューの Important）。
  **完了の条件**：`PersonalDataToStringTest` に2件を足し、直す前に1件ずつ落ちることを確かめた。
  **結果（2026-12-17）**：
  - 2件（理由の文と「4,500,000」「500,000」を出さず、「GOOD」を出す）が、直す前に1件ずつ落ちた。
  - 直したあと、目安・サービス・toString のテスト70件が通った。
- [x] T032 [US1] 目安の区切りを、申込の項目のすぐ下（変更履歴の前）に移し、見出しを h3 にそろえる（spec Clarifications 2026-12-17、research.md R7）。
  **完了の条件**：`ApplicationDetail.test.tsx` の配置のテストと、`ScreeningGuide.test.tsx` の見出しのテスト（level 3）が、直す前に落ちることを確かめた。
  **結果（2026-12-17）**：
  - 見出しのテストが h2 のままで落ちた。
  - 配置のテスト（項目の一覧のすぐ次が目安。目安が変更履歴の見出しより前）も、目安が変更履歴のあとにあるため落ちた。
  - 直したあと、どちらも通った。
- [x] T033 [US1] 段階の表示を「審査の目安：要注意」から「要注意」（段階の名前だけ）にする。読み上げで、見出しのあとに段階が読まれるようにする。
  **完了の条件**：見出しのすぐ次の要素が段階、その次が理由の文であることのテストが、直す前に落ちることを確かめた。
  **結果（2026-12-17）**：
  - 3つの段階のテストが、直す前に落ちた。
  - 未登録のテスト（段階の名前を出さない）は、直す前から通った。
- [x] T034 [US1] 登録の「ほかの借入の毎月の返済額」の欄に、placeholder「借入がないときは 0 と入力」を足す。
  **完了の条件**：placeholder のテストが、直す前に落ちることを確かめた。
  **結果（2026-12-17）**：テストは、直す前に落ちた。直したあとは通った。
- [x] T035 [US1] 詳細の項目名が言葉の途中で折り返さないようにする（001 FR-023）。項目名の列を、いちばん長い項目名（12文字）が入る幅（`--detail-label-width: 12em`）にし、折り返さない。
  狭い画面（36rem 以下）では、項目名を値の上に置く。
  **完了の条件**：本物の `index.css` で項目の一覧を並べ、1280px・375px・320px で、項目名と値が1行に入り、横にはみ出さないことを確かめた（画面の幅は jsdom で測れないので、Playwright の Chromium で測った）。
  **結果（2026-12-17）**：
  - 直す前：「ほかの借入の毎月の返済額」が、3つの幅とも2行になった。375px・320px では申込日時・更新日時の値も2行になり、320px では横にはみ出した。
  - 直したあと：3つの幅とも、折り返しもはみ出しもなかった。375px・320px では、項目名が値の上に来た。
- [x] T036 [US1] 狭い画面で文字を大きくしたとき（ブラウザの文字の大きさ 200%）、項目名が横にはみ出さないようにする（T030 の2回目のコードレビューの Minor。2026-12-17 にユーザーが決定）。
  狭い画面（36rem 以下）だけ、項目名の折り返しを許し、`word-break: keep-all` で言葉の途中では折り返さない。「ほかの借入の毎月の返済額」には、言葉の切れ目（ほかの／借入の／毎月の／返済額）に `<wbr>` を置く。
  **完了の条件**：`<wbr>` の位置のテストが、直す前に落ちることを確かめた。Playwright の Chromium で、文字の大きさ 100%・200% を測った。
  **結果（2026-12-17）**：
  - テストは、直す前に落ちた。
  - 200% で測ると、1280px でも項目名が2行になった。12em の列に対して、太字の12文字が少しはみ出し（約389px と 384px）、`<wbr>` の位置で折り返したため。列の幅を 13em に広げて直した。
  - 100% では、1280px・375px・320px とも、折り返しもはみ出しもない。
  - 200% の 375px・320px では、この項目名は言葉の切れ目で2行に折り返す。ただし、003 からある項目（氏名（漢字）など）と日時の値も、横にはみ出す。余白が rem で決まっていて、文字といっしょに2倍になるため。画面全体の問題で、この直しの範囲の外なので、直していない。

---

## Dependencies & Execution Order

- Phase 1 → Phase 3 → Phase 4 の順。
- Phase 3 の中は、3-A → 3-B → 3-C → 3-D → 3-E の順。
  - 3-A（目安の計算）は、DB も API も使わないので、**最初に、ほかの何も待たずに作れる**。
  - 3-B は表と型の変更で、3-C・3-D の前に要る。T004 は 3-A と並べて書き始めてよい。
  - 3-D は 3-A（計算）と 3-B（3列の読み込み）を使う。
  - 3-E は 3-C・3-D の API の形（contracts）が決まっていれば書き始められる。テストはモックを使うので、サーバーの実装の完了を待たなくてよい。
  - 3-E の型の確かめ（`npm run build`）は、T021 で型を変えたあと、T025 でモックのデータを直すまで通らない。T025 までを続けて行う。
- 各タスクの中では、テスト → コンパイルを通す最小の形 → 1件ずつの red → 実装（green）→ 整える、の順。

### 並行の例

- T002（目安の計算のテスト）と T004（移行のテスト）は、別のファイルなので並べて書ける。
- T016・T018・T019 は、どれも別のファイルのテストなので並べて書ける（T017 は取りやめ）。
- T027（003 の文書）は、ほかのタスクと並べて進められる。

## Implementation Strategy

- MVP は US1 のすべて（ユーザーストーリーは1つだけ）。
- まず 3-A で目安の計算を作り、spec の表と区切りがすべてテストで通ることを確かめる。ここで決まりの誤りが見つかったら、先に進まず人に報告する。
- 次に 3-B・3-C で3項目を保存できるようにし、3-D で API、3-E で画面をつなぐ。
- それぞれの区切り（3-A・3-C・3-D・3-E のおわり）で `./mvnw verify` か `npm run coverage` を流し、今のテストが変えずに通ることを確かめてからコミットする。
