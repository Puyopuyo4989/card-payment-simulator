# 実装計画：申込管理の担当者のログイン

**Branch**: `feature/staff-auth` | **Date**: 2026-12-03 | **Spec**: [spec.md](spec.md)

**Input**: `specs/004-staff-auth/spec.md` の機能仕様

**この計画の位置づけ**: 技術の前提は `docs/adr/` の ADR と、003（申込管理）の計画に従う。これまでに決めたことは引き継ぎ（research.md R1）、
**新しく決める必要があることだけ**を [research.md](research.md) に書いた。

- **【決めてほしい】**（R2〜R6）：spec の「plan への引き継ぎ」と ADR 0014 が plan に任せたもののうち、作りや運用が大きく変わる5つ。
  **2026-12-03 に、すべて AI の推奨（案A）に決まった**（下の「人が決めたこと」）。data-model.md・contracts・quickstart.md は、この案で書いてある。
- **【提案】**（R7〜R15）：AI の案。

## 概要

申込管理（画面と API）を、ログインした担当者だけが使えるようにする。分割払い・リボ払いのシミュレーションは、今までどおりログインなしで使える。
状態の変更と差し戻しの担当者名は、入力欄をなくし、ログインした担当者から自動で記録する。

- Spring Security を入れ、サーバーのセッションと CSRF の対策でログインを守る（ADR 0014）。ログインは `formLogin` を使い、受け取りはフォームの形（`application/x-www-form-urlencoded`）、返すのは JSON にする（R8）。
- 担当者の表と、変更履歴の `staff_id` の列を、Flyway の `V4__staff.sql` で足す（R2、data-model.md 1）。
- 最初の担当者は、起動のときに、担当者が0人なら環境変数から作る。値がない・誤りなら起動を止める（R10、data-model.md 3）。
- パスワードは BCrypt（`{bcrypt}` 付き）で保存する。使える文字は半角の英数字と記号だけ（R4）。
- 画面は、申込管理のタブにログインの画面・ログイン中の表示・ログアウトを足し、状態の変更と差し戻しから担当者名の入力欄を消す（R11）。

## 技術の前提（Technical Context）

| 項目 | 内容 | 根拠 |
|---|---|---|
| 言語／バージョン | Java 25、TypeScript 7.0.2、Node.js 24 | これまでと同じ（R1） |
| 主なフレームワーク | Spring Boot 4.1 系（Web MVC・`JdbcClient`）、**Spring Security（Spring Boot 4.1 が管理する版）**、React 19.3.1 | ADR 0001・0014 |
| 追加する依存ライブラリ | `spring-boot-starter-security`、テスト用に `spring-security-test`。画面は追加なし。途中で一時的に `spring-security-crypto`（starter に含まれるもの）を足し、starter を足したら消す（tasks T012・T018。最初の担当者のハッシュを、既存のテストを落とさずに先に作るため） | ADR 0014、R1 |
| 保存 | PostgreSQL 18.6。Flyway の `V4__staff.sql`（担当者の表、変更履歴の `staff_id`）。セッションは Tomcat のメモリ | ADR 0011、R2・R7 |
| パスワード | BCrypt（cost 10、`DelegatingPasswordEncoder` の `{bcrypt}`）。12〜64文字、半角の英数字と記号だけ | R4 |
| テスト | JUnit 5 ＋ AssertJ（値の確かめ）、`@SpringBootTest` ＋ MockMvc ＋ `spring-security-test` ＋ Testcontainers（ログイン・401・403・担当者名の記録）、Vitest（画面） | R1・R5 |
| テストの担当者 | `TestcontainersConfiguration` の `DynamicPropertyRegistrar` で、架空の値を渡す。担当者の表は `TRUNCATE` しない | R5 |
| カバレッジ | 行・分岐とも90%以上。新しい除外はない | 原則II、ADR 0006 |
| 動く場所 | 開発：Codespaces。本番：EC2 上の docker compose（HTTP のまま。ADR 0015） | ADR 0004・0009・0015 |
| 種類 | Web アプリ。API 3つ（ログイン・ログアウト・ログイン中の担当者）を足し、申込管理の API 2つ（状態の変更・差し戻し）のリクエストを変える。1 jar | 原則V |
| 性能の目標 | ログインの画面から30秒以内に一覧を見られる。BCrypt の照合は1回 0.1 秒ほど | SC-007、R15 |
| 制約 | ログインの回数制限なし（IP の制限で守る）。HTTPS なし（Cookie に `Secure` を付けない）。役割なし。パスワードとログインIDの実際の値をコミットしない | spec の Assumptions、ADR 0015、原則VII |
| 規模 | 表1つ＋列1つ、API 3つ、画面1つ（ログイン）、担当者は1人 | spec |

NEEDS CLARIFICATION はない。R2〜R6 は 2026-12-03 に決まった。R4 にあわせて、spec の FR-015 の表に「半角の英数字と記号だけ、空白を含まない」を足した。

## Constitution Check

*Phase 0 の前に確認し、Phase 1 の設計のあとに再確認した。*

| 原則 | 確認すること | 結果（設計前） | 結果（設計後） |
|---|---|---|---|
| I. TDD必須 | テストを先に書く順で進められるか | OK：最初の担当者の値の確かめは Spring なしの単体テストにできる。ログイン・401・403 は MockMvc で先に書ける | OK：値の確かめ（data-model.md 3）→ 担当者の表とリポジトリ → 最初の担当者 → セキュリティの設定 → 担当者名の自動の記録 → 画面、の順に、どれもテストを先に書ける（下の「実装の順番」） |
| II. カバレッジ90% | 計測できる構成か | OK：ADR 0006 の設定のまま | OK：失敗の応答（400・401・403）、起動を止める場合、期限切れの画面に、それぞれテストの方法を決めた（R5・R12）。新しい除外はない |
| III. 金額は BigDecimal | 金額を扱うか | 対象外：金額を扱わない | 対象外のまま。シミュレーションの計算は変えない |
| IV. ダミーだけ | 本物の個人情報を使わないか | OK：担当者名・ログインIDは架空の値（例：「テスト 担当A」・`test-staff-a`） | OK：テストの値も架空。パスワードとログインIDをログに出さない（R13） |
| V. API・1リポジトリ・1jar | 構成が変わらないか | OK：同じ jar、同じオリジン | OK：ログインも API（`/api/auth/*`）。画面は API だけでつなぐ |
| VI. 変更は PR | PR で入れるか | OK | OK：PR の前にスキル②（pre-pr-check） |
| VII. 秘密情報をコミットしない | パスワードを入れないか | **要注意**：最初の担当者のパスワードが要る | OK：本番と手元の値は `.env`（コミットしない）と環境変数だけ。`.env.example` には項目の名前だけ。テストの値は架空で、テストの中だけで使う（R5。gitleaks に止められないかを最初のコミットで確かめる） |
| VIII. MVP の範囲外は作らない | 作りすぎていないか | OK：登録の画面・役割・回数制限・パスワードの再設定は作らない | OK：Spring Session・Argon2・自前のログインのコントローラーを入れない（R4・R7・R8） |
| IX. 日本語 | 文書は日本語か | OK | OK |

違反はない。Complexity Tracking は空。

## プロジェクトの構成

### 文書（この機能）

```text
specs/004-staff-auth/
├── spec.md
├── plan.md              # この文書
├── research.md          # R1〜R15（R2〜R6 は【決めてほしい】）
├── data-model.md        # 表（V4）、担当者の型、最初の担当者の値、ログインの入力、セッション
├── quickstart.md        # 手での確かめ方、パスワードを変える手順、EC2 へのデプロイの前の準備
├── contracts/
│   ├── auth-api.md                     # ログイン・ログアウト・ログイン中の担当者、401・403、CSRF
│   └── card-application-api-changes.md # 003 の API の変わるところ（staffName をなくす）
├── checklists/requirements.md
└── tasks.md             # /speckit-tasks で作る
```

### ソースコード（変えるもの・足すもの）

```text
pom.xml                                         # spring-boot-starter-security、spring-security-test を足す
.env.example                                    # APP_INITIAL_STAFF_* の3つを足す（値は書かない）
compose.prod.yaml                               # app に APP_INITIAL_STAFF_* を渡す（${…:-} で、なくてもよい形。担当者がいれば要らないため）
src/main/resources/
├── application.properties                      # server.servlet.session.timeout=30m、Cookie の設定、app.initial-staff.* の読み込み
├── db/migration/V4__staff.sql                  # 担当者の表、変更履歴の staff_id（data-model.md 1）
└── static/error/404.html・4xx.html・5xx.html   # 画面で開いたときのアプリのエラーの画面（Whitelabel を出さない。FR-023、T063・T064）
src/main/java/com/example/cardpayment/
├── staff/                                      # 新しく作る
│   ├── domain/        Staff、LoggedInStaff、InitialStaffSettings（値と確かめ。data-model.md 3）
│   ├── repository/    StaffRepository（JdbcClient）
│   ├── service/       InitialStaffCreator（ApplicationRunner。R10）、StaffDetailsService（UserDetailsService。R8）
│   └── web/           AuthController（GET /api/auth/me）、ログインの成功・失敗・未ログインのハンドラー（JSON。R8・R9）
├── common/config/SecurityConfig.java           # SecurityFilterChain、PasswordEncoder、CSRF（R6・R9・R14）
├── common/web/ApiExceptionHandler.java         # 403・401 の Problem Details をそろえる（必要なら）
└── cardapplication/
    ├── domain/        StatusHistoryEntry（staffId を足す）、CardApplication（Operator を受ける）、Operator（新しく作る）
    ├── repository/    CardApplicationRepository（staff_id を書く・読む）
    ├── service/       CardApplicationService（Operator を受ける）
    └── web/           CardApplicationController（@AuthenticationPrincipal から Operator）、
                       StatusChangeRequest・CorrectionRequest・各 Validator・Valid*・OperationInputRules（staffName をなくす）
src/test/java/com/example/cardpayment/
├── TestcontainersConfiguration.java            # 最初の担当者の値を渡す（R5）
├── staff/…                                     # 値の確かめ、リポジトリ、最初の担当者、ログイン・ログアウト・me の API
├── common/config/SecurityConfigTest.java       # ログインが要る・要らないの一覧（contracts の表）、401・403、セッション ID の付け替え
├── common/web/ErrorPageTest.java               # 画面で開いたときのエラーの画面（404・4xx・5xx）、API の JSON と 401 は変わらない（T063・T064）
└── cardapplication/…                           # 既存の API のテストに、ログインと CSRF を足す。担当者名の期待値を変える
frontend/src/
├── App.tsx                                     # 狭い幅でアプリの見出しを <wbr> の位置でだけ折り返す（T060）
├── index.css                                   # 申込管理の上の行（新規登録は左、ログイン中・ログアウトは右端。T059）、狭い幅で見出し・タブ・ボタンを言葉の途中で折り返さない・一覧の表は横スクロール（T060）。
│                                               # 担当者名だけは、収まらないとき言葉の途中でも折り返す（FR-022、T062）。ログアウトの失敗の知らせの位置（T061）
├── features/auth/                              # 新しく作る：LoginForm、useAuth（me・ログイン・ログアウト）、csrf（Cookie を読む）、api
└── features/application/
    ├── ApplicationPage.tsx                     # ログインしていなければ LoginForm。ログイン中の表示とログアウト（並びは T059）。送信中のボタンと失敗の知らせ（FR-021、T061・T064）
    ├── ApplicationList.tsx                     # 一覧の表に list-table を付け、セルを折り返さず横スクロールにする（T060）
    ├── api.ts・types.ts                        # 401 を unauthorized に。POST に X-XSRF-TOKEN
    ├── StatusChangeForm.tsx・CorrectionForm.tsx # 担当者名の入力欄を消す
    └── *.test.tsx                              # 担当者名の入力をなくす、401 のときの表示
specs/003-card-application/                      # spec・contracts を、004 spec の「003 の要件の変更」の表のとおりに直す（Q3: A。実装の PR で）
specs/001-installment-simulation/spec.md         # FR-023（狭い幅で言葉の途中で折り返さない・表は横スクロール）を足す（T060。2026-12-07 にユーザーが決定）
```

T059・T060 は、T054 の画面の確認のあとに足した直し（2026-12-04・12-07。tasks.md に記録）。
T061〜T064 は、PR #47 と PR #62 のコードレビューの Minor の直し（2026-12-14。spec FR-021〜FR-023、tasks.md の Phase 7）。
E2E は `e2e/tests/error-page.spec.ts`（`/login` でアプリのエラーの画面が出る）を足した。

**Structure Decision**: 今のパッケージの分け方（機能ごとに `domain`・`repository`・`service`・`web`）に合わせ、担当者を `staff` という新しい機能のパッケージにする。
セキュリティの設定は、シミュレーションと申込管理の両方にかかるので `common/config` に置く。画面も `features/auth` を足す。

## 設計の要点

### ログインが要る範囲（R14、contracts の表）

`/api/installment-simulations`・`/api/revolving-simulations`・`/actuator/health`・`/error`・静的なファイル・`/api/auth/login`・`/api/auth/logout` だけを許し、
**それ以外はすべてログインが要る**（足し忘れても守る側に倒れる）。表どおりかを、1つのテストのクラスでまとめて確かめる。

### 401 と 403（R9）

ログインしていない API は 401（リダイレクトしない）。CSRF のトークンがないのは 403。どちらも Problem Details。
期限切れはサーバーでは区別せず、画面が「ログインしていたのに 401」から判断する。

### 担当者名の自動の記録（spec FR-018〜FR-020、R2、data-model.md 2）

コントローラーが `@AuthenticationPrincipal LoggedInStaff` から `Operator`（ID と名前）を作り、サービスとドメインに渡す。
リクエストの `staffName` は、項目ごとなくす（Jackson は知らない項目を無視するので、送られてもエラーにならず、使われない）。
変更履歴には `staff_id` と `staff_name`（写し）を書く。この機能の前の行は変えない。

### 最初の担当者（R10、data-model.md 3）

`ApplicationRunner` で、担当者が0人のときだけ、値を確かめて作る。誤りは項目の名前だけを出して起動を止める。
値の確かめ（`InitialStaffSettings`）は Spring に依存しない型にして、単体テストで境界（11・12・64・65文字、全角、空白）を確かめる。

### 30分の期限と、シミュレーションで延びるか（R12）

**実装の最初に確かめる。** シミュレーションのリクエストで期限が延びると分かったら、作業を止めて人に聞く（spec の Assumptions を直すか、延びない設定にするか）。

**結果（2026-12-03、research.md R16）**：延びる（Tomcat の層で更新される）。spec の Assumptions を「延びる」に直し、延ばさない設定は作らない（ユーザーが決定）。

### Spring Security の API の確かめ（R8・R9）

`csrf.spa()` の有無、`formLogin` の成功・失敗のハンドラーの差し替え、`$2y$` のハッシュを読めるか（R3）は、Spring Boot 4.1 が持つ Spring Security の版で、
実装の最初にテストで確かめる。思っていたのと違ったら、作業を止めて人に報告する。

### 既存のテストで変わるもの

- 申込管理の API のテスト（`CardApplicationApiTest`・`CardApplicationSearchApiTest`・`ConcurrentStatusChangeTest`）：リクエストに、ログイン中の担当者（`spring-security-test` の
  `authentication(…)` に `LoggedInStaff` を入れる）と `csrf()` を足す。状態の変更・差し戻しのリクエストから `staffName` をなくし、履歴の担当者名の期待値をテストの担当者の名前にする。
- 担当者名の入力チェックのテスト（`StatusChangeInputValidatorTest`・`CorrectionInputValidatorTest` の `staffName` の部分）：なくなる（要件が変わったため。spec「003 の要件の変更」）。
- ドメイン・サービス・リポジトリのテスト：`staffName` の文字の代わりに `Operator` を渡す。リポジトリは `staff_id` を確かめる。
- `SchemaMigrationTest`：V4 の表と列と制約を足す。
- シミュレーションのテスト（`@WebMvcTest`）：**変えない**（R6 案A のとき。spec SC-004）。ただし、`@WebMvcTest` は `SecurityFilterChain` を読み込むので、
  `SecurityConfig` が担当者のリポジトリなど DB の Bean に依存しないようにする（`UserDetailsService` は別のクラスに置く）。
- 画面のテスト（`StatusChangeForm.test.tsx`・`CorrectionForm.test.tsx`・`ApplicationDetail.test.tsx`・`ApplicationPage.test.tsx`）：担当者名の入力をなくす。`ApplicationPage` はログインの状態のモックが要る。

## 実装の順番（tasks.md への引き継ぎ）

1. **確かめ（Spring Security の版）**：`csrf.spa()`、`formLogin` の JSON のハンドラー、`$2y$` のハッシュ、シミュレーションで期限が延びるか（R3・R8・R9・R12）。違ったら止まって報告する。
2. 依存を足す（`pom.xml`）。この時点で、すべての API がログインを求めるようになり、既存のテストが落ちる。**依存を足すのと、SecurityConfig（シミュレーションと health を許す）を同じ変更で入れる。**
3. V4 と担当者のリポジトリ（テスト → 実装）。`SchemaMigrationTest` を足す。
4. 最初の担当者の値の確かめ（単体テスト → 実装）→ `ApplicationRunner`（テスト → 実装）→ `TestcontainersConfiguration` に値を足す。
5. ログイン・ログアウト・me の API と、401・403・ログインが要る範囲（テスト → 実装）。
6. 担当者名の自動の記録：ドメイン → サービス → リポジトリ → コントローラー（テスト → 実装）。既存のテストを、ログインと CSRF を付けた形に直す。
7. 画面：CSRF のヘッダー → ログインの画面と状態 → 期限切れ → 担当者名の入力欄をなくす（テスト → 実装）。
8. `.env.example`・`compose.prod.yaml`・003 の spec と contracts（004 spec の表のとおり）・ADR の README を直す。
9. quickstart のとおりに手で確かめる。PR の前にスキル②。**マージの前に、人が EC2 の `.env` に値を足す**（quickstart.md 7）。

## 人が決めたこと

2026-12-03 に、ユーザーが5つとも AI の推奨（案A）に決めた。

| # | 内容 | 決まった案 | 反映したところ |
|---|---|---|---|
| 1 | R2 変更履歴と担当者のつなぎ方 | 案A：`staff_id`（NULL 可）を足し、名前の写しも持つ | data-model.md 1.2・2、V4 |
| 2 | R3 パスワードを変える手順 | 案A：ハッシュだけを書き換える | quickstart.md 6 |
| 3 | R4 パスワードに使える文字 | 案A：半角の英数字と記号だけ（空白なし） | spec FR-015（足した）、data-model.md 3 |
| 4 | R5 テストの担当者の値 | 案A：`TestcontainersConfiguration` で渡す | plan、tasks |
| 5 | R6 CSRF をかける範囲 | 案A：シミュレーションの API は外す | contracts の表、SecurityConfig |

同じ日に、ユーザーが次も決めた。

- 実装の最初に確かめる4つ（`csrf.spa()`、`formLogin` の JSON、`$2y$` のハッシュ、シミュレーションで期限が延びるか）は、tasks の最初のタスクにする。
- tasks の各タスクには、何を満たしたら完了かを書く。

## Complexity Tracking

違反はないので、書くことはない。
