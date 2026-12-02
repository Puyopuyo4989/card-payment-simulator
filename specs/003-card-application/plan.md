# 実装計画：カードの申込管理

**Branch**: `003-card-application` | **Date**: 2026-11-25 | **Spec**: [spec.md](spec.md)

**Input**: `specs/003-card-application/spec.md` の機能仕様

**この計画の位置づけ**: 技術の前提は `docs/adr/` のADRと、分割払い・リボ払いの計画に従う。これまでに決めたこと
（バージョン・フォルダ構成・API とエラーの形・入力チェックの順番・テストの方法・タブの画面）は引き継ぎ、
**新しく決める必要があることだけ**を [research.md](research.md) に書いた。

- **【決めてほしい】**（R2〜R5）：依頼で「案と理由を書いて、人が選ぶ」とされた4つ。**2026-11-25 に、すべて推奨の案（案A）に決まった。**
- **【提案】**（R6〜R14）：spec が plan に任せたことなど。AIの案をそのまま採用した。
- レビューのときにユーザーの指示で足したもの：タイムゾーンを `Asia/Tokyo` に固定すること（R10）、個人情報をログ・例外に出さない決まり（R11-1）、
  テストが並列で動かないことの確認（R6）。
- **2026-11-30 の追加**：ペアレビューの指摘4つ（spec の FR-023〜FR-026）。ブランチ `feature/review-feedback`。下の「2026-11-30 の追加：ペアレビューの指摘」の節と、
  research.md R15（【決めてほしい】。2026-11-30 に決定）・R16（【提案】）、tasks.md Phase 11 を参照。
- **2026-12-01 の追加**：承認・否決のあとの差し戻し（spec の FR-027〜FR-032、[ADR 0013](../../docs/adr/0013-承認・否決のあとの差し戻し.md)）。ブランチ `feature/decision-correction`。
  下の「2026-12-01 の追加：承認・否決のあとの差し戻し」の節と、research.md R17・R18（【決めてほしい】。2026-12-01 に推奨どおり決定）・R19〜R21（【提案】。採用）を参照。

## 概要

カード会社の担当者が、申込（6項目）を登録し、一覧で状態ごとに確かめ、状態を「申込 → 審査中 → 承認／否決」と進められるようにする。
状態を変えるたびに、担当者名（自己申告）と、否決のときは理由を、変更履歴に残す。

- この機能で初めて DB を使う。Flyway の `V2__card_application.sql` で、申込と変更履歴の2つの表を作る（R2）。`V1` は変えない。
- 状態の遷移のルールは、Spring に依存しないドメイン（`ApplicationStatus`・`CardApplication`）に置く。DB は値の制約だけで守る（R3）。
- 同時の変更は、申込の表の `version` の列で止め、ぶつかったら 409 と Problem Details を返す（R4）。
- 年収は、constitution 原則III に当たるとみなし、`BigDecimal`（万円）と `numeric(4, 0)` で扱う（R5）。
- 画面は、分割払い・リボ払いと同じタブの並びに「申込管理」を足し、`tokens.css` と `index.css` の部品で作る（R12）。
- Should（キーワード検索・ページ分け）は、Must のあとに分けて書いた（R13、data-model.md 7、contracts 6、quickstart.md 7）。

## 技術の前提（Technical Context）

| 項目 | 内容 | 根拠 |
|---|---|---|
| 言語／バージョン | Java 25（LTS）、TypeScript 7.0.2。Node.js 24 | これまでと同じ（[research.md](research.md) R1） |
| 主なフレームワーク | Spring Boot 4.1 系（Spring Web MVC・Spring JDBC の `JdbcClient`）、React 19.3.1 | [ADR 0001](../../docs/adr/0001-技術スタック.md)、R1 |
| 追加する依存ライブラリ | なし（JPA は入れない） | R1、原則VIII |
| 保存 | PostgreSQL 18.6。Flyway の `V2__card_application.sql` で表を作る | [ADR 0011](../../docs/adr/0011-DB.md)、R2 |
| テスト | JUnit 5 ＋ AssertJ（ドメイン・入力チェック）、`@SpringBootTest` ＋ MockMvc ＋ Testcontainers（リポジトリ・API）、Vitest（画面） | R1・R6 |
| テストの DB の片付け | DB を使うテストのクラスは、各テストの前に `TRUNCATE … RESTART IDENTITY` で申込の2つの表を空にする。テストは並列で動いていない（確かめた） | R6 |
| タイムゾーン | `Asia/Tokyo` をコードで明示する（`BusinessTime.JAPAN`、`Clock.system(BusinessTime.JAPAN)`）。サーバー（EC2 のコンテナ）の既定に頼らない | R10 |
| カバレッジ | 行・分岐とも90%以上。新しい除外はない | 原則II、[ADR 0006](../../docs/adr/0006-カバレッジ基準.md) |
| 動く場所 | 開発：GitHub Codespaces。本番：EC2 上の docker compose（jar 1つ＋ PostgreSQL） | [ADR 0004](../../docs/adr/0004-開発環境.md)・[0009](../../docs/adr/0009-デプロイ構成.md) |
| 種類 | Web アプリ（API 4つ＋画面のタブ1つ）。1リポジトリ・1 jar | 原則V |
| 性能の目標 | 申込100件で、一覧（絞り込みを含む）を1秒以内に表示 | SC-006、R14 |
| 制約 | 認証なし（担当者名は自己申告）。カード番号は扱わない。個人情報はダミーだけ。年収に `double`・`float`・`int` を使わない | [ADR 0010](../../docs/adr/0010-認証を作らない.md)、原則III・IV |
| 規模 | 表2つ、API 4つ（Should で一覧にパラメーター2つ）、画面は一覧・登録・詳細の3つの表示 | spec |

NEEDS CLARIFICATION は残っていない。spec の書き方で見つけた食い違い2つ（下の「人が決めたこと」の 5・6）は、
2026-11-25 にユーザーの判断で spec を直した。

## Constitution Check

*Phase 0 の前に確認し、Phase 1 の設計のあとに再確認した。*

| 原則 | 確認すること | 結果（設計前） | 結果（設計後） |
|---|---|---|---|
| I. TDD必須 | テストを先に書く順で進められるか | OK：遷移のルールと入力チェックは Spring なしの単体テストにできる | OK：ドメイン・入力チェックは単体テスト、SQL と楽観ロックは Testcontainers のテストで、どれもテスト → 実装の順にできる（R6） |
| II. カバレッジ90% | 計測できる構成か | OK：ADR 0006 の設定がそのまま使える | OK：遷移16通り、入力の境界、404・409、同時の変更、画面の各表示にテストの方法を決めた。新しい除外はない |
| III. BigDecimal | 金額に `double` を使わないか。端数処理は仕様にあるか | 要確認：年収が「金額」に当たるか（R5） | OK：年収は金額に当たるとし、`BigDecimal`／`numeric(4, 0)` で扱う（R5 案A に決定）。万円単位の整数だけを受け付け、丸めない（data-model.md 2） |
| IV. カード情報・個人情報はダミー | カード番号・個人情報を扱うか | 対象：個人情報の形のデータを扱う。カード番号は扱わない | OK：カード番号の項目は API・DB・画面のどこにもない。テスト・例は架空の値だけ（R11）。登録の画面に注意書き（FR-020）。個人情報をログ・例外のメッセージ・エラーの本文に出さない決まりを作り、`toString` と DB のエラーの詳細はテストで確かめる（R11-1） |
| V. APIでつなぐ・1リポジトリ・1 jar | 境界が API だけか。成果物が1つか | OK：画面は4つの API だけを使う | OK：同じ jar に入る。DB は jar の外（compose）だが、アプリの成果物は1つのまま |
| VI. PRを通す | | OK：PR で main に入れる。PR の前にスキル②（pre-pr-check）を使い、結果を PR の説明文に貼る（CLAUDE.md） | OK |
| VII. 秘密情報 | 秘密情報が要るか | OK：DB の接続情報は今までどおり環境変数（`.env` はコミットしない） | OK |
| VIII. シンプルさ | 範囲外のものを作らないか | OK：認証・自動審査・外部連携・通知・削除・内容の変更・並べ替え・CSV は作らない | OK：依存ライブラリは足さない。索引は主キーと外部キーだけ（R14）。Should は分けて書き、外せるようにした（R13） |
| IX. 日本語 | | OK | OK |

違反はない（R5 は案A に決まった）。「Complexity Tracking」は空。

## プロジェクトの構成

### 文書（この機能）

```text
specs/003-card-application/
├── spec.md              # 機能仕様（既存）
├── plan.md              # この文書
├── research.md          # Phase 0：引き継ぐこと、【決めてほしい】、【提案】
├── data-model.md        # Phase 1：表・入力のルール・状態の遷移
├── quickstart.md        # Phase 1：動作確認の手順
├── contracts/
│   └── card-application-api.md   # Phase 1：API契約
├── checklists/          # 既存
└── tasks.md             # Phase 2（/speckit-tasks で作る。この計画では作らない）
```

### ソースコード（リポジトリのルート）

（新）は新しく作るもの、（変）は中身を変えるもの。【S】は Should のときだけ変える・作るもの。

```text
src/main/resources/db/migration/
├── V1__init.sql                              # 変えない
└── V2__card_application.sql                  #（新）2つの表・連番・制約（data-model.md 1）

src/main/java/com/example/cardpayment/
├── common/
│   ├── config/ClockConfig.java               #（新）Clock.system(BusinessTime.JAPAN) の Bean（R10）
│   ├── time/BusinessTime.java                #（新）JAPAN = ZoneId.of("Asia/Tokyo")（R10）
│   └── web/ApiExceptionHandler.java          #（変）404・409 を足す

src/main/resources/application.properties     #（変）logServerErrorDetail=false（R11-1 の 5）
└── cardapplication/                          #（新）
    ├── domain/                               # Spring に依存しない
    │   ├── ApplicationStatus.java            # 状態と、次に進める状態
    │   ├── CardApplication.java              # changeStatus（遷移のルール）
    │   ├── NewCardApplication.java
    │   ├── StatusHistoryEntry.java
    │   └── StatusTransitionException.java    # 理由：REVIEW_REQUIRED_FIRST・ALREADY_DECIDED・NOT_ALLOWED
    ├── repository/
    │   └── CardApplicationRepository.java    # JdbcClient。updateStatus は WHERE version = ?。【S】検索とページ
    ├── service/
    │   ├── CardApplicationService.java       # @Transactional。data-model.md 4 の 3〜7
    │   ├── ApplicationNotFoundException.java
    │   └── StatusConflictException.java
    └── web/
        ├── CardApplicationController.java    # 4つの API。【S】keyword・page
        ├── CardApplicationInputValidator.java
        ├── StatusChangeInputValidator.java
        └── *Request.java・*Response.java

src/test/java/com/example/cardpayment/
└── cardapplication/
    ├── CardApplicationTables.java            #（新）各テストの前に表を空にする部品（R6）
    ├── domain/                               # 遷移16通りの単体テスト
    ├── web/                                  # 入力チェックの単体テスト（Clock 固定）、API のテスト（Testcontainers）
    └── repository/                           # SQL・並び順・絞り込み・楽観ロック・同時の変更（Testcontainers）

frontend/src/
├── App.tsx                                   #（変）タブ「申込管理」を足す
├── index.css                                 #（変）足りない部品だけを足す（注意書き・状態の札など。色は tokens.css の変数だけ）
├── shared/
│   └── formatDateTime.ts                     #（新）日本時間で表示（FR-011）
└── features/
    └── application/                          #（新）
        ├── api.ts                            # 4つの API を呼ぶ。400・404・409 を区別して返す
        ├── types.ts                          # API の型（contracts と同じ項目名）
        ├── statusLabels.ts                   # 状態の表示名と、出すボタン
        ├── formatManYen.ts                   # 年収を「1,234万円」に（表示だけ）
        ├── ApplicationPage.tsx               # 一覧・登録・詳細の切り替え（useState）
        ├── ApplicationList.tsx               # 状態の絞り込み・表・0件のメッセージ。【S】キーワード・ページ
        ├── ApplicationForm.tsx               # 6項目と注意書き
        ├── ApplicationDetail.tsx             # 全項目・変更履歴・404
        ├── StatusChangeForm.tsx              # 担当者名・許される変更だけ（申込：「審査中にする」、審査中：承認・否決のラジオボタンと「決定する」）・否決のときだけ理由・成功の知らせ・409
        └── *.test.tsx / *.test.ts            # テストは対象のファイルの隣に置く
```

**構成の決定**: これまでの案A のまま。機能のパッケージに、DB を使うための `repository` と、トランザクションをまとめる `service` を足す。
パッケージ名は、Spring の「application」や層の名前と紛れないように `cardapplication` にする。フロントのフォルダは `features/application`。

## 設計の要点

### DB（R2・R7、data-model.md 1）

- `card_application`（申込。今の状態と `version` を持つ）と `card_application_status_history`（履歴。足すだけ）。
- 申込番号は `A` ＋ 8桁の連番で、主キー。DB の連番から `INSERT` のときに作る。
- `CHECK` で、状態の値・年収の範囲・電話番号の形・否決の行だけ理由があること、を守る。遷移は DB に書かない。

### 遷移のルール（R3、data-model.md 3）

- `ApplicationStatus` が次に進める状態を持ち、`CardApplication.changeStatus` が確かめる。許されないときは理由つきの例外。
- サービスは「読む → ドメインで確かめる → 保存」の順に呼ぶだけ。画面は許されるボタンだけを出すが、正しさは API が守る。

### 楽観ロックと 409（R4、data-model.md 4、contracts 4）

- 画面が詳細の `version` を送る。読んだ `version` と違えば 409。`UPDATE … WHERE version = ?` が0行でも 409。
- 409 の本文は Problem Details（`title`・`detail`）。許されない遷移は 409 ではなく 400 ＋ `errors[]`。
- 同時の変更は、2つのスレッドが同じ `version` で変えるテストで、片方だけが成功することを確かめる。

### 入力チェック（R9・R10、data-model.md 2・4、contracts のメッセージの一覧）

- サーバーだけで行う。項目ごとに「必須 → 形式 → 範囲」、誤っている項目はすべて返す（これまでと同じ）。
- 年齢は `Clock` の日本時間の日付で、満年齢を計算する。テストは `Clock` を固定して境界を確かめる。

### タイムゾーン（R10）

- 日本時間 `Asia/Tokyo` をコードで明示する。`Clock` の Bean は `Clock.system(BusinessTime.JAPAN)`、申込日は `LocalDate.ofInstant(clock.instant(), BusinessTime.JAPAN)`。
  EC2 のコンテナの既定（ふつう UTC）にも、`Clock` 自身のタイムゾーンにも頼らない。
- 本番のコードで `LocalDate.now()`・`LocalDateTime.now()`・`ZoneId.systemDefault()`・`TimeZone.getDefault()`・引数なしの `Instant.now()` を使わない。PR の前に `grep` で確かめる。
- テスト：UTC の `Clock` を渡して、日本時間の 23:59:59・0:00・8:59:59・9:00 に申し込んだときの申込日と、18歳・101歳の境界の判定を確かめる
  （日本時間の 0:00〜8:59 は、UTC では前の日。research.md R10 の表）。`Clock` の Bean が `Asia/Tokyo` であることも確かめる。
- 画面は `Intl.DateTimeFormat` に `timeZone: 'Asia/Tokyo'` を渡し、ブラウザのタイムゾーンに頼らない。

### 個人情報をログ・例外に出さない（R11-1）

対象：氏名（漢字・カナ）・生年月日・年収・勤務先名・電話番号・担当者名・否決の理由。申込番号・状態・項目名・件数は出してよい。

1. アプリのログに個人情報を書かない。この機能では、ログを書く処理を作らない。
2. 例外のメッセージに入力の値を入れない（決まった文と、申込番号・状態・項目名だけ）。
3. API のエラーの本文は contracts の決まった文だけで、入力の値を埋め込まない。
4. 個人情報を持つ record は `toString` を上書きし、申込番号（ないものは型の名前）だけを返す（テストで確かめる）。
5. PostgreSQL の JDBC ドライバーの `logServerErrorDetail=false` で、制約の違反のときに行の中身（`Failing row contains (…)`）が例外のメッセージに入らないようにする（テストで確かめる）。
6. リクエストの中身をログに出す設定（`spring.mvc.log-request-details`・web の DEBUG・アクセスログ）は入れない。
7. フロントは `console.log` などで入力や API の結果を出さない。

1・2・3・6・7 は PR の前のレビューで `grep` して確かめる。

### 画面（R12）

- タブ「申込管理」の中で、一覧・登録・詳細を切り替える（ルーターなし）。
- 部品は `index.css` のもの。足りないものだけを足し、色は `tokens.css` の変数だけを使う。
- 年収・日時は表示のための整形だけ（`Intl`）。年齢や遷移の判定はフロントでしない。

### テストの DB（R6）

- DB を使うテストのクラスは、`@BeforeEach` で `CardApplicationTables.clear(…)` を呼ぶ（申込の2つの表を `TRUNCATE … RESTART IDENTITY`）。
- `@Transactional` で戻すやり方は使わない（同時の変更のテストが書けない、連番が戻らない）。
- **並列の確認（2026-11-25）**: surefire 3.5.6 は既定（JVM 1つ・順に実行）で、JUnit の並列の設定も、Testcontainers の使い回しもない。
  1回の verify の中では DB を使うテストは1つずつ動き、`./mvnw` を2つ同時に動かしても、それぞれ別のコンテナを使う。
  TRUNCATE がほかのテストのデータを消すことはない。並列や使い回しを有効にするときは、先にこの方法を見直す（R6）。

## 実装の順番（tasks.md への引き継ぎ）

`docs/sprint-plan.md` の Day7（午前：バックエンド・DB、午後：フロント → PR・デプロイ）に合わせる。各ステップは TDD（原則I）で進める。

**Must**

1. **DB と共通の部品**: `V2__card_application.sql`、`CardApplicationTables`（テストの片付け）、`BusinessTime`・`ClockConfig`、
   `logServerErrorDetail=false`。Flyway が V2 を当てることを確かめる。
2. **ドメイン（US3 のルール）**: `ApplicationStatus`・`CardApplication.changeStatus`。遷移16通り、否決の理由。
3. **登録（US1）**: 入力チェック（境界・形式・年齢。`Clock` 固定）→ リポジトリの `INSERT` → `POST /api/card-applications`。
4. **一覧と詳細（US2）**: リポジトリ（並び順・絞り込み・履歴）→ `GET` の2つ → 404。
5. **状態の変更（US3）**: 入力チェック → サービス（version・遷移・`UPDATE`・履歴）→ `POST …/status-changes` → 409・同時の変更。
6. **画面**: タブ → 一覧 → 登録 → 詳細 → 状態の変更 → 409・404 の表示。
7. **確認と PR**: [quickstart.md](quickstart.md) の 1〜6。タイムゾーンと個人情報の `grep`（上の2つの節）。
   PR の前にスキル②（pre-pr-check）を使い、結果を PR の説明文に貼る。デプロイ → **判断③**。

**Should（Must が終わってから。遅れたら、ここだけ外す）**

8. **キーワード検索とページ分け（US4）**: リポジトリ → API のパラメーター → 画面。quickstart.md の 7。

時間が足りないときは、`docs/sprint-plan.md`「遅れたときに削る順番」に従う（1. Should の 8 を外す → 2. 画面を一覧と状態の変更だけにする）。

## 人が決めたこと

2026-11-25 のレビューで、1〜6 をすべて推奨の案（A）に決めた。R6〜R14 の【提案】も、そのまま採用した。

| # | 決めたこと | 決定 | 日付 | 参照 |
|---|---|---|---|---|
| 1 | 表の作り：申込と履歴を分けるか | 2つの表（申込・変更履歴）。履歴は足すだけ | 2026-11-25 | R2、data-model.md 1 |
| 2 | 状態の遷移のルールをどこに書くか | ドメイン（`ApplicationStatus`・`CardApplication`）。DB は値の制約だけ | 2026-11-25 | R3、data-model.md 3 |
| 3 | 楽観ロックのやり方と、ぶつかったときの応答 | `version` の列。ぶつかったら 409 ＋ Problem Details（`title`・`detail`）。許されない遷移は 400 ＋ `errors[]` | 2026-11-25 | R4、contracts 4 |
| 4 | 年収の型と、原則IIIに当たるか | 当たる。`BigDecimal`（万円）／`numeric(4, 0)` | 2026-11-25 | R5 |
| 5 | spec US4-1 の「テスト タロウ」（半角スペース）と FR-002 の食い違い | FR-002 を正とし、spec の例を全角スペースに直した | 2026-11-25 | R9、spec US4-1 |
| 6 | spec のエッジケース「ちょうど100歳になる日」の読み方 | 満年齢が100以下を正とし、101歳になる日でエラー。spec のエッジケースを直した | 2026-11-25 | R10、spec のエッジケース |

あわせて、ユーザーの指示で次を足した（2026-11-25）。

| # | 足したこと | 内容 | 参照 |
|---|---|---|---|
| 7 | タイムゾーン | `Asia/Tokyo` をコードで明示し、サーバーの既定に頼らない。日本時間の 0:00〜8:59 に申し込んでも申込日がずれないことをテストで確かめる | R10、上の「タイムゾーン」 |
| 8 | 個人情報をログ・例外に出さない | 7つの決まり。`toString` と DB のエラーの詳細はテスト、ほかは PR の前の `grep` で確かめる | R11-1、上の「個人情報をログ・例外に出さない」 |
| 9 | テストが並列で動かないことの確認 | 並列は無効、Testcontainers の使い回しもない。TRUNCATE がほかのテストのデータを消すことはない | R6 |

## 2026-11-30 の追加：ペアレビューの指摘（FR-023〜FR-026）

**Branch**: `feature/review-feedback` | **Date**: 2026-11-30 | **Spec**: [spec.md](spec.md) の FR-023〜FR-026、US1-4〜US1-8、US2-8〜US2-13

### 概要

11/30 のペアレビューで受けた指摘4つを、画面だけで直す。**API・DB・contracts・data-model.md は変えない。** 新しい依存ライブラリも足さない。

1. 「申込管理」タブを押すと一覧に戻る。状態とキーワードは保ち、ページは1ページ目（FR-023、research.md R16-1）
2. 詳細から「一覧に戻る」で、絞り込み・キーワード・ページ番号を保つ。最後のページを超えたら最後のページ（FR-024、R16-2・R16-3）
3. 登録の直後に「申込を登録しました」と3つのボタン。詳細の「審査中にする」は出さない（FR-025、R16-4）
4. 登録フォームの6項目に「*」と「* は必須項目です」。読み上げでは項目名と「必須」が1回ずつ（FR-026、R16-5）

- **【決めてほしい】**：R15（R15-1 タブを押したとき、R15-2 登録の画面から戻るとき、に条件を保つか消すか）。
  **2026-11-30 にユーザーが決定：R15-1 は案B を一部変えたもの（状態とキーワードは保ち、ページだけ1ページ目に戻す）、R15-2 は案A（すべて保つ）。**
  申込管理のタブの中のどの戻り方でも状態とキーワードは保ち、条件がすべて消えるのは別のタブから戻ったときだけ。
  保って戻ったときは、選ぶ欄・入力欄に保っている条件が出ていることをテストで確かめる（plan のレビューでユーザーが指示）。
- **【提案】**：R16-1〜R16-5。違えば直す。

### 技術の前提（変わるところだけ）

| 項目 | 内容 | 根拠 |
|---|---|---|
| 変える範囲 | `frontend/src` だけ。バックエンド・`V2` は変えない | R16-3（API で直さない理由） |
| テスト | Vitest（画面）。新しい画面の部品は、隣に `*.test.tsx` を置く | 原則I、R1 |
| カバレッジ | フロントの行・分岐とも90%以上（今は100%）。新しい除外はない | 原則II |
| 色 | `tokens.css` の既存の変数だけ。`contrast.test.ts` の `PAIRS` に、使う場所の2行を足す | R16-5、FR-026 |

### Constitution Check（2026-11-30 の追加分）

| 原則 | 確認すること | 結果 |
|---|---|---|
| I. TDD必須 | テストを先に書けるか | OK：4つとも jsdom で確かめられる（タブのクリック・表示の切り替え・フォーカス・属性・ラベルの文字）。見た目（「*」の色・すき間）だけは画面で確かめる |
| II. カバレッジ90% | | OK：最後のページに直す分岐、タブを2回押す分岐にもテストを書く |
| III. BigDecimal | 金額を扱うか | 対象外：金額の計算・表示は変えない |
| IV. ダミー | | OK：テストの値は R11 の架空の値だけ |
| V〜VII | | 変わらない |
| VIII. シンプルさ | 範囲外のものを作らないか | OK：ルーター・確認のダイアログ・入力の一時保存は作らない。API は変えない |
| IX. 日本語 | | OK |

違反はない。

### ソースコード（変えるもの）

```text
frontend/src/
├── App.tsx                                   #（変）選んでいる「申込管理」タブを押したら、ApplicationPage に backToListSignal で知らせる（R16-1）
├── App.test.tsx                              #（変）テストを足す
├── index.css                                 #（変）.field-label・.required-mark・.required-note（R16-5）
├── styles/contrast.test.ts                   #（変）PAIRS に2行（R16-5）
└── features/application/
    ├── ApplicationPage.tsx                   #（変）一覧の条件を覚える（R16-2）、登録の直後の表示（R16-4）
    ├── ApplicationList.tsx                   #（変）initialQuery・onQueryChange、最後のページに直す（R16-2・R16-3）
    ├── ApplicationForm.tsx                   #（変）「*」・aria-required・「* は必須項目です」（R16-5）
    ├── RegistrationComplete.tsx              #（新）「申込を登録しました」と3つのボタン（R16-4）
    ├── types.ts                              #（変）一覧の条件の型 ListQuery（status・keyword・page）を足す（R16-2）
    └── *.test.tsx                            #（変・新）
```

### 既存のテストで期待値が変わるもの（要件が変わったため）

| テスト | 今の期待値 | 新しい期待値 | 理由 |
|---|---|---|---|
| `ApplicationPage.test.tsx`「登録が成功すると、その申込の詳細が出る」 | 詳細（見出し「申込番号 A00000001」）が開き、`getDetail` を呼ぶ | 「申込を登録しました」と3つのボタンが出て、詳細は開かず `getDetail` を呼ばない。「申込詳細を見る」を押すと詳細が開き、`getDetail('A00000001')` を呼ぶ | FR-025 |

ほかの既存のテスト（`ApplicationList.test.tsx`・`ApplicationListSearch.test.tsx`・`App.test.tsx` の既存のもの）は、期待値を変えずに通す（R16-2 で prop を省略できる形にする理由）。
`ApplicationForm.test.tsx` の `getByLabelText('氏名（漢字）')` なども、期待値を変えない（「*」を `<label>` の外に置き、ラベルの文字を変えないため。R16-5。2026-11-30 に表から外した）。

### 実装の順番（tasks.md の Phase 11 への引き継ぎ）

1. 必須の印（FR-026）：ほかと独立していて、`ApplicationForm` だけで閉じる
2. 登録の直後の画面（FR-025）：`RegistrationComplete` → `ApplicationPage`
3. 一覧の条件を保つ・最後のページ（FR-024）：`ApplicationList` → `ApplicationPage`
4. タブで一覧に戻る（FR-023）：3 のあと（3 で覚えた条件を使うため。R15-1 は案B）
5. 確認と PR：quickstart.md 8、`./mvnw verify`、スキル②（pre-pr-check）

### 人が決めたこと（2026-11-30 の追加分）

| # | 決めたこと | 決定 | 日付 | 参照 |
|---|---|---|---|---|
| 10 | 登録フォームの入力の途中でタブを押したとき | 確認せずに一覧に戻り、入力は消す（手早く戻れることを優先） | 2026-11-30 | spec FR-023 |
| 11 | 選んでいる「申込管理」タブを押したときに、一覧の条件を保つか消すか | 案B を一部変えたもの：状態とキーワードは保ち、ページだけ1ページ目に戻す（AIの推奨は案A：消す。ユーザーが案B を選び、plan のレビューでページだけ戻す形に変えた） | 2026-11-30 | R15-1、R16-1 |
| 12 | 登録の画面から「一覧に戻る」のとき、一覧の条件を保つか消すか | 案A：保つ（推奨どおり） | 2026-11-30 | R15-2 |
| 13 | 条件を保って戻ったときの表示 | 「状態」の選ぶ欄とキーワードの入力欄に、保っている条件が出ていることをテストで確かめる（登録した申込が絞り込みで見えない理由に気づけるように） | 2026-11-30 | spec FR-024、R16-2、tasks T102・T103 |
| 14 | FR-026 の読み上げとテストの形 | 「*」は `aria-hidden` で `<label>` の外に置く。「必須」は `aria-required` だけで伝え、名前は「氏名（漢字）」のまま（「必須」を2回読ませない）。テストは名前と `toBeRequired()` で確かめる。生年月日は `getByLabelText(/^生年月日/)` ＋ `toHaveAccessibleName` のまま | 2026-11-30 | R16-5 |

## 2026-12-01 の追加：承認・否決のあとの差し戻し（FR-027〜FR-032）

**Branch**: `feature/decision-correction` | **Date**: 2026-12-01 | **Spec**: [spec.md](spec.md) の FR-015・FR-018・FR-027〜FR-032、US3-7・US3-9〜US3-16
| **ADR**: [0013](../../docs/adr/0013-承認・否決のあとの差し戻し.md)（Accepted）

### 概要

相手のメンバーの要望で、承認・否決を確定したあとに、理由を入力して「審査中」に差し戻し、そこから選び直せるようにする（案B。ユーザーが決定）。
変更履歴は書き換えず、差し戻しを新しい1行として足す。

- **DB**：変更履歴の表に列 `correction_reason` と `CHECK` を、Flyway の `V3__status_history_correction_reason.sql` で足す（ユーザーが決定。research.md R19、data-model.md 8.1）。
  V2 の「否決の理由は否決の行だけ」の制約は変えない。
- **ドメイン**：`CardApplication.correct(…)` を足す。`changeStatus` は、承認・否決からの変更を「先に差し戻してください」で止める（R19、data-model.md 8.2）。
- **API**：差し戻し専用の `POST /api/card-applications/{n}/corrections` を足す（R17 案B）。409 の止め方は今の `version` のまま（R4）。
  `status-changes` では承認・否決を審査中に戻せないままにし、`corrections` は承認・否決の申込だけを受け付ける（spec FR-032）。
- **画面**：承認・否決の詳細に差し戻しの欄を出し、入力してから画面の中で確認する（R18 案A）。変更履歴の列「否決の理由」を「理由」にまとめ、「否決：…」「差し戻し：…」と出す（R20）。

**ユーザーが決めたこと（2026-12-01）**：Must、回数の上限なし、差し戻しの理由は500文字まで、DB は `correction_reason` の列を足す（V3）。

**2026-12-01 の plan のレビューで決めたこと**：R17 は案B、R18 は案A（どちらも推奨どおり）。R19（`isFinal` → `isDecided`）・R20（履歴の列「理由」）も採用。
あわせて、`status-changes` で承認・否決を審査中に戻せないこと、`corrections` は承認・否決の申込だけを受け付けることを、spec（FR-032・US3-16）・contracts・テストに入れる。
ADR 0013 を Accepted にした。

### 技術の前提（変わるところだけ）

| 項目 | 内容 | 根拠 |
|---|---|---|
| 保存 | Flyway の `V3__status_history_correction_reason.sql` を足す。`V1`・`V2` は変えない。EC2 では、デプロイのときに Flyway が V3 を当てる | [ADR 0011](../../docs/adr/0011-DB.md)、R19 |
| 追加する依存ライブラリ | なし | 原則VIII |
| API | 5つになる（差し戻しを足す） | R17 |
| テスト | 今までと同じ（ドメインの単体テスト、Testcontainers の API・リポジトリ・同時の操作、Vitest の画面） | R21 |
| カバレッジ | 行・分岐とも90%以上。新しい除外はない | 原則II |

NEEDS CLARIFICATION は残っていない。plan の【決めてほしい】（R17・R18）も決まった。

### Constitution Check（2026-12-01 の追加分）

| 原則 | 確認すること | 結果（設計前） | 結果（設計後） |
|---|---|---|---|
| I. TDD必須 | テストを先に書けるか | OK：差し戻しの可否はドメインの単体テストにできる | OK：ドメイン（`correct` の4通り、`changeStatus` の16通り）・入力チェックは単体テスト、V3 の制約・409・同時の差し戻しは Testcontainers のテスト、確認の流れは Vitest で、どれもテスト → 実装の順にできる（R21） |
| II. カバレッジ90% | | OK | OK：確認の「やめる」、409、`NOT_DECIDED`、理由の表示の分岐にもテストを書く |
| III. BigDecimal | 金額を扱うか | 対象外：年収の扱いは変えない | 対象外 |
| IV. ダミー | 個人情報を扱うか | 対象：差し戻しの理由に個人のことが書かれうる | OK：差し戻しの理由を R11-1 の対象に足し、新しい record の `toString` に出さない。例とテストは架空の値だけ |
| V. APIでつなぐ・1 jar | | OK：画面は API だけを使う | OK |
| VI. PRを通す | | OK：PR の前にスキル②（pre-pr-check）を使い、結果を PR の説明文に貼る | OK |
| VII. 秘密情報 | | OK：変わらない | OK |
| VIII. シンプルさ | 範囲外のものを作らないか | OK：差し戻しは spec に入った（FR-027〜FR-032）。直接の入れ替え（ADR 0013 の案A）・権限の区別（認証がない）は作らない | OK：依存ライブラリ・申込の表の列・索引は足さない。履歴のページ分けもしない（R20） |
| IX. 日本語 | | OK | OK |

違反はない。

### ソースコード（変えるもの）

```text
src/main/resources/db/migration/
└── V3__status_history_correction_reason.sql    #（新）correction_reason の列と CHECK（data-model.md 8.1）

src/main/java/com/example/cardpayment/cardapplication/
├── domain/
│   ├── ApplicationStatus.java                  #（変）isFinal → isDecided
│   ├── CardApplication.java                    #（変）correct を足す。changeStatus の理由の名前（R19）
│   ├── StatusHistoryEntry.java                 #（変）correctionReason
│   └── StatusTransitionException.java          #（変）CORRECTION_REQUIRED・NOT_DECIDED
├── repository/CardApplicationRepository.java   #（変）履歴の INSERT・SELECT に correction_reason
├── service/CardApplicationService.java         #（変）correct。changeStatus と共通の流れをまとめる
└── web/
    ├── CardApplicationController.java          #（変）POST …/corrections、遷移のメッセージ
    ├── CorrectionRequest.java                  #（新）
    ├── CorrectionInputValidator.java           #（新）staffName → correctionReason → version
    ├── ValidCorrection.java                    #（新）
    └── StatusHistoryResponse.java              #（変）correctionReason

frontend/src/features/application/
├── api.ts                                      #（変）correct（POST …/corrections）。400・404・409 は changeStatus と同じ形で返す
├── types.ts                                    #（変）StatusHistory に correctionReason、差し戻しのリクエストと項目名の型
├── StatusChangeForm.tsx                        #（変）承認・否決のとき（nextActions が空のとき）、「変えられません」の代わりに差し戻しの欄を出す。
│                                               #      statusLabels.ts の NEXT_ACTIONS は変えない（差し戻しは状態の変更の操作ではない。FR-032。analyze の I1）
├── CorrectionForm.tsx                          #（新）担当者名・理由・「差し戻す」→ 画面の中の確認 →「差し戻しを確定する」「やめる」（R18）
└── ApplicationDetail.tsx                       #（変）履歴の列「理由」と「否決：…」「差し戻し：…」（R20）
```

`index.css` は、確認の枠に今の部品（`.notice` など）で足りなければ1つだけ足す。色は `tokens.css` の変数だけ（足したら `contrast.test.ts` にも）。

### 既存のテストで期待値が変わるもの（要件が変わったため）

| テスト | 今の期待値 | 新しい期待値 | 理由 |
|---|---|---|---|
| `CardApplicationTest`（16通り） | 承認・否決から → `ALREADY_DECIDED` | `CORRECTION_REQUIRED` | FR-015、R19 |
| `ApplicationStatusTest` | `isFinal` | `isDecided`（中身は同じ） | R19 |
| `CardApplicationApiTest`「審査が終わった申込の状態は変えられない」 | 400「審査が終わった申込の状態は変えられません」 | 400「承認・否決を変えるときは、先に「審査中」に差し戻してください」 | US3-7、contracts 4 |
| `StatusChangeForm.test.tsx`（245〜253行あたり） | 承認・否決で「審査が終わった申込の状態は変えられません」 | 差し戻しの欄が出る | FR-027、R18 |
| `ApplicationDetail.test.tsx`（履歴の見出し、255・382行あたり） | 列「否決の理由」、セルは理由だけ。API の 400 の文 | 列「理由」、セルは「否決：…」。API の 400 の文は新しい文 | FR-018、R20 |
| `SchemaMigrationTest` | V2 だけ | 「FlywayがV2を当てている」は残し、V3 と新しい制約のテストを足す | R21 |

ほかの既存のテスト（`ConcurrentStatusChangeTest`・`StatusChangeInputValidatorTest`・`CardApplicationRepositoryTest` など）は、期待値を変えずに通す（テストを足すだけ）。
`StatusHistoryEntry`・`StatusHistoryResponse` の引数が1つ増えるので、それらを作っているテストのコードは直す（確かめる中身は変えない）。

### 実装の順番（tasks.md への引き継ぎ）

各ステップは TDD（原則I）で進める。

1. **DB**：`SchemaMigrationTest` に V3 のテスト → `V3__status_history_correction_reason.sql`。
2. **ドメイン**：`ApplicationStatus`・`StatusTransitionException`・`StatusHistoryEntry`・`CardApplication.correct`（R19、data-model.md 8.2）。
3. **リポジトリとサービス**：履歴の `correction_reason`、`CardApplicationService.correct`（version・`UPDATE`・履歴を `changeStatus` と共通に）。
4. **API**：`CorrectionInputValidator` → `POST …/corrections` → 404・409・`NOT_DECIDED`、同時の差し戻し。`status-changes` のメッセージの変更。
5. **画面**：`api.ts`・`types.ts` → 履歴の表示（R20）→ `CorrectionForm`（入力 → 確認 → 確定・やめる・409・400）→ `StatusChangeForm` に組み込む。
6. **確認と PR**：[quickstart.md](quickstart.md) の 9、`./mvnw verify`、個人情報の `grep`（R11-1 に差し戻しの理由を足して）。
   PR の前にスキル②（pre-pr-check）を使い、結果を PR の説明文に貼る。デプロイのあと、EC2 で V3 と画面を確かめる。

### 人が決めたこと（2026-12-01 の追加分）

| # | 決めたこと | 決定 | 日付 | 参照 |
|---|---|---|---|---|
| 15 | 訂正の形 | 案B：承認・否決を審査中に差し戻し、そこから選び直す（直接の入れ替えはしない） | 2026-12-01 | ADR 0013 |
| 16 | 差し戻しの理由の DB の持ち方 | 履歴の表に `correction_reason` の列と `CHECK` を足す（V3）。`rejection_reason` は変えない | 2026-12-01 | ADR 0013、R19 |
| 17 | 優先度・回数・理由の長さ | Must、回数の上限なし、理由は500文字まで | 2026-12-01 | spec の Assumptions |
| 18 | API の形 | 案B：差し戻し専用の `POST …/corrections`。`status-changes` では承認・否決を審査中に戻せない。`corrections` は承認・否決の申込だけ（申込・審査中は 400） | 2026-12-01 | R17、spec FR-032 |
| 19 | 画面の中の確認の出し方 | 案A：入力してから、画面の中で確認する | 2026-12-01 | R18 |
| 20 | 状態の名前 | `isFinal` を `isDecided` に変える | 2026-12-01 | R19 |
| 21 | 履歴の理由の表示 | 列を「理由」にまとめ、「否決：…」「差し戻し：…」と種類を付ける | 2026-12-01 | R20 |
| 22 | ADR 0013 | Accepted | 2026-12-01 | ADR 0013 |

## Complexity Tracking

constitution の違反はないので、記入なし。
