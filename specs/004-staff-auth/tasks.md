---
description: "申込管理の担当者のログインのタスク一覧"
---

# タスク：申込管理の担当者のログイン

**Input**: `specs/004-staff-auth/` の設計文書

**Prerequisites**: [plan.md](plan.md)、[spec.md](spec.md)、[research.md](research.md)、[data-model.md](data-model.md)、
[contracts/auth-api.md](contracts/auth-api.md)、[contracts/card-application-api-changes.md](contracts/card-application-api-changes.md)、[quickstart.md](quickstart.md)

**Tests**: constitution 原則I（TDD必須）により、すべての本番コードの前に、失敗するテストを書く。テストのタスクは、対応する実装のタスクより前に置いている。
テストを書いたら、**実装の前に失敗すること（red）を確かめる**。型・SQL（Flyway）・設定（`application.properties`・`pom.xml`）も本番のものなので、
それを使うテストを先に書き、コンパイルの失敗やテストの失敗を red とする。進め方は Superpowers の test-driven-development に従う（ADR 0007）。

**完了の条件**: 各タスクの「**完了の条件**」をすべて満たしたら、印（`[x]`）を付ける（2026-12-03 にユーザーが指示）。
満たせないとき・plan と違う事実が分かったときは、印を付けずに作業を止め、人に報告する。

**Organization**:

| フェーズ | 内容 |
|---|---|
| Phase 1 | **実装の前の確かめ（4つ）**。plan が前提にした Spring Security の動きを確かめる。結果が違ったら止まる（2026-12-03 にユーザーが指示） |
| Phase 2 | Foundational：DB（V4）、担当者、最初の担当者、Spring Security の土台（ログインが要る範囲・401・403）、既存のテストの直し |
| Phase 3 | US1 ログインして申込管理を使う（P1）🎯 MVP |
| Phase 4 | US2 操作した担当者を自動で記録する（P2） |
| Phase 5 | US3 ログアウトと、操作のない時間による期限切れ（P3） |
| Phase 6 | 仕上げ：設定ファイル、003 の文書、確認、PR |

## 書き方：`[ID] [P?] [Story] 内容`

- **[P]**：並行して進められる（別のファイルで、終わっていないタスクに依存しない）
- **[Story]**：どのユーザーストーリーのタスクか（US1〜US3）

## パスの決まり

- `{main}` ＝ `src/main/java/com/example/cardpayment`、`{test}` ＝ `src/test/java/com/example/cardpayment`
- `{ca}` ＝ `cardapplication`、`{staff}` ＝ `staff`（新しいパッケージ。plan の「ソースコード」）
- `{fe}` ＝ `frontend/src/features/application`、`{auth}` ＝ `frontend/src/features/auth`。フロントのテストは対象のファイルの隣に `*.test.ts(x)` で置く

## 全タスクで守ること

- **作業を始める前と、コミットの前に、`git branch --show-current` が `feature/staff-auth` であることを確かめる**（CLAUDE.md）。Phase 1 の使い捨てのブランチは例外（T001 に書く）。
- **パスワード・ログインIDの実際の値をコミットしない**（原則VII、spec FR-013）。本番と手元の値は `.env`（コミットしない）だけ。`.env.example` には項目の名前だけ。
  テストの値は `TestStaff`（T011）の架空の定数だけを使う：ログインID `test-staff-a`、担当者名「テスト 担当A」、パスワード `test-password-0001`。
  別の担当者が要るテストは、ログインID `test-staff-b`・担当者名「テスト 担当B」を使う。
- **パスワード・ログインID・担当者名・理由を、ログ・例外のメッセージ・`toString` に出さない**（003 research.md R11-1、004 research.md R13）。
  パスワード・ハッシュを持つ型は `toString` を上書きし、`PersonalDataToStringTest` で確かめる。`console.log` を使わない。Spring Security の DEBUG のログを有効にしない。
- **エラーの文は contracts（auth-api.md・card-application-api-changes.md）と data-model.md 3・4 の文を、一字一句そのまま使う。** テストの期待値も写す。
- **「今」は `Clock` から取る**（003 の決まり。担当者の `created_at` も `clock.instant()`、マイクロ秒に切り捨てる）。
- **V1〜V3 は変えない。** DB の変更は `V4__staff.sql` だけ（ADR 0011）。V4 を main に入れたら書き換えない。
- **DB を使うテストのクラス**は、今までどおり `@BeforeEach` で `CardApplicationTables.clear(jdbcClient)` を呼ぶ。**担当者の表（`staff`）は空にしない**（research.md R5）。
  テストの中で担当者の行を消さない（同じ JVM のほかのテストがログインできなくなる）。
- **範囲外は作らない**（原則VIII、spec の Assumptions）：担当者の登録・変更・削除の画面と API、役割、ログインの回数制限、パスワードの再設定、Spring Session、Argon2、自前のログインのコントローラー、ルーター。
- `./mvnw verify` の前に、動かしているアプリ（`spring-boot:run`・`npm run dev`）を止める（CLAUDE.md）。

---

## Phase 1: 実装の前の確かめ（4つ）

**Purpose**: plan が前提にした Spring Security（Spring Boot 4.1 が管理する版）の動きを、本物で確かめる（plan の「Spring Security の API の確かめ」「30分の期限と、シミュレーションで延びるか」、research.md R3・R8・R9・R12）。

**進め方**: `feature/staff-auth` から、使い捨てのブランチ `spike/staff-auth-checks` を作り、そこで確かめる。**このブランチのコードはコミットしても push・マージしない。**
確かめの結果だけを、`feature/staff-auth` に戻ってから research.md に記録する（T005）。ブランチを移るたびに `git branch --show-current` で確かめる。
確かめのためのコードは、テスト（`{test}/spike/`）と最小の設定だけにし、TDD の対象外とする（本番のコードとして残さないため）。

**⚠️ 結果が plan の前提と違ったら、T005 で記録したあと、Phase 2 に進まずに止まり、人に報告する。**

- [X] T001 使い捨てのブランチ `spike/staff-auth-checks` で、`pom.xml` に `spring-boot-starter-security` と `spring-security-test`（test）を足し、Spring Security の版を記録する。
  `{test}/spike/SpaCsrfSpikeTest.java`（`@SpringBootTest` ＋ MockMvc ＋ Testcontainers）と、テストの中だけの `SecurityFilterChain` で、
  `http.csrf(csrf -> csrf.spa())` がコンパイルでき、次のとおりに動くかを確かめる：(1) `GET` の応答で Cookie `XSRF-TOKEN` が届き、`HttpOnly` が付いていない。
  ログインしていない `GET /api/auth/me`（ログインが要るパス。401 を返す応答）でも `XSRF-TOKEN` が届く（画面はログインの前に、ここでトークンを受け取るため。contracts/auth-api.md「CSRF のトークン」）、
  (2) `POST` にヘッダー `X-XSRF-TOKEN`（Cookie の値）を付けると通り、付けないと 403。
  **完了の条件**：`./mvnw dependency:tree` で見た Spring Security の版と、(1)(2) の結果（`csrf.spa()` があるか。ないときは、`CookieCsrfTokenRepository.withHttpOnlyFalse()` と
  トークンをそのまま受け付けるハンドラーで (1)(2) を満たせたか）を、メモ（scratchpad）に書いた。
- [X] T002 同じブランチで、`{test}/spike/JsonFormLoginSpikeTest.java` と、テストの中だけの設定（`formLogin` の `loginProcessingUrl("/api/auth/login")`、`usernameParameter("loginId")`、
  `passwordParameter("password")`、成功・失敗のハンドラーを JSON を書くものに差し替え、メモリ上の担当者1人）で、次を確かめる：
  (1) 正しい値の `POST /api/auth/login`（`application/x-www-form-urlencoded`、CSRF のトークン付き）が 200 と JSON を返し、リダイレクト（302）しない、
  (2) 誤ったパスワードで 401 と JSON、(3) ログインの前と後で、セッション ID が変わる（`MockHttpSession` ではなく、`RANDOM_PORT` の本物のサーバーで Cookie `JSESSIONID` を比べる）、
  (4) ログインのあと Cookie `XSRF-TOKEN` が新しい値になる、(5) ログインせずに保護したパスを `GET` すると、`authenticationEntryPoint` を差し替えれば 401（リダイレクトしない）を返せる。
  **完了の条件**：(1)〜(5) の結果をメモに書いた。どれかを満たせないときは、満たせない理由（エラーの文・実際の応答）も書いた。
- [X] T003 同じブランチで、`{test}/spike/HtpasswdHashSpikeTest.java` で、`htpasswd` が出す `$2y$` のハッシュを Spring Security が読めるかを確かめる：
  `docker run --rm httpd:2.4 htpasswd -nbBC 10 "" <架空のパスワード>` で作ったハッシュ（このテストの中だけの架空の値。例：`spike-password-0001`）を定数に貼り、
  (1) `PasswordEncoderFactories.createDelegatingPasswordEncoder().matches(<架空のパスワード>, "{bcrypt}" + ハッシュ)` が `true`、違うパスワードで `false`、
  (2) 同じエンコーダーで作ったハッシュが `{bcrypt}$2a$10$` で始まり、長さが 68 文字（data-model.md 1.1 の `varchar(100)` に入る）、
  (3) 72 バイトを超えるパスワードの `encode` が例外を出すか（research.md R4 の前提）。
  **完了の条件**：(1)〜(3) の結果と、使った `httpd` のイメージの版（ダイジェスト）をメモに書いた。(1) が `false` なら、quickstart.md 6 の手順が使えないことをメモに書いた。
- [X] T004 同じブランチで、`{test}/spike/SessionAccessSpikeTest.java`（`webEnvironment = RANDOM_PORT`、T002 の設定に、`/api/installment-simulations`・`/api/revolving-simulations` を
  `permitAll()` にし、CSRF の対象から外す設定を足す）で、シミュレーションを使うとログインの期限が延びるかを確かめる：
  ログインして Cookie `JSESSIONID` を得る → Tomcat の `Manager`（`ServletWebServerApplicationContext` → `TomcatWebServer` → `Context#getManager()`）の `findSession(id).getLastAccessedTime()` を読む →
  1秒待つ → その Cookie を付けて `POST /api/installment-simulations`（正しい入力）→ もう一度 `getLastAccessedTime()` を読む。比べのために、Cookie を付けて `GET` の保護したパスを呼んだときも同じように読む。
  **完了の条件**：シミュレーションで `lastAccessedTime` が変わったかどうか（＝延びるか）、保護したパスでは変わることを、メモに書いた。
  延びるときは、Spring Security のどの処理がセッションを読んでいるか（分かる範囲で）も書いた。
  **保護したパスで操作するたびに `lastAccessedTime` が更新されることを確かめられたら、spec US3-3（29分で操作すると期限が延びる）を満たすとみなす。**
  29分を実際に待つ確かめは、人も自動のテストも行わない。理由：Tomcat の期限は分単位でしか設定できず、自動のテストで待つと重くなるため（2026-12-03 にユーザーが決定）。
- [X] T005 `feature/staff-auth` に戻り（`git branch --show-current` で確かめる）、T001〜T004 の結果を research.md の末尾に「R16. 実装の前の確かめの結果（Phase 1）」として記録する。
  plan の前提（`csrf.spa()` がある、`formLogin` で JSON と 401 を返せる、セッション ID が変わる、`$2y$` を読める、72 バイトを超えると例外、シミュレーションで延びない）と違うものを、はっきり分けて書く。
  使い捨てのブランチ `spike/staff-auth-checks` は、確かめのコードをコミットして（hook を飛ばさない）残し、push もマージもしない。消すのは 004 が終わったあと（T058）。
  **完了の条件**：research.md に R16 があり、4つの確かめのそれぞれに「前提どおり」か「前提と違う（何が・どう）」が書いてある。前提と違うものが1つでもあれば、人に報告して判断を待っている
  （シミュレーションで延びるときは、spec の Assumptions を直すか、延びない設定にするかを聞く）。全部が前提どおりなら、research.md の変更をコミットした。

**Checkpoint**: 4つの確かめが前提どおり（または、違ったものについて人が判断した）。ここまで、本番のコードは変わっていない。

---

## Phase 2: Foundational（DB・担当者・最初の担当者・Spring Security の土台）

**Purpose**: すべてのユーザーストーリーが使う土台。**⚠️ このフェーズが終わるまで、ユーザーストーリーに進まない。**

### DB（V4）

- [X] T006 `{test}/{ca}/repository/SchemaMigrationTest.java` に、V4 のテストを足す（red を確かめる）：(1) 表 `staff` に列 `id`（`bigint`、identity）・`login_id`（`varchar(50)`、NOT NULL、UNIQUE）・
  `staff_name`（`varchar(50)`、NOT NULL）・`password_hash`（`varchar(100)`、NOT NULL）・`created_at`（`timestamptz`、NOT NULL）がある、
  (2) `login_id` の CHECK：`'test-staff-a'`・`'A.b_c-1'`・50文字は入る、`'テスト'`・`'a b'`・`''`・51文字は入らない（`CHECK (login_id ~ '^[A-Za-z0-9._-]{1,50}$')`）、
  (3) 同じ `login_id` を2行は入らない、(4) `staff_name` の CHECK：`''` は入らない、50文字は入る（`CHECK (length(staff_name) BETWEEN 1 AND 50)`）、
  (5) `card_application_status_history` に列 `staff_id`（`bigint`、NULL を許す、`REFERENCES staff (id)`）があり、`NULL` の行も入り、存在しない `staff_id` は入らない、
  (6) 変更履歴から参照されている担当者の行は `DELETE` できない（`ON DELETE` なし。research.md R3）。
  テストで足した担当者の行は、そのテストの中で消す（(6) は参照する履歴を先に消してから消す）。`TestStaff` の担当者（`test-staff-a`）には触らない。
  **完了の条件**：(1)〜(6) のテストがあり、V4 がない状態で red になることを確かめた。
- [X] T007 `src/main/resources/db/migration/V4__staff.sql` を作る（data-model.md 1）：表 `staff`（上の T006 の列と制約）、`card_application_status_history` に `staff_id bigint REFERENCES staff (id)` を足す。
  既存の行は書き換えない（`staff_id` は `NULL` で足される）。`staff_id` の索引は作らない。ファイルの先頭のコメントに、根拠（spec FR-012・FR-014・FR-018・FR-020、research.md R2・R3、data-model.md 1）と
  「main に入ってデプロイしたら書き換えない。直すときは V5 を足す（ADR 0011）」を書く。
  **完了の条件**：T006 のテストがすべて通る。既存の `SchemaMigrationTest`・リポジトリのテストが通る。

### 最初の担当者の値（Spring なし）

- [X] T008 [P] `{test}/{staff}/domain/InitialStaffSettingsTest.java` を書く（Spring を起動しない。red を確かめる）。data-model.md 3 の表のとおり、3項目（ログインID・担当者名・パスワード）を受け取り、正しい値なら
  `Staff` を作る材料（前後の空白を取り除いたログインIDと担当者名、パスワードはそのまま）を返し、誤りなら3項目まとめて1つの例外にする型を確かめる：
  (1) ログインID：`null`・`""`・`"  "` →「APP_INITIAL_STAFF_LOGIN_ID がありません」、`" test-staff-a "` → `test-staff-a`、`"テスト"`・`"a b"`・51文字 →
  「APP_INITIAL_STAFF_LOGIN_ID は半角英数字と . _ - だけで、50文字以内にしてください」、50文字は通る、
  (2) 担当者名：`null`・`"　"`（全角スペースだけ）→「APP_INITIAL_STAFF_NAME がありません」、`"　テスト 担当A "` →「テスト 担当A」、50文字（「𠮷」を含む、コードポイントで数える）は通る、51文字 →
  「APP_INITIAL_STAFF_NAME は50文字以内にしてください」、
  (3) パスワード：`null`・`""` →「APP_INITIAL_STAFF_PASSWORD がありません」、11文字 →「APP_INITIAL_STAFF_PASSWORD は12文字以上64文字以下にしてください」、12文字・64文字は通る、65文字は同じ誤り、
  全角の文字（例：`"パスワードパスワード12"`）・空白を含む（`"test password 01"`）・前後に空白（`" test-password-0001"`）→
  「APP_INITIAL_STAFF_PASSWORD は半角の英数字と記号だけ（空白なし）にしてください」、`!`〜`~` の記号を含む12文字は通る、
  (4) 3項目とも誤り → 例外のメッセージに3つの文が、ログインID → 担当者名 → パスワードの順で入る、
  (5) 例外のメッセージと `toString()` に、入力した値（ログインID・担当者名・パスワード）が含まれない。
  **完了の条件**：(1)〜(5) のテストがあり、型がない状態で red（コンパイルの失敗）を確かめた。
- [X] T009 [P] `{main}/{staff}/domain/InitialStaffSettings.java`（と、誤りを表す例外 `InitialStaffSettingsException`）を作る。Spring に依存しない。`toString` でパスワードを出さない。
  前後の空白の取り除きは `InputRules.strip`（全角も）を使う。パスワードの文字は `[!-~]` だけ（半角の英数字と記号。research.md R4 案A）。文字数はコードポイントで数える。
  **完了の条件**：T008 のテストがすべて通る。`PersonalDataToStringTest` に `InitialStaffSettings` を足し、パスワードが出ないことを確かめた。

### 担当者の表と、最初の担当者

- [X] T010 `{test}/{staff}/repository/StaffRepositoryTest.java` を書く（`@SpringBootTest` ＋ Testcontainers。red を確かめる）：(1) `count()` が担当者の数を返す、
  (2) `insert(loginId, staffName, passwordHash, createdAt)` が行を足し、`findByLoginId(loginId)` がその `Staff`（`id`・`loginId`・`staffName`・`passwordHash`）を返す、
  (3) `findByLoginId` は大文字・小文字を区別する（`TEST-STAFF-A` では見つからない）、ないときは空、
  (4) `createdAt` はマイクロ秒に切り捨てて保存される。テストで足した行（`test-staff-b`）は、そのテストの中で消す。`test-staff-a` には触らない。
  **完了の条件**：(1)〜(4) のテストがあり、型がない状態で red を確かめた。
- [X] T011 `{main}/{staff}/domain/Staff.java`（`toString` で `passwordHash` を出さない）と `{main}/{staff}/repository/StaffRepository.java`（`JdbcClient`）を作る。
  あわせて、テストの担当者の定数 `{test}/{staff}/TestStaff.java`（`LOGIN_ID = "test-staff-a"`、`NAME = "テスト 担当A"`、`PASSWORD = "test-password-0001"`。
  「テストの中だけで使う架空の値」とコメントに書く）を作る。
  **完了の条件**：T010 のテストがすべて通る。`PersonalDataToStringTest` に `Staff` を足し、ハッシュが出ないことを確かめた。
- [X] T012 `pom.xml` に `spring-security-crypto`（版は Spring Boot が管理。`PasswordEncoderFactories` を使うため。`spring-boot-starter-security` に含まれるものなので、新しいライブラリではない。
  T015 で starter を足したあと、T018 で消す）を足し、`{test}/{staff}/service/InitialStaffCreatorTest.java` を書く（red を確かめる）。
  ここで `spring-boot-starter-security` を足さないのは、足した時点で既存の API のテストが落ちるため（T014〜T018 でまとめて扱う）。Spring を起動しない単体テストで、担当者の数と保存を、テストの中だけの偽物（`StaffRepository` を差し替えられるよう、
  作る処理が使う最小のインターフェース `StaffStore` を介す）で確かめる：(1) 0人・正しい値 → 1人作る。ハッシュは `{bcrypt}` で始まり、パスワードそのものではない（`PasswordEncoder.matches` で照合できる）、
  `created_at` は `Clock` の時刻、(2) 1人以上 → 値が `null` でも、誤りでも、作らず、例外も出さない（既存の担当者を変えない）、
  (3) 0人・値がない・誤り → `InitialStaffSettingsException` を投げる（起動が止まる）。メッセージに値が入らない、
  (4) 作ったときのログは「最初の担当者を作りました」だけで、ログインID・名前・パスワードを含まない（ログを捕まえて確かめる）。
  **完了の条件**：(1)〜(4) のテストがあり、型がない状態で red を確かめた。
- [X] T013 `{main}/{staff}/service/InitialStaffCreator.java`（`ApplicationRunner`）と、値の読み込み（`app.initial-staff.login-id`・`app.initial-staff.name`・`app.initial-staff.password`。
  環境変数 `APP_INITIAL_STAFF_LOGIN_ID`・`APP_INITIAL_STAFF_NAME`・`APP_INITIAL_STAFF_PASSWORD`。research.md R10）を作る。
  **同じ変更で**、`{test}/TestcontainersConfiguration.java` に `DynamicPropertyRegistrar` の Bean を足し、`TestStaff` の3つの値を `app.initial-staff.*` に渡す（research.md R5 案A）。
  `PasswordEncoder` は、`PasswordEncoderFactories.createDelegatingPasswordEncoder()` の Bean を `{main}/common/config/PasswordEncoderConfig.java` に置く（T015 のログインでも使い回す）。
  **完了の条件**：T012 のテストがすべて通る。`@SpringBootTest` のテストがすべて通る（値がないことで起動が止まるテストがない）。
  `{test}/{staff}/service/InitialStaffCreatorIntegrationTest.java` で、起動したあと `test-staff-a` が1人いて、`creator.run(…)` をもう一度呼んでも1人のままで、ハッシュが変わらないことを確かめた（spec FR-014・SC-005）。
  `./mvnw verify` が通る。gitleaks（pre-commit）が `TestStaff` の値で止まらずにコミットできた（止まったら、止まった理由を人に報告する）。

### Spring Security の土台（ログインが要る範囲・401・403）

**⚠️ T014〜T018 は1つのコミットにする。** 依存を足した時点で、申込管理の API の既存のテストがログインを求められて落ちるため（plan の「実装の順番」2）。

- [X] T014 `pom.xml` に `spring-security-test`（test）だけを先に足し、`{test}/common/config/SecurityConfigTest.java` を書く（`@SpringBootTest` ＋ MockMvc。red を確かめる）。contracts/auth-api.md の「ログインが要るもの・要らないもの」の表を1行ずつ確かめる：
  (1) ログインせずに `GET /api/card-applications`・`GET /api/card-applications/A00000001`・`GET /api/auth/me` → 401、本文が Problem Details（`type` `about:blank`、`title`「ログインが必要です」、`status` 401、
  `detail`「ログインしてから、もう一度操作してください」）、`Location` ヘッダーがない（リダイレクトしない。spec FR-003）、
  (2) ログインせずに、CSRF のトークン付きで `POST /api/card-applications`・`…/status-changes`・`…/corrections` → 401、データは変わらない（申込の表と履歴の行数が変わらない）、
  (3) ログインして（このテストでは `SecurityMockMvcRequestPostProcessors.user("test-staff-a")` でよい。CSRF の確かめはコントローラーより前で止まるため）、CSRF のトークンなしで `POST /api/card-applications/{番号}/status-changes` → 403、本文の `title`「画面を開き直してから、もう一度操作してください」、状態は変わらない（spec FR-011）、
  (4) ログインせずに、CSRF のトークンなしで `POST /api/installment-simulations`・`POST /api/revolving-simulations`（正しい入力）→ 200（research.md R6 案A、spec FR-002）、
  (5) ログインせずに `GET /actuator/health` → 200、`GET /`（`index.html`）→ 200、
  (6) 表にないパス（例：`GET /api/unknown`）→ ログインしていなければ 401（足し忘れても守る側に倒れる。research.md R14）。
  **完了の条件**：(1)〜(6) のテストがあり、`spring-boot-starter-security` がない状態で red（401・403 にならない）を確かめた。
- [X] T015 `pom.xml` に `spring-boot-starter-security` を足し（T012 の `spring-security-crypto` の行は、T018 で消す）、`{main}/{staff}/domain/LoggedInStaff.java`（`UserDetails`。`id`・`loginId`・`staffName`。ログインのあとパスワードを消す。`toString` でハッシュを出さない）、
  `{main}/{staff}/service/StaffDetailsService.java`（`UserDetailsService`。ログインIDの前後の空白を `InputRules.strip` で取り除いて `StaffRepository.findByLoginId` を呼ぶ。research.md R8）、
  `{main}/common/config/SecurityConfig.java`（`SecurityFilterChain`：contracts/auth-api.md の表のとおりに許可し、ほかはすべて `authenticated()`。CSRF は T001 で確かめた方法で、
  シミュレーションの2つの API を対象から外す。未ログインは 401 の Problem Details を書く `AuthenticationEntryPoint`、CSRF の誤りは 403 の Problem Details を書く `AccessDeniedHandler`）を作る。
  `SecurityConfig` は DB の Bean（リポジトリ）に直接依存しない（`@WebMvcTest` のシミュレーションのテストが読み込むため。plan の「既存のテストで変わるもの」）。
  401・403 の本文は、`ApiExceptionHandler` と同じ形（`type` `about:blank`、`instance` はリクエストのパス）にする。
  【2026-12-16 に変更】`instance` は外した（[ADR 0020](../../docs/adr/0020-エラーの返事にinstanceを付けない.md)）。今は `LoginApiTest`・`SecurityConfigTest` で `instance` がないことを確かめている
  **完了の条件**：T014 のテストがすべて通る。`PersonalDataToStringTest` に `LoggedInStaff` を足した。シミュレーションの `@WebMvcTest`（`InstallmentSimulationControllerTest`・`RevolvingSimulationControllerTest`）が**変えずに**通る（spec SC-004）。
- [X] T016 `{test}/{staff}/web/StaffAuthentication.java`（テストの補助）を作る：MockMvc のリクエストに、ログイン中の担当者（`TestStaff` の担当者を DB から読んだ `LoggedInStaff`）を
  `SecurityMockMvcRequestPostProcessors.authentication(…)` で付ける `asTestStaff(…)` と、`csrf()` もまとめて付ける `asTestStaffWithCsrf(…)`。
  **完了の条件**：補助がコンパイルでき、T017 の既存のテストの直しで使える（テストの補助なので、このタスク単独では red・green を問わない）。
- [X] T017 申込管理の API の既存のテスト（`{test}/{ca}/web/CardApplicationApiTest.java`・`CardApplicationSearchApiTest.java`・`ConcurrentStatusChangeTest.java`）を、
  T016 の補助を使ってログインと CSRF を付けた形に直す。**この時点では、リクエストの `staffName` と、履歴の担当者名の期待値は変えない**（変えるのは US2 の T034〜T041）。
  `{test}/HealthEndpointTests.java` は**変えない**（health はログインなしで使う。spec FR-002・SC-004、T014(5)）。
  **完了の条件**：直したテストがすべて通る。直したのは、ログイン・CSRF を付ける行だけで、期待値（応答の本文・状態・件数）を変えていないことを `git diff` で確かめた。
  `HealthEndpointTests.java` に差分がなく、変えずに通る。
- [X] T018 `pom.xml` から、T012 で一時的に足した `spring-security-crypto` の行を消す（T015 の `spring-boot-starter-security` に含まれるため。plan の「追加する依存ライブラリ」）。
  そのあと `./mvnw verify` を流し、T014〜T018 を1つのコミットにする。
  **完了の条件**：`grep -n "spring-security-crypto" pom.xml` が何も出さない。`./mvnw verify` が通り、行・分岐カバレッジがバックエンド・フロントエンドとも90%以上。
  1つのコミットに T014〜T018 の変更がまとまっている。

**Checkpoint**: 申込管理の API はログインが要り、シミュレーションと health はログインなしで使える。最初の担当者が起動のときに作られる。既存のテストはすべて通る。

---

## Phase 3: User Story 1 - ログインして申込管理を使う (Priority: P1) 🎯 MVP

**Goal**: 担当者が、ログインIDとパスワードでログインし、申込管理を使える。ログインしていない人は使えない（spec FR-001〜FR-006・FR-010・FR-011）。

**Independent Test**: ログインせずに申込管理の画面と API が使えないこと、正しい値でログインすると使えること、シミュレーションはログインなしで使えること（spec US1 の Independent Test）。

### Tests for User Story 1（先に書き、red を確かめる）

- [X] T019 [P] [US1] `{test}/{staff}/web/LoginApiTest.java` を書く（`@SpringBootTest` ＋ MockMvc ＋ Testcontainers。contracts/auth-api.md 1・3）：
  (1) `TestStaff` の値で `POST /api/auth/login`（`application/x-www-form-urlencoded`、`loginId`・`password`、CSRF のトークン付き）→ 200、本文 `{ "loginId": "test-staff-a", "staffName": "テスト 担当A" }`、リダイレクトしない、
  (2) ログインIDの前後に空白（`"  test-staff-a "`）でもログインできる、大文字（`TEST-STAFF-A`）ではできない（spec FR-004、エッジケース）、
  (3) パスワードが違う・ログインIDがない・パスワードが65文字 → どれも 401、本文の `title`「ログインIDまたはパスワードが正しくありません」、3つの本文が同じ（spec FR-005）、
  (4) ログインIDが空・空白だけ、パスワードが空・空白だけ → 400、`errors[]` が `loginId`「ログインIDを入力してください」→ `password`「パスワードを入力してください」の順（両方空なら2件）（data-model.md 4、spec US1-4）、
  (5) パスワードの前後に空白を付けると 401（取り除かない。spec のエッジケース）、
  (6) CSRF のトークンなしの `POST /api/auth/login` → 403、
  (7) ログインしたセッションで `GET /api/auth/me` → 200 と同じ本文、ログインせずに → 401（共通の 401）、
  (8) ログインしたセッションで `GET /api/card-applications` → 200、
  (9) どの応答の本文にも、送ったパスワードが含まれない、
  (10) 同じ担当者で2回ログインした2つのセッションが、どちらも `GET /api/auth/me` で 200 になる（同時ログインの数を制限しない。spec のエッジケース）。
  **完了の条件**：(1)〜(10) のテストがあり、ログインの API がない状態で red を確かめた。
- [X] T020 [P] [US1] `{test}/{staff}/web/SessionFixationTest.java` を書く（`webEnvironment = RANDOM_PORT`。spec FR-010）：ログインの前に Cookie `JSESSIONID` を得る（`GET /api/auth/me` の 401 で作られるセッション、
  または `XSRF-TOKEN` を得るリクエスト）→ ログインする → 応答の `JSESSIONID` が前の値と違う → 前の値の Cookie で `GET /api/auth/me` が 401、新しい値で 200。あわせて、ログインのあと Cookie `XSRF-TOKEN` が新しい値になる。
  **完了の条件**：テストがあり、ログインの API がない状態で red を確かめた。
- [X] T021 [P] [US1] `{auth}/csrf.test.ts` を書く：`document.cookie` から `XSRF-TOKEN` の値を読む関数が、(1) ほかの Cookie と並んでいても値を返す、(2) URL エンコードされた値を戻す、(3) ないときは `undefined`。
  **完了の条件**：テストがあり、`csrf.ts` がない状態で red を確かめた。
- [X] T022 [P] [US1] `{auth}/api.test.ts` を書く（`fetch` をモック）：(1) `login(loginId, password)` が `POST /api/auth/login` に `application/x-www-form-urlencoded` の本文と `X-XSRF-TOKEN` ヘッダーを付けて送り、200 → `{ kind: 'success', staff }`、
  (2) 400 → `{ kind: 'inputError', errors }`、(3) 401 → `{ kind: 'loginFailed', title }`、(4) 403・500・ネットワークの誤り → `{ kind: 'unexpectedError' }`、
  (5) `getMe()` が `GET /api/auth/me` を呼び、200 → `{ kind: 'success', staff }`、401 → `{ kind: 'unauthorized' }`。
  **完了の条件**：テストがあり、`api.ts` がない状態で red を確かめた。
- [X] T023 [P] [US1] `{auth}/LoginForm.test.tsx` を書く：(1) ラベル「ログインID」（`autocomplete="username"`）と「パスワード」（`type="password"`、`autocomplete="current-password"`）の入力欄と「ログイン」ボタンがある。
  「*」と「* は必須項目です」はない（spec の Assumptions）、(2) 送ると `login` を呼び、成功したら `onLoggedIn(staff)` を呼ぶ、(3) 400 の `errors[]` を、003 と同じ部品（`shared/fieldErrors`）で各欄の下に出す、
  (4) 401 の `title`「ログインIDまたはパスワードが正しくありません」を出す。このときパスワードの欄を空にする、(5) `expired` が真のとき、フォームの上に「ログインの期限が切れました。もう一度ログインしてください」を出す（US3 で使う）、
  (6) 送っているあいだはボタンを押せない。
  **完了の条件**：テストがあり、`LoginForm.tsx` がない状態で red を確かめた。
- [X] T024 [US1] `{fe}/ApplicationPage.test.tsx` に足す（`{auth}/api` をモック）：(1) `getMe` が `unauthorized` → ログインの画面が出て、一覧の API（`list`）を呼ばない（spec US1-1）、
  (2) ログインに成功 → 一覧が出て、「ログイン中：テスト 担当A」が出る（spec US1-2・FR-006）、(3) `getMe` が `success` → ログインの画面を出さずに一覧が出る（spec US1-7）。
  今の `ApplicationPage` のテストは、`getMe` が `success` を返すモックを足して、今までどおり通るようにする。`{fe}/api.test.ts` に、`POST`（登録・状態の変更・差し戻し）が `X-XSRF-TOKEN` ヘッダーを付けることのテストを足す。
  **完了の条件**：足したテストが red になることを確かめた。今あるテストは、モックを足しただけで、期待値を変えていない。

### Implementation for User Story 1

- [X] T025 [US1] `{main}/{staff}/web/` に、ログインの成功（200 と担当者の JSON）・失敗（401。未入力は 400 と `errors[]`）を書くハンドラーと、`AuthController`（`GET /api/auth/me`）を作り、
  `SecurityConfig` の `formLogin`（`loginProcessingUrl("/api/auth/login")`、`usernameParameter("loginId")`、`passwordParameter("password")`）につなぐ（research.md R8、T002 の結果に従う）。
  65文字以上のパスワードは照合せずに 401（research.md R4）。未入力の判定は、照合の前に行う（data-model.md 4）。
  **完了の条件**：T019・T020 のテストがすべて通る。T014 のテストが通ったまま。
- [X] T026 [P] [US1] `{auth}/csrf.ts` と `{auth}/api.ts`・`{auth}/types.ts` を作る。**完了の条件**：T021・T022 のテストがすべて通る。
- [X] T027 [US1] `{fe}/api.ts` の `postJson` に、`X-XSRF-TOKEN`（`{auth}/csrf.ts` で読む）を付ける。**完了の条件**：T024 で足した `api.test.ts` のテストが通る。今ある `api.test.ts` のテストが通ったまま。
- [X] T028 [US1] `{auth}/LoginForm.tsx` を作る。色と部品は `tokens.css`・`index.css` の既存のものだけを使う。**完了の条件**：T023 のテストがすべて通る。`styles/contrast.test.ts` が通る。
- [X] T029 [US1] `{fe}/ApplicationPage.tsx` に、ログインの状態（`getMe` の結果）を足す：確かめているあいだは何も出さず、`unauthorized` なら `LoginForm`、ログインしていれば今の画面と「ログイン中：<担当者名>」を出す。
  `App.tsx` は変えない（タブは今のまま。申込管理のタブを開いたときに `ApplicationPage` が確かめる。research.md R11）。
  **完了の条件**：T024 のテストがすべて通る。`npm test` のテストがすべて通り、フロントの行・分岐カバレッジが90%以上。

**Checkpoint**: ログインして申込管理を使える。この時点では、状態の変更の画面にまだ担当者名の入力欄があり、履歴には入力した名前が残る（US2 で変える）。

---

## Phase 4: User Story 2 - 操作した担当者を自動で記録する (Priority: P2)

**Goal**: 状態の変更と差し戻しの担当者名を、ログインした担当者から自動で記録する。入力欄はなくなる（spec FR-018〜FR-020、「003 の要件の変更」の表、contracts/card-application-api-changes.md）。

**Independent Test**: 「テスト 担当A」でログインして状態を変え、履歴の担当者名が「テスト 担当A」になること、フォームに担当者名の入力欄がないこと（spec US2 の Independent Test）。

### Tests for User Story 2（先に書き、red を確かめる）

- [X] T030 [P] [US2] `{test}/{ca}/domain/CardApplicationTest.java` を直す：`changeStatus`・`correct` に担当者名の文字ではなく `Operator`（`id`・`staffName`）を渡し、できた `StatusHistoryEntry` の
  `staffId` と `staffName` が `Operator` の値になることを確かめる（data-model.md 2）。遷移のルールのテストの期待値は変えない。
  **完了の条件**：直したテストが、`Operator` がない状態で red（コンパイルの失敗）になることを確かめた。
- [X] T031 [P] [US2] `{test}/{ca}/repository/CardApplicationRepositoryTest.java` に足す：(1) 履歴の行を足すと、`staff_id` に `Operator` の ID が入り、読み出した `StatusHistoryEntry` の `staffId` が同じ、
  (2) `staff_id` が `NULL` の行（この機能の前の行。テストの中で SQL で直接入れる）も読め、`staffId` が `null`、`staffName` が入れた名前のまま（spec FR-020）。
  **完了の条件**：テストがあり、red を確かめた。
- [X] T032 [P] [US2] `{test}/{ca}/service/CardApplicationServiceTest.java` を直す：`changeStatus`・`correct` に `Operator` を渡す。**完了の条件**：直したテストが red（コンパイルの失敗）になることを確かめた。
- [X] T033 [P] [US2] `{test}/{ca}/web/StatusChangeInputValidatorTest.java`・`CorrectionInputValidatorTest.java` を直す：`staffName` の確かめのテストを消し、`errors[]` の順番を
  `toStatus` → `rejectionReason` → `version`（状態の変更）、`correctionReason` → `version`（差し戻し）にする（contracts/card-application-api-changes.md 2・3）。
  リクエストに `staffName` がない（項目ごとない）形で書く。
  **完了の条件**：直したテストが red になることを確かめた。消したテストが、spec「003 の要件の変更」の表の US3-5・US3-12・FR-016 の行に当たることを、テストのコメントに書いた。
- [X] T034 [US2] `{test}/{ca}/web/CardApplicationApiTest.java`・`ConcurrentStatusChangeTest.java` を直し、足す：(1) 状態の変更・差し戻しのリクエストから `staffName` をなくし、
  履歴の最後の行の `staffName` の期待値を「テスト 担当A」（ログイン中の担当者）にする（spec US2-1〜3）、
  (2) リクエストに `"staffName": "テスト 担当Z"` を入れても、履歴は「テスト 担当A」で、400 にならない（spec FR-019、US2-5）、
  (3) 「テスト 担当B」（`test-staff-b`。このテストの中で足し、最後に消す。消す前に、その担当者を参照する履歴を `CardApplicationTables.clear` で消す）でログインして変えると、履歴は「テスト 担当B」で、
  `staff_id` がその担当者の ID（SC-003）。あわせて「テスト 担当B」で、承認の申込を差し戻せる（役割を分けないので、どの担当者でも差し戻せる。spec FR-017）、(4) `staffName` の未入力・50文字超えの 400 のテストを消す（T033 と同じ理由）。
  **完了の条件**：(1)〜(3) が red になることを確かめた。直したのは、担当者名に関わる行だけであることを `git diff` で確かめた。
  - 2026-12-03：T030〜T034 の red は、まとめて `test-compile` のコンパイルの失敗（`Operator`・`staffId()`・コンストラクタの引数）で確かめた。T034 の (2)(3) を、実装の前に実行して失敗することは個別には確かめていない
- [X] T035 [P] [US2] `{fe}/StatusChangeForm.test.tsx`・`{fe}/CorrectionForm.test.tsx` を直す：(1) 担当者名の入力欄がない（ラベル「担当者名」がない。spec US2-4）、(2) 送るリクエストに `staffName` がない、
  (3) `staffName` のエラーの表示のテストを消す。否決の理由・差し戻しの理由・確認・409 のテストは変えない。
  **完了の条件**：直したテストが red になることを確かめた。

### Implementation for User Story 2

- [X] T036 [US2] `{main}/{ca}/domain/Operator.java` を作り、`StatusHistoryEntry` に `staffId`（`Long`、この機能の前の行は `null`）を足し、`CardApplication.changeStatus`・`correct` が `Operator` を受けるようにする。
  **完了の条件**：T030 のテストがすべて通る。
- [X] T037 [US2] `{main}/{ca}/repository/CardApplicationRepository.java` で、履歴の行を足すときに `staff_id` を書き、読むときに `staff_id` を読む。**完了の条件**：T031 のテストがすべて通る。
- [X] T038 [US2] `{main}/{ca}/service/CardApplicationService.java` の `changeStatus`・`correct` が `Operator` を受けるようにする。**完了の条件**：T032 のテストがすべて通る。
- [X] T039 [US2] `{main}/{ca}/web/` の `StatusChangeRequest`・`CorrectionRequest`・`StatusChangeInputValidator`・`CorrectionInputValidator`・`ValidStatusChange`・`ValidCorrection`・`OperationInputRules` から
  `staffName` と担当者名の確かめ（`checkStaffName`・`STAFF_NAME_MAX_LENGTH`）を消す。`CardApplicationController` の `changeStatus`・`correct` が `@AuthenticationPrincipal LoggedInStaff` から `Operator` を作って渡す。
  Jackson が知らない項目（`staffName`）を無視することを、設定に頼らずにテスト（T034 (2)）で確かめる。`StatusChangeRequest`・`CorrectionRequest` の `toString` は、理由を出さないまま残す。
  `StatusHistoryEntry` の Javadoc の「担当者名（自己申告。ADR 0010）」を、「操作した担当者の名前の写し。この機能の前の行は自己申告（ADR 0014、004 spec FR-020）」に直す。
  **完了の条件**：T033・T034 のテストがすべて通る。`grep -rn "staffName" {main}/{ca}/web` が、応答（`StatusHistoryResponse`・`CardApplicationDetailResponse`）だけを出す。
- [X] T040 [US2] `{fe}/StatusChangeForm.tsx`・`{fe}/CorrectionForm.tsx`・`{fe}/types.ts` から担当者名の入力欄・状態・型の項目（`StatusChangeRequest`・`CorrectionRequest` の `staffName`、`StatusChangeField`・`CorrectionField` の `'staffName'`）を消す。
  詳細の履歴の表（`ApplicationDetail.tsx` の `entry.staffName`）は変えない。
  **完了の条件**：T035 のテストがすべて通る。`npm test` が通る。`grep -n "staffName" {fe}/*.tsx` が、`ApplicationDetail.tsx` の履歴の表示（とそのテスト）だけを出す。
- [X] T041 [US2] `./mvnw verify` を流す。**完了の条件**：全テストが通り、行・分岐カバレッジがバックエンド・フロントエンドとも90%以上。
  - 2026-12-03：T035・T040 で、タスクに書いていない `ApplicationDetail.test.tsx`（担当者名を入れる行を消し、詳細の読み込みを「状態の変更」の見出しで待つ）と `api.test.ts`（送る本文と誤りの例から担当者名を消す）も直した。型が合わなくなり、欄がないとテストが進まないため
  - `grep -n "staffName" {fe}/*.tsx` は、`ApplicationDetail.tsx` の履歴の表示のほかに、`ApplicationPage.tsx` の「ログイン中：{名前}」（T029）も出す。どちらも表示で、入力ではない
- [X] T041a [US2] T034 の2件のテストが誤りを見つけられるかを確かめる（2026-12-03 に足した。T030〜T034 の red はコンパイルの失敗でまとめて確かめ、この2件を実装の前に1件ずつ落ちることは確かめていないため）。Phase 5 の前に行う。
  (1) 「ほかの担当者でログインして変えるとその担当者の名前とIDで記録し…」：`CardApplicationController` の `operator(staff)` が、ログイン中の担当者ではなく固定の値（例：`new Operator(1L, "テスト 担当A")` 相当の、担当者Aの ID と名前）を返すように一時的に変え、このテストが落ちることを確かめる（mutation check）。確かめたら元に戻す（`git restore` でファイルを指定して戻す）。
  (2) 「担当者名を送ってもログイン中の担当者で記録し400にしない」：Spring Boot（Jackson）は JSON の知らない項目を無視するので、このテストは実装の前から通っていた可能性がある（red にならないテスト）。それでも、担当者名の項目を送られても読まない・400 にしないこと（spec FR-019、US2-5）を守るテストとして残す。理由は、あとで知らない項目をエラーにする設定（`FAIL_ON_UNKNOWN_PROPERTIES` など）に変えたり、リクエストに担当者名を戻したりしたときに気づけるようにするため。このことをテストのコメントに書く。
  **完了の条件**：(1) で落ちることを確かめて元に戻し、`git diff` で本番コードに差分がない。(2) のコメントを書いた。`./mvnw verify` が通る。
  - 2026-12-03：(1) で `operator(staff)` を `new Operator(1L, "テスト 担当A")` に変えると、このテストだけが `expected: "テスト 担当B" but was: "テスト 担当A"` で落ちた。`git restore` で戻し、`git diff -- src/main` は差分なし

**Checkpoint**: 状態の変更と差し戻しの担当者名が、ログインした担当者から記録される。この機能の前の履歴は変わらない。

---

## Phase 5: User Story 3 - ログアウトと、操作のない時間による期限切れ (Priority: P3)

**Goal**: ログアウトできる。最後の操作から30分で期限切れになり、画面は期限切れを知らせてログインの画面を出す（spec FR-007〜FR-009）。

**Independent Test**: ログアウトしたあと申込管理を開くとログインの画面になること、期限切れのあとの操作が行われずにログインの画面になること（spec US3 の Independent Test）。

### Tests for User Story 3（先に書き、red を確かめる）

- [X] T042 [P] [US3] `{test}/{staff}/web/LogoutApiTest.java` を書く（contracts/auth-api.md 2）：(1) ログインしたセッションで、CSRF のトークン付きの `POST /api/auth/logout` → 204、そのあと同じセッションで `GET /api/auth/me`・`GET /api/card-applications` → 401（spec US3-1・2）、
  (2) 応答で Cookie `JSESSIONID` が消される（`Max-Age=0`）、(3) ログインせずに → 204、(4) CSRF のトークンなし → 403、ログインしたまま。
  **完了の条件**：テストがあり、ログアウトの設定がない状態で red を確かめた（Spring Security の既定のログアウトは `/logout` で、`/api/auth/logout` ではないため）。
  - 2026-12-04：(1)(3) は 404、(2) は Cookie がないことで落ちた。(4) は実装の前から 403 で通った（CSRF の確かめはログアウトの設定の前からある）ので、T046a (1) で確かめる
- [X] T042a [P] [US3] `{test}/{staff}/web/LogoutSessionTest.java` を書く（`webEnvironment = RANDOM_PORT`。本物のサーバーで Cookie を手で持つ。2026-12-04 にユーザーが指示）：
  ログインする → ログアウトする → (1) ログアウトのあと、画面が使える新しい `XSRF-TOKEN` が届く（ログアウトの応答、または次の `GET /api/auth/me` の応答で。ログインのときの値と違う）、
  (2) ログアウトの前の `JSESSIONID` で `GET /api/auth/me` → 401、(3) 届いた新しいトークンで、続けてログインすると 200（403 にならない）。
  **完了の条件**：テストがあり、ログアウトの設定がない状態で red を確かめた。実装の前に1件ずつ落ちることを確かめられないものは、T046a でミューテーションで確かめる。
  - 2026-12-04：(1)(2) は、ログアウトしてもログインしたままなので 401 にならず（200）落ちた。(3) は実装の前から通った（ログアウトしないので、前のトークンのままログインできる）ので、T046a (2) で確かめる
  - 2026-12-04：(1) の新しいトークンは、ログアウトの応答ではなく、そのあとの `GET /api/auth/me` の応答で届いている（テストは両方の応答を通したあとの Cookie を見ていて、どちらで届いたかを区別していない）。
    ログアウトの応答（204）そのものの `Set-Cookie` を一時的なテストで見ると、`JSESSIONID=; Expires=Thu, 01 Jan 1970 00:00:10 GMT; Path=/; SameSite=Lax` と
    `XSRF-TOKEN=; Expires=Thu, 01 Jan 1970 00:00:10 GMT; Path=/` だけで、**新しい `XSRF-TOKEN` は入っていなかった**（Spring Security がログアウトでトークンを消し、次のリクエストで作るため）。
    画面への影響は T048 に書いた
- [X] T043 [P] [US3] `{test}/common/config/SessionSettingsTest.java` を書く：(1) `server.servlet.session.timeout` が 30 分（`ServerProperties` から読む。spec FR-008）、
  (2) Cookie `JSESSIONID` に `HttpOnly` と `SameSite=Lax` が付き、`Secure` が付かない（`RANDOM_PORT` でログインして `Set-Cookie` を読む。research.md R7、ADR 0015）、
  (3) 無効にしたセッション（`MockHttpSession#invalidate` のあとのセッション ID）で `POST …/status-changes` → 401、状態は変わらない（spec US3-4。30分を待つ代わり。research.md R12）。
  **完了の条件**：テストがあり、設定がない状態で red を確かめた。
  - 2026-12-04：(3) は `MockHttpSession#invalidate` ではなく、本物のサーバー（`RANDOM_PORT`）でログインし、Tomcat の `Manager` でそのセッションを `expire()` する形にした。
    同じコンテキストで MockMvc の `csrf()` を使うと、本物のサーバーの CSRF のトークンの保存先が差し替わり、あとに流れるクラス（`LogoutSessionTest`）の本物の HTTP のログインが 403 になったため。
    30分が過ぎてサーバーがセッションを消すことにも、こちらが近い
  - red になったのは (2) の `SameSite=Lax` だけ。(1) の30分（Spring Boot の既定）、(2) の `HttpOnly`（Tomcat の既定）と `Secure` なし、(3) の 401 は実装の前から通ったので、T046a (3)〜(6) で確かめる
- [X] T044 [P] [US3] `{auth}/api.test.ts` に `logout()`（`POST /api/auth/logout`、`X-XSRF-TOKEN` 付き、204 → `success`）を足す。`{fe}/api.test.ts` に、申込管理の API が 401 を返したら `{ kind: 'unauthorized' }` を返すことを足す
  （一覧・詳細・登録・状態の変更・差し戻しのそれぞれ）。**完了の条件**：足したテストが red になることを確かめた。
  - 2026-12-04：`{fe}/api.test.ts` の5件は、`expected { kind: 'unexpectedError' } to deeply equal { kind: 'unauthorized' }` で落ちた。
    `{auth}/api.test.ts` の `logout` の4件は `logout is not a function` で落ちただけ（コンパイルの失敗と同じ）なので、T048a (1) で確かめる
- [X] T045 [US3] `{fe}/ApplicationPage.test.tsx` に足す：(1) 「ログアウト」を押すと `logout` を呼び、そのあと `getMe` をもう一度呼んでから（T048 の注記）、ログインの画面が出る。期限切れのメッセージは出ない（spec US3-1）、
  (2) ログインしたあと、一覧・詳細・登録・状態の変更・差し戻しのどれかが `unauthorized` を返すと、入力の途中の内容は残らず、ログインの画面に「ログインの期限が切れました。もう一度ログインしてください」が出る（spec US3-4・FR-009、エッジケース）、
  (3) (2) のあとログインし直すと、一覧が出る（期限切れの前の画面には戻らない。spec US3-5、Assumptions）。
  **完了の条件**：足したテストが red になることを確かめた。
  - 2026-12-04：6件とも、ねらった理由で落ちた（ログアウトは「ログアウト」のボタンがない、ほかの5件は期限切れの文が出ない）。
    はじめ、状態の変更のテストが「決定する」のボタンを見つけられずに落ちた（申込中の申込で、結果を選ばずに押そうとしたテストの誤り）。既存のテストと同じく、審査中の申込で「承認」を選んでから押す形に直して、ねらった理由で落ちることを確かめた。
    ログアウトの後半（`getMe` を呼ぶ）と、登録・差し戻しの後半（ログインし直すと一覧）は、前半で先に落ちるので、T048a (2)(3) で確かめる

### Implementation for User Story 3

- [X] T046 [US3] `SecurityConfig` に、ログアウト（`logoutUrl("/api/auth/logout")`、成功で 204、セッションを消し Cookie `JSESSIONID` を消す）を足す。`src/main/resources/application.properties` に、
  `server.servlet.session.timeout=30m`、`server.servlet.session.cookie.http-only=true`、`server.servlet.session.cookie.same-site=lax` を、根拠（spec FR-008、research.md R7、ADR 0015 で `Secure` を付けない）のコメント付きで足す。
  **完了の条件**：T042・T043 のテストがすべて通る。
- [X] T046a [US3] 実装の前から通っていたテスト（1件ずつ red を確かめられなかったもの）が、誤りを見つけられるかを、ミューテーションで確かめる（2026-12-04 に足した。T041a と同じ進め方）。
  一時的に本番のコード・設定を次のように変え、そのテストが落ちることを確かめたら、`git restore` でファイルを指定して戻す（T046 をコミットしたあとに行う）：
  (1) `LogoutApiTest`「CSRFのトークンがなければ403で…」：CSRF の対象から `/api/auth/logout` を外す（`ignoringRequestMatchers` に足す）、
  (2) `LogoutSessionTest`「…続けてログインすると200になり403にならない」：`csrf.spa()` をやめ、`CookieCsrfTokenRepository.withHttpOnlyFalse()` だけにする（ログアウトのあと、トークンが届かなくなる）、
  (3) `SessionSettingsTest`「…期限は30分」：`server.servlet.session.timeout=31m`、
  (4) 同「…HttpOnlyが付く」：`server.servlet.session.cookie.http-only=false`、
  (5) 同「…Secureが付かない」：`server.servlet.session.cookie.secure=true`、
  (6) 同「期限が切れたセッションで…401…」：`/api/card-applications/**` を `permitAll()` にする。
  **完了の条件**：(1)〜(6) のそれぞれで、ねらったテストが落ちることを確かめて戻し、`git diff` で本番コードに差分がない。結果をこのタスクの下に記録した。
  - 2026-12-04 (1)：`ignoringRequestMatchers(LOGOUT_PATH)` を足すと、ねらったテストだけが `expected: 403 but was: 204` で落ちた。`git restore` で戻した
  - 2026-12-04 (2)：`csrf.spa()` を `CookieCsrfTokenRepository.withHttpOnlyFalse()` だけにすると、3件とも、ログアウトより前の最初のログイン（`loggedIn()`）で `expected: 200 but was: 403` で落ち、
    ログアウトのあとのアサーションまで進まなかった。`git restore` で戻した。
    **案A（2026-12-04 にユーザーが決定）**：トークンを届ける処理は、ログインの前とログアウトのあとで同じ。壊すと最初のログインで先に落ちるので、ログアウトのあとだけのミューテーションは作らない。
    このテストは、ログアウトのあとに続けてログインできることを守るテストとして残す
  - 2026-12-04 (3)〜(6)：どれも、ねらったテストだけが落ちた（`SessionSettingsTest` の5件のうち1件）。それぞれ `git restore` でファイルを指定して戻し、`git diff -- src` は差分なし
    - (3) `timeout=31m` →「…期限は30分」が `expected: 30M but was: 31M`
    - (4) `http-only=false` →「…HttpOnlyが付く」が、属性に `httponly` がなくて落ちた
    - (5) `secure=true` →「…Secureが付かない」が、属性に `secure` があって落ちた
    - (6) `/api/card-applications/**` を `permitAll()` →「期限が切れたセッションで…401…」が `expected: 401 but was: 500`（ログイン中の担当者がいないため、コントローラーで失敗した）
- [X] T047 [US3] `{auth}/api.ts` に `logout()` を足し、`{fe}/api.ts` の `call` で 401 を `unauthorized` にする（`types.ts` の `ApiOutcome` に足す）。**完了の条件**：T044 のテストがすべて通る。
- [X] T048 [US3] `{fe}/ApplicationPage.tsx` とその子（一覧・詳細・登録・状態の変更・差し戻し）で、`unauthorized` を受けたら `ApplicationPage` に知らせ、`LoginForm` を `expired` で出す。ログアウトのボタンを足す。
  **完了の条件**：T045 のテストがすべて通る。`npm test` が通り、フロントの行・分岐カバレッジが90%以上。
  - 2026-12-04：**ログアウトのあとは、そのままログインの画面を出さず、先に `getMe`（`GET /api/auth/me`）を呼んで、その応答で新しい `XSRF-TOKEN` を受け取ってから `LoginForm` を出す。**
    ログアウトの応答（204）は `XSRF-TOKEN` を消すだけで、新しい値を入れないため（T042a の注記）。`getMe` を呼ばずにログインすると、ヘッダー `X-XSRF-TOKEN` を付けられず 403 になる。
    バックエンドの同じ流れ（ログアウト → `GET /api/auth/me` → ログイン）は、T042a (3) で 200 になることを確かめている。
    期限切れ（申込管理の API の 401）のときは、`XSRF-TOKEN` は消えていない（Cookie に持つトークンで、セッションとは別）ので、そのまま `LoginForm` を出してよい
    （T043 (3) で、期限切れのあとも同じトークンで送った `POST` が 403 でなく 401 になることを確かめている）
  - 2026-12-04：子への知らせは、props を5つの部品に通す代わりに、React の context（`{fe}/sessionExpired.ts`）にした。
    `ApplicationPage` が値を渡し、一覧・詳細（読み直しも）・登録・状態の変更・差し戻しは `unauthorized` を受けたら呼ぶだけ。context の外（各部品の単体のテスト）では何もしない。
    ログアウトに失敗したときも `getMe` を呼び、その結果（ログインしたまま、など）に従う。ログアウトのボタンは、CSS に新しいクラスを足さず、「新規登録」と同じ形にした
- [X] T048a [US3] T044・T045 のうち、実装の前に、ねらったアサーションで1件ずつ落ちることを確かめられなかったものを、ミューテーションで確かめる（2026-12-04 に足した。T041a と同じ進め方。T048 をコミットしたあとに行う）。
  一時的に本番のコードを次のように変え、そのテストが落ちることを確かめたら、`git restore` でファイルを指定して戻す：
  (1) `{auth}/api.test.ts` の `logout` の4件（実装の前は `logout is not a function` で落ちただけで、コンパイルの失敗と同じ）：
  (1a) `X-XSRF-TOKEN` を付けない →「X-XSRF-TOKEN を付けて POST し…」、(1b) どの応答でも `success` を返す →「403・500 なら予期しないエラー」、
  (1c) `try`/`catch` を外す →「ネットワークの誤りなら予期しないエラー」、
  (2) `ApplicationPage.test.tsx`「「ログアウト」を押すと…getMe で新しいトークンを受け取ってから…」の後半（実装の前は「ログアウト」のボタンがないことで落ちた）：
  ログアウトのあと `getMe` を呼ばずにログインの画面を出す、
  (3) 同「登録が unauthorized を返すと…ログインし直すと入力を残さずに一覧を出す」と「差し戻しが unauthorized を返すと…ログインし直すと詳細ではなく一覧を出す」の後半（実装の前は期限切れの文が出ないことで落ちた）：
  期限切れのあとも、申込管理の画面（`ApplicationScreens`）を作り直さずに、前の画面を残す。
  **完了の条件**：(1a)〜(3) のそれぞれで、ねらったテストが落ちることを確かめて戻し、`git diff` で本番コードに差分がない。結果をこのタスクの下に記録した。
  - 2026-12-04：どれも、ねらったテストが落ちた。それぞれ `git restore` でファイルを指定して戻し、`git diff -- frontend/src` は差分なし
    - (1a) `headers: {}` →「X-XSRF-TOKEN を付けて POST し…」だけが `expected undefined to be 'test-token-0001'`
    - (1b) `response ? success : …`（いつも success）→「403・500 なら予期しないエラー」の2件だけが `expected { kind: 'success' } to deeply equal { kind: 'unexpectedError' }`
    - (1c) `catch (error) { throw error }` →「ネットワークの誤りなら予期しないエラー」だけが `TypeError: network`
    - (2) ログアウトのあと `getMe` を呼ばずに `loggedOut` にする →「「ログアウト」を押すと…」だけが `expected "vi.fn()" to be called 2 times, but got 1 times`
    - (3) 期限切れのとき、ログインの画面を上に出し、申込管理の画面は `hidden` で残す（作り直さない）→ ねらった2件が、ログインし直したあとのアサーション
      （登録：「状態」の欄が見つからない、差し戻し：`A00000001` のボタンが見つからない）で落ちた。あわせて「一覧が unauthorized を返すと…」も、隠した「ログイン中：」の文が残ることで落ちた（このミューテーションの付随の結果）
- [X] T048b [US3] フロントのカバーされていない分岐を調べ、決めた動きなのにテストがないものにテストを足す（2026-12-04 にユーザーが指示）。ログアウトに失敗したときの動きを spec の US3-6・FR-007 に書き足す。
  **完了の条件**：分岐ごとに「テストを足す」か「守りの分岐として残す（理由）」に分けて、このタスクの下に記録した。足したテストは、ミューテーションで1件ずつ落ちることを確かめた。`./mvnw verify` が通る。
  - 2026-12-04：Phase 5 の前（`f9f10e7`）の分岐カバレッジは 99.2%（100% ではない）。そのときからあったのが下の (c)(d)、Phase 5 で増えたのが (a)(e)
  - (a) `ApplicationDetail.tsx:145` 状態の変更が 409 のあとの読み直しで `unauthorized` → **テストを足した**（期限切れのログインの画面を出す。T048 で決めた動き）
  - (b) `ApplicationPage.tsx` `handleLogout` のログアウトに失敗したとき（分岐ではないので、カバレッジには出ない）→ **テストを足した**（`getMe` が「ログインしたまま」と「確かめられない」の2件。spec US3-6）
  - (c) `auth/api.ts:40` 401 の本文に `title` がないとき（`?? LOGIN_FAILED_TITLE`）→ **テストを足した**（`{fe}/api.ts` の 409 と同じく、決まった文を使うと決めてある）
  - (d) `ApplicationPage.tsx:60` `if (current)` が偽（`getMe` の応答が届く前に申込管理のタブを離れたとき）→ **守りの分岐として残す**。
    実際に通ることはあるが、React 18 以降は外した部品の `setState` は何もしないので、この判定があってもなくても画面の動きは変わらず、テストで違いを見られない。古い応答で状態を上書きしないための書き方として残す（`ApplicationList` の同じ判定と同じ）
  - (e) `sessionExpired.ts:8` context の既定の関数（分岐ではなく関数のカバレッジ）→ **守りとして残す**。
    アプリでは一覧・詳細・登録・状態の変更・差し戻しはいつも `ApplicationPage` の中で使うので、既定の関数が呼ばれるのは、部品を単体で描くテストで `unauthorized` を受けたときだけ
  - ミューテーション（それぞれ `git restore` でファイルを指定して戻し、差分なし）：
    - M1 ログアウトに失敗したら、確かめ直さずにログインの画面を出す →(b)の2件だけが落ちた（`getMe` が1回、確かめられなかった文が出ない）
    - M2 (a) の `unauthorized` の分岐を外す →(a)だけが落ちた（「最新の状態を読み込めませんでした」が出て、期限切れの画面にならない）
    - M3 (c) の決まった文を `''` にする →(c)だけが `expected { kind: 'loginFailed', title: '' } …` で落ちた

**Checkpoint**: 3つのユーザーストーリーがすべて動く。

---

## Phase 6: 仕上げ（設定ファイル・003 の文書・確認・PR）

- [X] T049 [P] `.env.example` に `APP_INITIAL_STAFF_LOGIN_ID=`・`APP_INITIAL_STAFF_NAME=`・`APP_INITIAL_STAFF_PASSWORD=` を、値なしで足す。コメントに「担当者が1人もいないときだけ使う。12〜64文字、半角の英数字と記号だけ。
  担当者を作ったら APP_INITIAL_STAFF_PASSWORD は消してよい（quickstart.md 7）」を書く。`compose.prod.yaml` の `app` に、3つを `${APP_INITIAL_STAFF_LOGIN_ID:-}` の形（なくてもよい）で渡す。
  **完了の条件**：`docker compose -f compose.prod.yaml config` が、3つの値がない `.env` でもエラーにならない（`IMAGE_TAG` などは仮の値を渡す）。`.env.example` に値が書かれていない。
  - **結果（2026-12-04）**：`DB_*` だけの env ファイル（scratchpad）と `IMAGE_TAG=dummy` で `docker compose --env-file … -f compose.prod.yaml config` が終了コード 0。
    `app` の environment に `APP_INITIAL_STAFF_*` の3つが `""` で入った。`.env.example` の3行は `=` のあとが空。
- [X] T050 [P] 003 の文書を、004 spec の「003 の要件の変更」の表のとおりに直す（spec の Q3: A）：`specs/003-card-application/spec.md`（FR-016・FR-018・FR-027・FR-030、US3-1・2・3・5・9・10・12・13、エッジケース、SC-004、Key Entities、Assumptions。
  冒頭に「**Updated**: <このタスクを行った日>（004 のログインで、担当者名を自動の記録に変えた。ブランチ `feature/staff-auth`、ADR 0014）」を足す）と、
  `specs/003-card-application/contracts/card-application-api.md`（冒頭の「認証はない」、4・7 のリクエストの `staffName`、メッセージの一覧。004 の contracts/card-application-api-changes.md のとおり）。
  **完了の条件**：表の各行が 003 の文書に反映されていることを、表の行ごとに確かめた。`grep -n "自己申告" specs/003-card-application/spec.md` で出る行が、この機能の前の行についての説明だけ。
  - **結果（2026-12-04）**：Updated は 2026-12-04。表の行ごと：FR-016 ✓、FR-027 ✓、FR-018 ✓、FR-030 ✓、US3-1・2・3・9・10・13 ✓（16 の「担当者名と」も外した）、
    US3-5・12 ✓（ログインしていないときは行わない、に置き換え）、エッジケース ✓（担当者名を外し、「別の人が入力」の行はなくなったと書いた）、SC-004 ✓、Key Entities ✓、
    Assumptions ✓（範囲外から認証を外し、差し戻し・担当者名の2項目を置き換え）。US3 の本文と Independent Test も合わせて直した。
    変えた箇所には、ほかの Updated と同じく「（2026-12-04 の 004 で変更。もとは…）」を残した。
    `grep -n "自己申告"` の5行は、どれも「もとは…」の説明か、004 の前の行（FR-018・Key Entities）についての説明。
    contracts：冒頭（ログインが要る・401・CSRF の 403）、4 のリクエスト・確かめる順番・`errors[].field` の順・メッセージの一覧、7 のリクエスト・確かめる順番・`errors[].field` の順・メッセージの一覧を直した。
    spec の最後の Assumptions「状態の変更のフォーム（担当者名・否決の理由）には * を付けない」の「担当者名」は表にないが、2026-12-04 にユーザーの判断で消した。
- [X] T051 [P] パスワード・ログインIDを出さない決まりを確かめる（research.md R13）：(1) `grep -rnE '\blog(ger)?\.|System\.(out|err)|printStackTrace' {main}/{staff} {main}/common/config` で出た行を全部読み、
  ログインID・担当者名・パスワード・ハッシュを出していない、(2) `grep -rn 'new [A-Za-z]*Exception(' {main}/{staff} {main}/common/config` で出た行の引数に、入力の値がない、
  (3) `application.properties` に `logging.level.org.springframework.security` がない、(4) `PersonalDataToStringTest` に `Staff`・`LoggedInStaff`・`InitialStaffSettings` がある、
  (5) `grep -rnE 'console\.' frontend/src --include='*.ts' --include='*.tsx' | grep -v '\.test\.'` が何も出さない。
  **完了の条件**：(1)〜(5) の結果を、このタスクの下に記録した。
  - **結果（2026-12-04）**：(1) 1行だけ：`InitialStaffCreator.java:54` の `log.info("最初の担当者を作りました")`。値を含まない。
    (2) 2行：`StaffDetailsService.java:29` `new UsernameNotFoundException("担当者が見つかりません")`、`InitialStaffSettings.java:58` `new InitialStaffSettingsException(errors)`
    （`errors` は固定の文だけ。例外は `String.join("\n", errors)`）。どちらも入力の値を含まない。
    (3) `application*.properties` に `logging.level.org.springframework.security` はない。(4) `PersonalDataToStringTest` に `InitialStaffSettings`・`Staff`・`LoggedInStaff` がある。
    (5) 何も出ない。
- [X] T052 [P] 秘密の値が入っていないことを確かめる（原則VII）：`git diff main --stat` の全ファイルで、テストのパスワードは、テストの中だけの架空の値（一覧は tasks.md）であること（と、Phase 1 で使わなかったことを確かめる `spike-password-0001` がないこと）、
  （2026-12-04 にユーザーの判断で変更。もとは「パスワードが `TestStaff` の `test-password-0001` だけであること」）
  本番のログインID・パスワードがないことを読んで確かめる。gitleaks で `git diff main` の範囲を確かめる。
  **完了の条件**：結果を、このタスクの下に記録した。
  - **結果（2026-12-04）**：`git diff main` は 95 ファイル（このコミットの前）。追加した行の、パスワードらしい文字列を抜き出して読んだ。
    `spike-password-0001` は tasks.md の説明の2行（T003・T052 の文）だけで、コードと research.md にはない。`$2y$`・`$2a$` のハッシュの値はない。
    本番のログインID・パスワードはない。
    **`test-password-0001` のほかにも、テストの中だけの架空のパスワードがある**（どれも本物ではない）：
    `InitialStaffCreatorTest` の `test-password-0003`、誤りのパスワード `wrong-password-01`・`wrong-password-02`、入力の確かめの `test password 01`・`secret pass`・`short pass`・`test pass&=1`・`p`。
    `LoginHandlers.PASSWORD = "password"` は項目の名前（パラメーター名）で、値ではない。
    gitleaks 8.30.1：`gitleaks git --log-opts="main..HEAD"` は 22 コミットで no leaks。まだコミットしていない3ファイル（003 の文書・`.env.example`・`compose.prod.yaml`）も `gitleaks dir` で no leaks。
    （作業フォルダ全体を `gitleaks dir .` で見ると、git の管理外の `target/surefire-reports/TEST-…spike.SpikeServerTest.xml`（Phase 1 の spike の実行結果の残り）で5件出る。コミットの対象ではない）
- [X] T053 起動しているアプリを止めてから、`./mvnw verify` を流す。**完了の条件**：全テストが通り、行・分岐カバレッジがバックエンド・フロントエンドとも90%以上。件数とカバレッジを、このタスクの下に記録した。
  テスト用の JVM が途中で止まったときは、`clean` の前に CLAUDE.md の手順で証拠を残し、人に報告した。
  - **結果（2026-12-04、T049〜T052 の変更を入れた状態）**：起動しているアプリなし（`pgrep` で確かめた）。BUILD SUCCESS（約3分50秒）。JVM は止まらなかった。
    バックエンド：1171 件、失敗・エラー・スキップ 0。JaCoCo（`target/site/jacoco/jacoco.csv` を集計）行 99.76%・分岐 99.60%。
    フロントエンド：31 ファイル・389 件が通った。v8 の Statements 100%（474/474）・Branches 99.62%（268/269）・Lines 100%（465/465）。
- [X] T054 [quickstart.md](quickstart.md) の 2〜6 を、手元で上から順に行う（4 の画面の #1〜#10 は人が確かめる。#7 は T057 に移した。2026-12-07 にユーザーが決定）。**完了の条件**：各項目の結果（期待どおりか、違ったら何が）を、このタスクの下に記録した。
  6（パスワードを変える手順）で、新しいパスワードでログインでき、古いパスワードでログインできなかった。
  4 の #4 で、ログインの画面を開いてから一覧が出るまでの時間を測り、30秒以内であること（spec SC-007）を記録した。
  - **結果（2026-12-04、人がブラウザで確かめた。`java -jar target/*.jar`、環境変数 `APP_INITIAL_STAFF_*` はターミナルで入れた）**：次の流れがすべて期待どおり。
    ログインの画面が出る（4 #1）→ 誤ったパスワードで共通のエラー「ログインIDまたはパスワードが正しくありません」（4 #2）→ 正しいパスワードでログイン（4 #4）→
    「ログイン中：<担当者名>」が出る（4 #4）→ 状態を変えると、担当者名の入力欄がなく、履歴にログインした担当者の名前が残る（4 #6）→ ログアウト →
    すぐもう一度ログインして、`POST /api/auth/login` が 403 にならない（T046a）→ SC-007：ログインの画面から一覧が出るまで30秒以内。
  - **この記録に含まれていないもの**（人が別に確かめたかは未記録）：2 の3（再起動で「最初の担当者を作りました」が出ない）、3（起動が止まること）、
    4 の #3・#5・#7〜#10、5（API）、6（パスワードを変える手順。完了の条件の1つ）。そのため、まだ [X] にしていない。
  - **結果（2026-12-07、人が手元で確かめた。上の「含まれていないもの」を、2 の3 → 3 の4行目 → 4 → 5 → 6 → 3 の上の3行（DB を作り直して）の順に行った）**：
    次のことを除いて、すべて期待どおり。2 の3（再起動でログが出ない）、3 の4行目（担当者がいれば環境変数なしで起動する）、3 の上の3行（起動が止まり、値はログに出ない）、
    4 の #3・#5・#8・#9・#10、5 の #1〜#5、6（新しいパスワードでログインでき、古いパスワードでは共通のエラー）。
    - **4 の #7 は手元で確かめられなかった**：手元の DB に、004 より前の履歴を持つ申込がない。EC2 には 004 より前の履歴があるので、
      **#7 は T057 に移し、デプロイのあと EC2 で確かめる**（2026-12-07 にユーザーが決定）。#7 のほかはすべて済んだので、T054 は [X] にした。
    - 5：AI が会話で出した手順は、ログインを JSON で送っていたため 400（ログインIDとパスワードの両方が「入力してください」）になった。
      フォームの形（`--data-urlencode`）で送ると 200 になった。作り（画面・バックエンド・contracts/auth-api.md）はフォームの形で合っており、手順のほうの誤り。
      quickstart.md 5 に、フォームの形でログインする例を足した。
    - 6：quickstart.md 6 の psql の UPDATE で、ハッシュをダブルクォートの中に書いたため、`$2y`・`$10` などがシェルに展開され、`{bcrypt}y0r5…`（62文字）が保存されてログインできなかった。
      psql の中に入り、シングルクォートで UPDATE し直すと `{bcrypt}$2y$`（68文字）になり、ログインできた。また、手元のシェルに `DB_USERNAME`・`DB_NAME` がなく、
      `-U`・`-d` が空になって `role "root" does not exist` になった。quickstart.md 6 を、コンテナの中の `POSTGRES_USER`・`POSTGRES_DB` を使って psql に入り、
      中で UPDATE して `left(…, 12)`・`length(…)` で確かめる手順（EC2 でもそのまま使える形）に直した。
- [X] T055 PR を出す前に、スキル②（pre-pr-check）を使い、結果の一覧を PR の説明文に貼る（CLAUDE.md）。PR の説明文の先頭に「**マージの前に、EC2 の `.env` に APP_INITIAL_STAFF_* を足すこと**（quickstart.md 7）」を書く。
  **完了の条件**：スキル②の結果の一覧が PR の説明文にある。人が `docs/ai-review-log.md` に記録した。
  - **結果（2026-12-07・12-08）**：スキル②の結果の一覧を PR #47 の説明文に貼った。`docs/ai-review-log.md` の #163 に記録し、2026-12-08 に人が確かめた。
- [X] T056 **人が行う**：マージの前に、EC2 の `.env` に `APP_INITIAL_STAFF_LOGIN_ID`・`APP_INITIAL_STAFF_NAME`・`APP_INITIAL_STAFF_PASSWORD` を足す（quickstart.md 7 の1。パスワードは使い回さない。ADR 0015 の守る条件 2）。
  **完了の条件**：人が足したと報告した（AI は EC2 の `.env` を見ない・書かない）。
  - **結果（2026-12-08）**：人が、EC2 の `.env` に3つの値を足したことを確かめ、報告した。
- [X] T057 **人が行う**：マージしてデプロイしたあと、quickstart.md 7 の 2・3 を行う（ログに「最初の担当者を作りました」が出る、EC2 でログインできる、`.env` から `APP_INITIAL_STAFF_PASSWORD` を消して再起動しても起動する）。
  あわせて、quickstart.md 4 の #7 を EC2 で行う（T054 から移した。2026-12-07 にユーザーが決定。手元の DB には 004 より前の履歴がないため）。
  あわせて、EC2 で `GET /login` を開き、Spring の既定のログイン画面が出ないかを見る（PR #47 のコードレビューの Minor 1。`SecurityConfig` で `loginPage` を指定していないため。データは漏れない）。
  出たら、次のスプリントで直す（004 では直さない。2026-12-08 にユーザーが決定）。
  **完了の条件**：人が確かめた結果を、このタスクの下に記録した。
  デプロイのあと、EC2 で 004 より前の履歴を持つ申込の詳細を開き、前の履歴が自己申告の名前のまま表示された（spec FR-020、US2-6）。
  - **結果（2026-12-08、人が EC2 で確かめた。PR #47 をマージしてデプロイしたあと）**：すべて期待どおり。
    - ログインの画面が出る、誤ったパスワードで共通のエラー、ログインと「ログイン中」の表示、状態を変えると履歴にログインした担当者の名前が残る、
      ログアウトのあとすぐログインしても 403 にならない、分割払い・リボ払いの計算：すべて OK。
    - 4 の #7：前からある申込の詳細で、004 より前の履歴は自己申告の名前のまま表示された（spec FR-020、US2-6）。
    - Minor 1：EC2 で `GET /login` を開くと、Spring の既定のログイン画面ではなく、Whitelabel Error Page が出た。ログインの入り口は増えていない。
      Whitelabel を出さずにアプリのエラーの画面にすることを、次のスプリントのバックログに足した（`docs/sprint-plan.md`。2026-12-08 にユーザーが決定）。
    - 7 の2：デプロイのあと、ログに「最初の担当者を作りました」が1回出た。EC2 でログインできた（上の1つ目）。
    - 7 の3：EC2 の `.env` から `APP_INITIAL_STAFF_PASSWORD` の行を消したあと、EC2 で動いているイメージのタグを使って
      `docker compose up -d` でアプリのコンテナを作り直した。EC2 のインスタンスは再起動していない（コンテナの作り直しで `.env` を読み直した。
      `restart` やインスタンスの再起動では読み直さないので、作り直しが正しい。quickstart.md 7 の3 をこの手順に直した）。
      起動し、コンテナの中のパスワードの長さは0、ログの「最初の担当者を作りました」は0回、ブラウザでログインできた
      （担当者が DB にいれば、値がなくても起動する。spec の Edge Cases、FR-014・FR-015）。
- [X] T058 004 が終わったら（PR がマージされ、T057 まで済んだら）、Phase 1 の使い捨てのブランチ `spike/staff-auth-checks` をローカルから消す（`git branch -D`。T005 で残すことにした。2026-12-03 にユーザーが決定）。
  **完了の条件**：消す前に、push していないこと（`git ls-remote --heads origin spike/staff-auth-checks` が空）と、`feature/staff-auth`・`main` に入っていないこと（`git branch --contains` に出ない）を確かめ、`git branch --list 'spike/*'` が空になった。
  - **結果（2026-12-08）**：`git ls-remote --heads origin spike/staff-auth-checks` は空。`git branch -a --contains spike/staff-auth-checks` は spike 自身だけ
    （main・feature/staff-auth に入っていない）。`git branch -D` で消し（was ad5e524）、`git branch --list 'spike/*'` が空になった。
- [X] T059 申込管理のタブの中で、「ログイン中：<担当者名>」と「ログアウト」のボタンを、「新規登録」のボタンと同じ行の右端に寄せる（「新規登録」は左のまま）。
  `{fe}/ApplicationPage.tsx` と、その CSS（色・余白は `tokens.css` の既存の変数だけ）を直す。タイトル行（アプリ全体の見出し）には出さない。
  画面の幅が狭くて1行に収まらないときは、右のかたまり（ログイン中・ログアウト）が次の行に回り、右寄せのままになる。
  DOM の順番は「新規登録 → ログイン中 → ログアウト」に並べ替える（今は「ログイン中 → ログアウト → 新規登録」）。
  「ログイン中」「ログアウト」は今までどおり詳細・登録の画面にも出し、「新規登録」は今までどおり一覧のときだけ出す
  （2026-12-04 にユーザーが追加・決定。T054 の画面の確認のあと。当初の「DOM の順番は変えない」は外した）。
  jsdom では位置を確かめられないので、位置のテストは書かない（DOM の順番のテストは書く）。
  **完了の条件**：既存のテストがすべて通る（`./mvnw verify`）。人がブラウザで、広い幅と狭い幅の両方で見て確かめた。
  - **結果（2026-12-04、実装）**：`ApplicationPage.test.tsx` に順番のテスト（`compareDocumentPosition`）を足し、red（今の順番で失敗）を確かめてから直した。
    `ApplicationScreens` の上に `.toolbar` の行を置き、左に新規登録（一覧のときだけ）、右に `.toolbar-end`（ログイン中・ログアウト。`margin-left: auto`、`flex-wrap: wrap`）。
    `./mvnw verify` が通った（バックエンド 1171 件、フロントエンド 390 件。分岐 99.63%）。**人のブラウザでの確かめは、まだ**（そのため [ ] のまま）。
    - 訂正（2026-12-07）：上の記録の `.toolbar-end` の `flex-wrap: wrap` は、実際の CSS にはなかった（`flex-wrap` は `.toolbar` だけ）。T060 で `.toolbar-end` に足した。
  - **結果（2026-12-07、人がブラウザで確かめた）**：狭い幅（375px くらい）で、右のかたまりが次の行に回らずに縮み、「テスト 担｜当A」「ログアウ｜ト」と文字の途中で折り返した。
    T060 で直す。T060 の確かめが済むまで [ ] のまま。
  - **結果（2026-12-07、T060 のあと、人がブラウザで確かめた）**：1280px で、一覧・詳細・登録のどれでも、ログイン中とログアウトが右端に出た。
    375px・320px で、ログイン中とログアウトの文字が途中で切れなかった。すべて期待どおりなので [X] にした。
- [X] T060 狭い幅の画面を見やすくする（2026-12-07 にユーザーが追加・決定。T054・T059 の画面の確認のあと）。`index.css`（色・余白は `tokens.css` の既存の変数だけ）と、要るところだけ画面の部品を直す。
  ① 申込管理の上の行：右のかたまり（ログイン中・ログアウト）が縮まず、かたまりごと次の行に回って右寄せになる。担当者名とボタンの文字は折り返さない（T059 の `flex-wrap` の記録と実際の食い違いもここで直す）。
  ② 一覧のキーワード検索：入力欄と「検索」のボタンが縦に並んだとき、すき間を空けてくっついて見えないようにする。
  ③ 一覧の表：セルの文字を折り返さず、表が横に広がって、横スクロール（`.table-wrap`）で見られるようにする。
  ④ タイトル（「カード支払シミュレーション」）とタブ（「分割払い」など）の文字が、言葉の途中で折り返さないようにする。
  jsdom では見た目を確かめられないので、見た目のテストは書かない。
  **完了の条件**：既存のテストがすべて通る（`./mvnw verify`）。人がブラウザで、1280px・375px・320px の幅で見て確かめた。
  - **結果（2026-12-07、実装）**：① `.toolbar-end` に `flex-wrap: wrap`・`justify-content: flex-end` を足し、中の部品に `white-space: nowrap`。
    かたまりが行に収まらなければ次の行に回り、そこでも収まらないとき（320px など）だけ、担当者名とログアウトの間で折り返す。
    ② 狭い画面（36rem 以下）で、「検索」のボタンに上の余白（`--space-2`）を足した。
    ③ 申込の一覧の表に `.list-table` を付け、セルを `white-space: nowrap` にした（返済表と変更履歴の表は変えていない）。
    ④ 見出しに `<wbr>`（「カード支払」と「シミュレーション」の間）と `word-break: keep-all` を付け、狭い画面では文字を `--font-size-lg` にした。
    タブは `white-space: nowrap` にし、収まらないときはタブごと次の行に回す。狭い画面では、タブの左右の余白を `--space-4` にした。
    001 spec に FR-023（狭い幅での折り返し）を足した。`./mvnw verify` が通った（バックエンド 1171 件。フロントエンドのテストとフォーマットの確認も通った。
    `-q` で流したため、フロントエンドの件数はログに出ていない）。コミット `ab39d93`。
  - **結果（2026-12-07、人がブラウザで確かめた）**：すべて期待どおり。
    1280px：今までと同じ見た目。一覧・詳細・登録で、ログイン中とログアウトが右端に出る。
    375px・320px：見出し・タブ・ログイン中とログアウト・検索・表のどれも、文字の途中で切れない。表だけが横にスクロールし、画面全体には横スクロールが出ない。
    320px では、見出しは2行にならず1行に収まった（AI の手順では2行になると見込んでいたが、文字の途中で切れないので期待どおり）。
    分割払い・リボ払いのタブでも計算し、崩れはなかった。
  - **追記（2026-12-21、ユーザーが決定）**：④の見出し（`<wbr>` の位置でだけ折り返す）は、文字を大きくしたとき（ブラウザの文字の大きさ 200% など）に、
    どうしても入りきらないときだけ、画面を横にはみ出させないよう言葉の途中で折り返す（001 spec FR-023 の追記）。文字の大きさ 100% の見た目は変えない。
    狭い画面の左右の余白（ページ・枠・控えめなボタン）も、文字といっしょに大きくならない値（px）にした（`fix/text-zoom-overflow`）。

---

## Phase 7: コードレビューの Minor の直し（2026-12-14 にユーザーが追加・決定。spec FR-021〜FR-023）

PR #47 のコードレビューの Minor 1・3・4（`docs/sprint-plan.md` のバックログ）を、1つの PR（`fix/004-minors`）で直す。テストを先に書き、落ちることを確かめてから直す。

- [X] T061 ログアウトの失敗の表示と、送っているあいだのボタン（spec FR-021）。`ApplicationPage.test.tsx` に、①失敗して確かめ直した結果がログインしたままなら
  「ログアウトできませんでした。もう一度お試しください」が `role="alert"` で出る ②送っているあいだはボタンが押せない（2回押しても送るのは1回）
  ③確かめ直した結果がログインしていなければ、その表示は出さずにログインの画面、のテストを足し、落ちることを確かめてから `ApplicationPage.tsx` を直す。
  **完了の条件**：足したテストが、直す前に落ち、直したあとに通る。
  - **結果（2026-12-14）**：テストを4件足した（①②③と、もう一度押すと知らせが消えること）。直す前に①②と「消えること」の3件が落ちた
    （③は今の動きのまま通る。知らせを足したあとも出ないことを確かめるために残した）。直したあと、4件とも通った。
    知らせは担当者名とボタンの下の行に、右寄せで出す（`index.css` の `.toolbar-message`）。
- [X] T062 長い担当者名の折り返し（spec FR-022）。T060 の「担当者名とボタンの文字は、言葉の途中で折り返さない」を、担当者名についてだけ変える
  （ボタン・タブ・見出し・一覧の表は T060 のまま。2026-12-14 にユーザーが決定）。`index.css` の `.toolbar-end` で、担当者名だけ言葉の途中でも折り返す。
  見た目は自動のテストで確かめられない（テストの画面には幅がない）ため、人がブラウザで確かめる。
  **完了の条件**：人が、50文字の担当者名（全角50文字と、空白のない半角50文字）で、320px・375px の幅で、横にはみ出さず名前がすべて見え、ボタンが右端にあることを確かめた。
  - **結果（2026-12-14、実装）**：`.toolbar-end > p` を `white-space: normal`・`overflow-wrap: anywhere` にした（ボタンは `nowrap` のまま）。
  - **結果（2026-12-14、人がブラウザで確かめた）**：期待どおり。
- [X] T063 アプリのエラーの画面（spec FR-023）。`src/main/resources/static/error/404.html`・`5xx.html` を置く（Spring Boot が、画面からのリクエストのときだけ使う）。
  先に、アプリを起動するテストで、画面として `GET /login` を開くと 404 で「ページが見つかりません」が出て「Whitelabel」が出ないこと、
  API のない場所は今までどおり JSON で返ることを書き、落ちることを確かめる。500 のページも同じ形で確かめる。E2E に、`/login` を開くとエラーの画面が出るテストを足す。
  **完了の条件**：足したテストが、直す前に落ち、直したあとに通る。人がブラウザで `/login` を開き、アプリのエラーの画面が出ることを確かめた。
  - **結果（2026-12-14、実装）**：`ErrorPageTest`（5件）を足した。直す前に、404 の2件と 500 の1件が Whitelabel Error Page で落ちた
    （API の JSON の 404 と、ログインしていない人の 401 は、今の動きのまま通る。変えないことを確かめるために残した）。
    E2E の `error-page.spec.ts` は、直す前の jar で、見出しが見つからずに落ちた。直したあと、`./mvnw verify`（バックエンド 1206 件・スキップ 1 件は前からの
    `StaffFilterPerformanceTest`、フロントエンド 432 件）と E2E（5 件）が通った。
    500 の画面は、わざと誤りを起こす場所が本番のアプリにないため、E2E では確かめない（バックエンドのテストだけ）。
  - **結果（2026-12-14、人がブラウザで確かめた）**：期待どおり。
- [X] T064 PR #62 のコードレビューの Minor の直し（2026-12-14 にユーザーが追加・決定）。テストを先に書き、落ちることを確かめてから直す。
  ① Minor 1：ログアウトの失敗の知らせのあと、期限切れになってログインし直すと、知らせがまた出ていた。知らせをログイン中の状態（`Auth` の `loggedIn`）の中に持ち、
  ログインし直すと残らないようにする（spec FR-021）。② Minor 2：404 以外の 4xx（405 など）でも Whitelabel が出ないよう、`static/error/4xx.html` を足す（spec FR-023）。
  ③ Minor 3：エラーの画面の応答には charset が付かないので、`<meta charset>` を日本語のコメントより前に置く。
  **完了の条件**：足したテストが、直す前に落ち、直したあとに通る。
  - **結果（2026-12-14）**：①`ApplicationPage.test.tsx` に「失敗の知らせのあと期限切れになり、ログインし直すと、知らせは出ない」を足し、直す前に知らせが残って落ちた。直したあと通った。
    ②`ErrorPageTest` に、ログイン中に画面で `GET /api/installment-simulations`（POST だけを受ける）を開くと 405 でアプリの画面が出るテストを足し、直す前に Whitelabel で落ちた。
    ③`ErrorPageTest` に、3つのエラーの画面で `<meta charset="utf-8"` が日本語より前・1024 バイトより前にあるテストを足し、直す前に 404.html で落ちた。②③とも直したあと通った。
  - **直さずに残すもの（メモ。2026-12-14 にユーザーが決定）**：
    - Minor 4：`ErrorPageTest` は、500 を起こすためのテスト用の場所を読み込むので、ほかのテストと Spring のコンテキストを共有できず、Testcontainers 付きのコンテキストがもう1つ立つ
      （verify が少し重くなる。verify のメモリ不足の件は CLAUDE.md）。
    - Minor 5：E2E の `error-page.spec.ts` は、`/login` がログインしなくても開けること（Spring Security の `formLogin().permitAll()` が既定のログインページの URL を許していること）に頼っている。
      `loginPage` の設定を変えると前提が崩れる。同じ前提は `ErrorPageTest` でも確かめている。
- [X] T065 PR #62 の2回目のコードレビューの Minor の直し（2026-12-14 にユーザーが追加・決定）。
  ① Minor 1：ログアウトの返事を待つあいだに期限切れになり、ログインし直すと、古い返事が来るまでボタンが押せず、返事が来ると画面の状態が上書きされていた（spec FR-021）。
  ログアウトの処理ごとに番号を持ち、期限切れで番号を進めて、古い処理の結果を捨てる。期限切れのときに、送っているあいだの印も解く。
  ② Minor 2：`ErrorPageTest` の 405 のテストに、ログインしてから開く理由（GET はログインが要り、しないと 401 で 405 まで届かない）をコメントで書く。
  **完了の条件**：①のテストが、直す前に落ち、直したあとに通る。
  - **結果（2026-12-14）**：`ApplicationPage.test.tsx` に「返事を待つあいだに期限切れになりログインし直すと、ボタンを押せ、古い返事で画面が変わらない」を足した。
    直す前はボタンが押せないままで落ちた。期限切れで送っているあいだの印を解くだけにすると、古い返事でログインの画面に戻されて落ちた。番号で古い結果を捨てると通った。

---

## Dependencies & Execution Order

- **Phase 1（確かめ）** → **Phase 2（土台）**：Phase 1 の結果が前提どおり（または人が判断した）でないと、Phase 2 に進まない。
- **Phase 2** の中：T006 → T007 → （T008・T009 は Spring なしなので並行できる）→ T010 → T011 → T012 → T013 → T014〜T018（1つのコミット）。
- **Phase 3（US1）** は Phase 2 のあと。バックエンド（T019・T020 → T025）と画面（T021〜T024 → T026〜T029）は並行できる。
- **Phase 4（US2）** は Phase 2 のあと。US1 の画面（T029）が終わっていなくても、バックエンド（T030〜T034・T036〜T039）は進められる。画面（T035・T040）は T029 のあと
  （`ApplicationPage.test.tsx` の `getMe` のモックが要るため）。
- **Phase 5（US3）** は Phase 3 のあと（ログインの画面と `LoginForm` の `expired` を使う）。
- **Phase 6** は Phase 3〜5 のあと。T049・T050・T051・T052 は並行できる。T056 は T055 のあと、マージの前。

### 並行の例

- Phase 2：T008（`InitialStaffSettingsTest`）と T010（`StaffRepositoryTest`）は別のファイルなので並行して書ける。
- US1：T019（`LoginApiTest`）・T020（`SessionFixationTest`）・T021（`csrf.test.ts`）・T022（`{auth}/api.test.ts`）・T023（`LoginForm.test.tsx`）は並行して書ける。
- US2：T030・T031・T032・T033・T035 は並行して書ける。
- US3：T042・T043・T044 は並行して書ける。

## Implementation Strategy

- **MVP は Phase 1〜3（US1）**：申込管理にログインが要るようになり、ADR 0010 の「誰でも使える」を解消する。この時点では、担当者名はまだ自己申告。
- 次に **US2**（担当者名の自動の記録）で、ADR 0010・0013 の「誰が操作したかを保証できない」を解消する。
- 最後に **US3**（ログアウト・期限切れの画面）。期限の30分そのもの（`server.servlet.session.timeout`）は US3 で入れる。US1 の時点では Tomcat の既定（30分）で動く。
- PR は1つ（`feature/staff-auth`）にまとめる。US1 だけで先にマージすると、EC2 の `.env` の準備（T056）が要るので、マージは Phase 6 のあとに1回だけにする。
