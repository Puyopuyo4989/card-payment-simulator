# 調査結果（Phase 0）：申込管理の担当者のログイン

**Date**: 2026-12-03 | **Spec**: [spec.md](spec.md) | **Plan**: [plan.md](plan.md)

技術の前提は ADR と 003 の計画を引き継ぐ（R1）。この文書には、**新しく決める必要があることだけ**を書く。

- **【決めてほしい】**（R2〜R6）：spec の「plan への引き継ぎ」と ADR 0014 が「plan で決める」としたもののうち、作りや運用が大きく変わるもの。
  **2026-12-03 に、すべて推奨の案（案A）に決まった。** R4 にあわせて、spec の FR-015 にパスワードの文字の条件を足した。
- **【提案】**（R7〜R14）：AI の案。違っていたら直す。

---

## R1. これまでの機能から引き継ぐこと（新しく決めない）

- Java 25、Spring Boot 4.1 系、Spring JDBC の `JdbcClient`（JPA は入れない）、PostgreSQL 18.6 ＋ Flyway、React 19.3.1、Vite ＋ Vitest（ADR 0001・0011・0012）。
- API のエラーは Problem Details（RFC 9457）。`type` は `about:blank`、入力の誤りは `errors[]`（`field`・`message`）（003 contracts）。
- 入力の前後の空白（全角も）は `InputRules.strip` で取り除き、文字数はコードポイントで数える（003 R9）。
- 個人情報・理由・パスワードは、ログ・例外のメッセージ・`toString` に出さない（003 R11-1）。この機能では、パスワードとログインIDも対象に足す（R13）。
- テストの DB は Testcontainers を JVM 全体で1つ共有し、DB を使うテストは各テストの前に申込の2つの表を `TRUNCATE` する（003 R6）。
- 画面は、ルーターを使わず、タブで切り替える（`App.tsx`）。
- 追加する依存は `spring-boot-starter-security` と、テスト用の `spring-security-test` の2つ（ADR 0014「実装は Spring Security を使う」）。

---

## R2. 【決めてほしい】変更履歴と担当者のつなぎ方（spec「plan への引き継ぎ」）

変更履歴（`card_application_status_history`）には、今 `staff_name`（varchar(50)、NOT NULL、自己申告）がある。
この機能の前の行は、担当者の ID を持たない（担当者の表がまだない）。

### 案A：担当者の ID の列（NULL を許す）を足し、担当者名の写しも今までどおり持つ（推奨）

- Flyway の V4 で、変更履歴に `staff_id bigint REFERENCES staff (id)` を足す。この機能の前の行は `NULL`（自己申告の行）。
- この機能のあとの行は、`staff_id` にログインした担当者の ID、`staff_name` に操作したときの担当者名の写しを入れる。
- 詳細の画面と API は、今までどおり `staff_name` を表示する（担当者の表とつながなくても読める）。
- 良い点：
  - 担当者名が同じ人が2人になっても（今後、担当者を増やしたとき）、どの担当者が操作したかを ID で見分けられる。
    「誰が操作したかをシステムとして保証する」（ADR 0010・0013 の悪い影響の解消）を、名前の文字でなく ID で守れる。
  - 「この機能の前の行（自己申告）」と「あとの行（ログイン）」を、`staff_id` が `NULL` かどうかで見分けられる。
  - 表示は `staff_name` のままなので、画面と API の応答の形は変わらない。
- 悪い点：
  - 外部キーがあるので、変更履歴がある担当者の行は消せない。パスワードを変えるとき「行を消して作り直す」手順は使えない（R3 の案A で解決する）。
  - 列が1つ増える。新しい行で `staff_id` が必ず入ることは、DB では守れない（古い行が `NULL` のため）。アプリのテストで守る。

### 案B：担当者名の写し（文字）だけを持つ（今の列のまま）

- 変更履歴の表は変えない。ログインした担当者の名前を `staff_name` に入れるだけ。
- 良い点：DB の変更がいちばん少ない。担当者の行を消しても、履歴は何も変わらない。
- 悪い点：同じ名前の担当者が2人いると見分けられない。この機能の前の行（自己申告）と、あとの行を見分けられない
  （「自己申告の名前」と「ログインした人の名前」が同じ列に区別なく入る）。

### 案C：担当者の ID だけを持ち、名前は担当者の表から読む

- 採らない。この機能の前の行は担当者の ID がないので、`staff_name` を消せない。結局、案A と同じ列が要り、読み方だけが複雑になる。

---

## R3. 【決めてほしい】パスワードを変える手順（spec FR-016、「plan への引き継ぎ」）

この機能では、パスワードを変える画面・API・環境変数を持たない（Q2: A）。人が DB を手で操作する手順を quickstart に書く。

### 案A：パスワードのハッシュだけを書き換える（推奨）

1. 新しいパスワードのハッシュ（BCrypt）を、アプリの外で作る。たとえば、使い捨てのコンテナの `htpasswd` を使う
   （`docker run --rm -it httpd:<版> htpasswd -nBC 10 ""`。パスワードはプロンプトで入力し、コマンドの引数や履歴に残さない）。
2. `docker compose exec db psql` で、`UPDATE staff SET password_hash = '{bcrypt}<作ったハッシュ>' WHERE login_id = '<ログインID>'` を流す。
3. 新しいパスワードでログインできること、古いパスワードでログインできないことを確かめる。

- 良い点：担当者の ID が変わらないので、変更履歴の `staff_id`（R2 の案A）が切れない。再起動も要らない（次のログインから効く）。
- 悪い点：ハッシュを作る道具（`htpasswd`）が要る。`htpasswd` は `$2y$` で始まるハッシュを出す。Spring Security の BCrypt が `$2y$` を読めることを、
  実装のときにテストで確かめる（読めなければ、ハッシュを作る別の手段を quickstart に書く）。

### 案B：担当者の行を消し、新しい環境変数で再起動する（spec を書いたときの想定）

- 良い点：ハッシュを作る道具が要らない（アプリが起動のときに作る）。
- 悪い点：R2 で案A を選ぶと、変更履歴がある担当者の行は外部キーで消せない。消せるようにする（`ON DELETE SET NULL`）と、
  その担当者の操作が「自己申告の行」と見分けられなくなる。ID も変わる。R2 で案B を選んだときだけ使える。

---

## R4. 【決めてほしい】ハッシュの方式と、パスワードに使える文字（spec FR-012・FR-015、「plan への引き継ぎ」）

### ハッシュの方式

- **BCrypt を使う（推奨）。** Spring Security の `DelegatingPasswordEncoder`（`PasswordEncoderFactories.createDelegatingPasswordEncoder()`）で、
  保存する値の先頭に `{bcrypt}` を付ける。強さ（cost）は既定の 10。
  - 追加の依存が要らない（Argon2・scrypt は Bouncy Castle が要る）。
  - 先頭の `{bcrypt}` で方式が分かるので、あとで方式を変えるときも、古いハッシュを読める。
- 採らない案：Argon2（依存が増える。1人・架空のデータで、BCrypt との差を説明する理由がない）、PBKDF2（Spring の既定の値が古い版との互換のためのもので、設定を自分で決める必要がある）。

### 使える文字

BCrypt は 72 バイトより後ろを使わない。Spring Security 6.3 以降は、72 バイトを超えるパスワードのハッシュを作ろうとすると例外を出す。
UTF-8 では全角の文字が3バイトなので、64 文字でも 72 バイトを超えることがある。

#### 案A：半角の英数字と記号（`!`〜`~`。空白を含まない）だけにする（推奨）

- 1文字が1バイトなので、64 文字でも 64 バイトで、72 バイトを必ず下回る。「12〜64文字」の条件だけで、バイト数を考えずに済む。
- 空白を含めないので、環境変数（`.env`）の前後の空白の扱いで食い違わない。spec のエッジケース「パスワードの前後の空白は取り除かずに照合する」とも矛盾しない
  （空白を含むパスワードは作れないので、空白を付けて入力すれば、照合に失敗するだけ）。
- spec の FR-015 の表に「半角の英数字と記号だけ（空白を含まない）」を足す必要がある（spec の変更）。

#### 案B：文字の種類は決めず、「64文字以下、かつ UTF-8 で 72 バイト以下」とする

- 全角の文字も使える。条件が2つになり、エラーの文が分かりにくい（「64文字以下」なのに通らないことがある）。

#### 案C：文字の種類もバイト数も決めない

- 採らない。全角の文字を含む長いパスワードで、起動のときに例外になる（理由が分かりにくい）。

ログインのときに64文字を超えるパスワードが送られたときは、照合せずに、誤りと同じ「ログインIDまたはパスワードが正しくありません」を返す
（とても長い値でハッシュの計算に時間を使わせないため。spec FR-005 と同じ文）。

---

## R5. 【決めてほしい】テストでの最初の担当者の値（spec「plan への引き継ぎ」）

起動のとき、担当者が1人もいなければ、環境変数（Spring のプロパティ `app.initial-staff.*`、R10）から作り、なければ起動を止める（spec FR-015）。
Testcontainers の DB は空なので、`@SpringBootTest` のテストすべてに値が要る。

### 案A：`TestcontainersConfiguration` で値を渡す（推奨）

- `TestcontainersConfiguration`（DB を使うテストはすべて `@Import` している）に、`DynamicPropertyRegistrar` の Bean を足し、
  `app.initial-staff.login-id`・`name`・`password` に、テストだけで使う架空の値を入れる。
- 値は、テストの補助のクラス（例：`TestStaff`）に定数で置き、テストからログインするときにも同じ定数を使う。
- 良い点：DB を使うテストが、どれも1か所の設定で同じ担当者を持つ。DB を使わないテスト（`@WebMvcTest` のシミュレーションのテスト）は、
  担当者を作る処理（R10）が Bean として読み込まれないので、値が要らない。
- 悪い点：値がテストのコードにある。架空の値で、テストの中だけで使うものだが、gitleaks に「パスワードらしい値」として止められないか、最初のコミットで確かめる。

### 案B：`src/test/resources/config/application.properties` に書く

- Spring Boot は `classpath:/config/application.properties` を、`classpath:/application.properties` より強く読む。
  `src/test/resources/application.properties` に置くと、本番の `application.properties`（DB の設定など）を隠してしまうので、`config/` に置く必要がある。
- 悪い点：この読まれ方を知らないと、なぜ効いているか分からない。設定がテストのコードから離れる。

### 案C：テストのクラスごとに `@SpringBootTest(properties = …)` で書く

- 悪い点：DB を使うテストのクラス（今9つ）すべてに書く必要があり、書き忘れると起動が止まる。値がそれぞれ違うと Spring のコンテキストが分かれ、テストが遅くなる。

### 担当者の表の片付け

- 担当者は、Spring のコンテキストが起動するときに1回だけ作られる。各テストの前の `TRUNCATE`（`CardApplicationTables.clear`）では、**担当者の表を空にしない**。
  空にすると、同じコンテキストの次のテストでログインできなくなる。
- 変更履歴の `TRUNCATE` は今までどおり。変更履歴から担当者への外部キー（R2 の案A）は、変更履歴を空にする向きなので邪魔にならない。
- 担当者を作る処理そのもののテスト（担当者が0人・1人のとき、値がない・誤りのとき）は、Spring を起動しない単体テストと、
  担当者の表を自分で用意するリポジトリのテストで行う（R10）。

---

## R6. 【決めてほしい】CSRF の対策をかける範囲（ADR 0014「plan で決める」）

分割払い・リボ払いのシミュレーションの API は `POST`（`/api/installment-simulations`・`/api/revolving-simulations`）で、ログインなしで使う（spec FR-002）。

### 案A：シミュレーションの API は CSRF の対象から外す（推奨）

- シミュレーションは、計算するだけで、データを保存も変更もしない。ログインしているかどうかで結果も変わらない（spec FR-002）。
  ほかのサイトから送らせても、送らせた側が得るものはない（結果は送らせた側には読めず、何も変わらない）。
- 今のシミュレーションの画面（`shared/postSimulation.ts`）とテスト（`@WebMvcTest`）を変えずに済む（spec SC-004「既存のテストがすべて通る」）。
- CSRF の対象：ログイン・ログアウト・申込の登録・状態の変更・差し戻し（spec FR-011）。

### 案B：すべての `POST` に CSRF の対策をかける

- 良い点：「`POST` はすべてトークンが要る」と一律で、外し忘れ・外しすぎの心配がない。
- 悪い点：シミュレーションの画面も、トークンを読んで付ける必要がある。シミュレーションのテスト（`@WebMvcTest`）にも `csrf()` を足す必要がある。
  ログインしていない人のトークンも発行することになる。

---

## R7. 【提案】ログインの状態の保存先：サーバーのメモリ（Tomcat のセッション）

- セッションは、Tomcat のメモリに置く（Spring Session は入れない）。サーバーは1台（ADR 0009）。
- デプロイ・再起動のたびに、ログインし直しになる。使うのは1人で、デプロイはマージのときだけなので、受け入れられる。
- 採らない案：Spring Session JDBC（DB に置く）。再起動してもログインが続くが、表と依存が増え、期限切れのセッションの片付けも要る（原則VIII）。
- Cookie：名前は既定（`JSESSIONID`）、`HttpOnly`、`SameSite=Lax`。`Secure` は付けない（HTTPS がない。ADR 0015）。
  `server.servlet.session.cookie.*` で設定する。

## R8. 【提案】ログイン・ログアウト・ログイン中の担当者の API

- Spring Security の `formLogin` を使い、成功・失敗のときに画面遷移ではなく JSON を返すようにする（ハンドラーを差し替える）。
  - ログイン：`POST /api/auth/login`（`application/x-www-form-urlencoded`、`loginId`・`password`）。
    `formLogin` を使うと、セッション ID の付け替え（spec FR-010）と CSRF のトークンの付け替えを、Spring Security が行う。
  - ログアウト：`POST /api/auth/logout`。セッションを消し、204 を返す。
  - ログイン中の担当者：`GET /api/auth/me`。ログインしていれば `{ "loginId", "staffName" }`、していなければ 401。画面は、申込管理のタブを開いたときにこれを呼び、
    ログインの画面を出すかどうかを決める。
- 採らない案：自分で書くログインのコントローラー（JSON で受ける）。セッション ID の付け替え・`SecurityContext` の保存・CSRF のトークンの付け替えを自分で書くことになり、
  抜けがあっても気づきにくい。
- ログインIDの前後の空白は、担当者を DB から読む処理（`UserDetailsService`）で取り除く（spec FR-004）。大文字・小文字は区別する（PostgreSQL の `=` は区別する）。
- ログインIDまたはパスワードが未入力（空白だけを含む）のときは、照合せずに 400 と `errors[]` を返す（spec US1-4）。
  それ以外の失敗は、すべて 401 と同じ文（spec FR-005）。存在しないログインIDでも、Spring Security の `DaoAuthenticationProvider` が
  ダミーのハッシュで照合するので、応答の時間でも見分けにくい。

## R9. 【提案】ログインしていないとき・期限切れのとき・CSRF のトークンがないときの応答

- 申込管理の API（`/api/card-applications/**`、`/api/auth/me`）を、ログインせずに（または期限切れのあとに）呼んだとき：401 と Problem Details
  （`title`「ログインが必要です」）。画面へのリダイレクトはしない（spec FR-003）。
- 期限切れと、最初からログインしていないことは、サーバーでは区別しない（どちらも 401）。画面は「ログインしていたのに 401 になった」ときに、
  「ログインの期限が切れました。もう一度ログインしてください」を出す（spec FR-009）。
- CSRF のトークンがない・合わないとき：403 と Problem Details（`title`「画面を開き直してから、もう一度操作してください」）。
- CSRF のトークンの渡し方：Spring Security の SPA 向けの設定（Cookie `XSRF-TOKEN` を画面の JavaScript が読み、ヘッダー `X-XSRF-TOKEN` で送る）。
  Spring Security 7 の `csrf.spa()` があればそれを使い、なければ `CookieCsrfTokenRepository.withHttpOnlyFalse()` と、トークンをそのまま受け付けるハンドラーで同じことをする
  （実装の最初に確かめる）。

## R10. 【提案】最初の担当者を作る処理

- Spring Boot の `ApplicationRunner`（起動の最後に1回動く）で、担当者の表が0行のときだけ作る（spec FR-014）。
- 値は Spring のプロパティ `app.initial-staff.login-id`・`app.initial-staff.name`・`app.initial-staff.password` から読む。
  環境変数では `APP_INITIAL_STAFF_LOGIN_ID`・`APP_INITIAL_STAFF_NAME`・`APP_INITIAL_STAFF_PASSWORD`（Spring Boot の読み替え）。
- 0行で、値がない・誤り（FR-015、R4）のときは、例外を投げて起動を止める。ログ（例外のメッセージ）には項目の名前だけを出す
  （例：「APP_INITIAL_STAFF_PASSWORD がありません」。文の一覧は data-model.md 3）。値は出さない。
- 1行以上あるときは、値を読まず、確かめもしない（環境変数を消してもよい。quickstart で、作ったあとに `.env` からパスワードを消すことを勧める）。
- 確かめる順番とメッセージは data-model.md 3 に書く。値の確かめ（Spring を起動しない単体テスト）と、作る・作らないの判断（リポジトリを使うテスト）を分ける。

## R11. 【提案】画面

- 申込管理のタブを開いたとき、`GET /api/auth/me` を呼ぶ。401 ならログインの画面、200 なら今の申込管理の画面（一覧）を出す。
- ログインの画面：ログインID・パスワードの入力欄と「ログイン」ボタン。エラーは今の画面と同じ部品（`fieldErrors`）で出す。
  パスワードの入力欄は `type="password"`、`autocomplete="current-password"`。ログインIDは `autocomplete="username"`。
- ログインしたあと：申込管理の画面の上に「ログイン中：テスト 担当A」と「ログアウト」ボタンを出す。
- 申込管理の API が 401 を返したら（期限切れ）、入力の途中の内容は捨て、ログインの画面と「ログインの期限が切れました。もう一度ログインしてください」を出す。
  `api.ts` の結果の種類に `unauthorized` を足す。
- 状態の変更のフォーム（`StatusChangeForm`）と差し戻しのフォーム（`CorrectionForm`）から、担当者名の入力欄を消す（spec FR-018）。
- `POST` のときは、Cookie `XSRF-TOKEN` を読んでヘッダー `X-XSRF-TOKEN` に入れる（申込管理の `api.ts` とログイン・ログアウトだけ。R6 の案A のとき）。
- 開発のとき（`npm run dev`）は、Vite の `/api` のプロキシで同じオリジンに見えるので、Cookie はそのまま使える。

## R12. 【提案】30分の期限と、何をしたら延びるか

- `server.servlet.session.timeout=30m`。Tomcat は、セッションを使ったリクエストのたびに、最後に使った日時を更新する。
- ~~spec の Assumptions は「シミュレーションのタブを使っても延びない」としている。~~ → **R16（T004）で延びると分かり、spec の Assumptions を「延びる」に直した（2026-12-03 にユーザーが決定）。**
  延ばさない設定は作らない。
- 期限切れのテストは、30分待たずに、MockMvc で無効にしたセッション（`session.invalidate()`）を使うか、
  テストだけ期限を短くした設定で行う（tasks で決める）。画面の期限切れは、API の 401 を返すモックで確かめる。

## R13. 【提案】パスワード・ログインIDを出さない決まり（003 R11-1 に足す）

- ログインのリクエストを表すクラスを作るときは、`toString` でパスワードを出さない。
- 最初の担当者の値のクラス（R10）も、`toString` でパスワードを出さない。`@ConfigurationProperties` にするときも同じ。
- Spring Security の DEBUG のログは有効にしない（本番の `application.properties` に書かない）。
- `/actuator/env` などは公開しない（今は `health` だけ。変えない）。
- ログイン ID は個人情報ではないが、ログには出さない（失敗の回数などを数えるために出す必要が出たら、そのときに決める）。

## R14. 【提案】ログインが要らないもの

- `GET /`・`/index.html`・画面の JS・CSS など（静的なファイル）、`/api/installment-simulations`・`/api/revolving-simulations`、
  `/actuator/health`（CI のデプロイのジョブが確かめる）、`/error`。
- それ以外は、すべてログインが要る（許可を足し忘れても、守る側に倒れる）。

## R15. 性能

- spec SC-007（30秒以内にログイン）：BCrypt（cost 10）の照合は、1回あたり 0.1 秒ほど。問題にならない。
- 003 SC-006（100件で1秒以内）は、セッションの確かめが増えるだけで変わらない。

## R16. 実装の前の確かめの結果（Phase 1、2026-12-03）

- 場所：使い捨てのブランチ `spike/staff-auth-checks`（ローカルだけ。push・マージしない。消すのは T058）。本物のサーバー（`RANDOM_PORT`）と Testcontainers で確かめた。
- 版：Spring Boot 4.1.2、Spring Security 7.1.2（`./mvnw dependency:tree`）。
- テストのファイルは、tasks の名前と違い、`SpikeServerTest`（T001・T002・T004）、`HtpasswdHashSpikeTest`（T003）、`SpikeIgnoringTest`（T004 の切り分け）にまとめた。確かめた中身は tasks のとおり。

| 確かめ | 前提 | 結果 | 判定 |
|---|---|---|---|
| T001 `csrf.spa()` | ある。`XSRF-TOKEN` が `HttpOnly` なしで届き、`X-XSRF-TOKEN` で通る | `CsrfConfigurer#spa()` がある。ログインしていない `GET /api/auth/me`（401）でも `XSRF-TOKEN`（`HttpOnly` なし）が届く。トークンありの `POST` はコントローラーまで届き、なしは 403 | 前提どおり |
| T002 `formLogin` を JSON で | 200 と JSON、誤りで 401、セッション ID が変わる、`XSRF-TOKEN` が新しくなる、未ログインで 401 | (1) 200・JSON・リダイレクトなし (2) 401・JSON (3) ID が変わり、前の ID では 401 (4) 新しい値になる (5) `authenticationEntryPoint` の差し替えで 401 | 前提どおり |
| T003 `$2y$` のハッシュ | 読める。自分のハッシュは `{bcrypt}$2a$10$`・68文字。72バイト超えで例外 | `httpd:2.4`（`sha256:eef26a140e2817b6d9fa9b9eba883eb79b5a40032ca988503c8f7e40f90d0959`）の `$2y$` で `true`／違うパスワードで `false`。`{bcrypt}$2a$10$`・68文字。73バイトの `encode` は `IllegalArgumentException("password cannot be more than 72 bytes")`（`matches` は例外でなく `false`） | 前提どおり |
| T004 シミュレーションで期限が延びるか | 延びない | **延びる**。ログインした Cookie を付けると、シミュレーションの2つの API（200・400 のどちらでも）と `GET /`（静的なファイル）でも `lastAccessedTime` が更新された。シミュレーションを `web.ignoring()` で Spring Security に通さなくしても更新されたので、更新しているのは Spring Security ではなく Tomcat（サーブレット）の層。どの処理かまでは特定していない。保護したパスでは操作のたびに更新される（US3-3 の確かめの条件を満たす）。`maxInactiveInterval` は 1800 秒 | **前提と違う** |

- T004 の扱い（2026-12-03 にユーザーが決定）：spec の Assumptions を「延びる」に直す。延ばさない作りにはしない。
  画面に自動で定期的にリクエストを送る作り（ポーリングなど）がないことをコードで確かめ、spec に書き添えた（何も操作しなければ30分で切れる）。
- 実装への引き継ぎ：T001 で 403 の本文は Spring Boot の既定のエラーの JSON（`timestamp`・`error`・`path`）だった。Problem Details にするのは、計画どおり `AccessDeniedHandler`（T015）で行う。
  CSRF のトークンなしのログインも 403 になる（spec US1-5 の注記のとおり）。
