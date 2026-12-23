---

description: "本番のログを残し、ERROR をメールで知らせる機能のタスク一覧"
---

# タスク：本番のログを残し、ERROR をメールで知らせる

**Input**: `specs/007-log-monitoring/` の設計文書

**Prerequisites**: [plan.md](plan.md)、[spec.md](spec.md)、[research.md](research.md)、[data-model.md](data-model.md)、
[contracts/prod-compose-app.md](contracts/prod-compose-app.md)、[contracts/error-alert.md](contracts/error-alert.md)、[quickstart.md](quickstart.md)

**Tests**: constitution 原則I（TDD必須）により、設定とコードを変える前に、失敗するテストを書く。テストのタスクは、対応する変更のタスクより前に置いている。
進め方は Superpowers の test-driven-development に従う（ADR 0007）。

**red の決まり**（006 と同じ。人が決めたこと）：

- **コンパイルが通らないことだけで、red とみなさない。** コンパイルを通す最小の形を作ってから、新しいテストが1件ずつ、期待値の違いか例外で落ちることを確かめる。
- 1件ずつの red を見られなかったテストは、その理由をタスクの下に書き、人に報告する。

**完了の条件**: 各タスクの「**完了の条件**」をすべて満たしたら、印（`[x]`）を付け、タスクの下に「**結果（日付）**」を書く（spec FR-002、constitution「検証は人が行う」）。
満たせないとき・plan と違う事実が分かったときは、印を付けずに作業を止め、人に報告する。

**Organization**: spec のユーザーストーリーの順（US1 → US2 → US3）に分けた。US3 のうち AWS の設定は人の作業で、リポジトリに入るのは手順書だけである。

| フェーズ | 内容 |
|---|---|
| Phase 1 | 始める前の確かめ（ブランチと、今の verify が通ること） |
| Phase 2 | Foundational：なし（ストーリーどうしで共有する土台がない） |
| Phase 3 | US1 送る前に、ログに個人情報が出ていないことを確かめる（P1）🎯 MVP |
| Phase 4 | US2 デプロイしてもログが残り、AWS の画面で読める（P2）：`compose.prod.yaml`・`.env.example` |
| Phase 5 | US3 ERROR をメールで知らせる（P3）：手順書・ADR 0021 |
| Phase 6 | 仕上げ：verify、PR の前の確認、人の AWS の設定、EC2 での確かめ |

## 書き方：`[ID] [P?] [Story] 内容`

- **[P]**：並行して進められる（別のファイルで、終わっていないタスクに依存しない）
- **[Story]**：どのユーザーストーリーのタスクか（US1・US2・US3）

## パスの決まり

- `{main}` ＝ `src/main/java/com/example/cardpayment`、`{test}` ＝ `src/test/java/com/example/cardpayment`

## 全タスクで守ること

- **作業を始める前と、コミットの前に、`git branch --show-current` が `feature/log-monitoring` であることを確かめる**（CLAUDE.md）。
- **AI は AWS に一切つながない**。AWS の設定（ロググループ・IAM・SNS・メトリクスフィルター・アラーム）と EC2 の `.env` の変更は、人が手順書で行う（constitution「権限が要る操作は人が行う」、spec FR-013）。
- **本番の環境に固有の値をリポジトリに書かない**：リージョン、AWS のアカウント ID、メールの宛先、ARN（spec FR-015、原則IV・VII）。手順書では `<REGION>`・`<ACCOUNT_ID>`・`<EMAIL>` のような置きかえる値で書く。
- **アプリのコード（`{main}`・`frontend/src`）は、US1 で個人情報が出るところが見つかったときだけ変える**（plan「今の動きを変えない」、research R1）。画面・API・DB・手元と CI のログの形は変えない。
- **今のテストの期待値を変えない**。変えたくなったら、作業を止めて人に報告する。
- **データは架空のものだけ**（原則IV。例：氏名「ログ確認 太郎」、電話番号「090-0000-1234」、勤務先「ログ確認商事」。quickstart.md A）。
- **範囲外は作らない**（原則VIII、spec「対象外」）：外からの死活監視、メール以外の知らせ、ログの画面、性能の監視、DB のログを送ること、個人情報を伏せる仕組み（research R6）、EC2 の起動の仕組み（research R5）、ERROR をわざと出すための API や画面。
- `./mvnw verify` の前に、動かしているアプリ（`spring-boot:run`・`npm run dev`）を止める（CLAUDE.md）。
- `docs/sprint-plan.md` の「実績」の表と `docs/ai-review-log.md` には書き足さない（CLAUDE.md）。

---

## Phase 1: 始める前の確かめ

- [x] T001 ブランチが `feature/log-monitoring` であること、`git status` にコミットしていない変更がないことを確かめ、動かしているアプリを止めてから `./mvnw verify` を流す（場所：リポジトリの根）。
  **完了の条件**：verify が通った（テスト・カバレッジ・フォーマット・ESLint・Error Prone）。通らなければ、何もせずに止めて報告する。テストの JVM が止まったときは、CLAUDE.md の手順で証拠を残して報告する。
  **結果（2026-12-21）**：
  - 動いているアプリがないことを確かめてから流した。`./mvnw verify` が通った（約1分半、終了コード 0）。
  - 流している途中に T002 のテストのファイルを置いた。そのファイルが今回の verify に入ったかは未確認。T013 でもう一度全体を流す。

---

## Phase 2: Foundational

ストーリーどうしで共有する土台がないので、**このフェーズのタスクはない。**

---

## Phase 3: User Story 1 - 送る前に、ログに個人情報が出ていないことを確かめる (Priority: P1) 🎯 MVP

**Goal**: アプリのログに個人情報が出ないことを、残し続ける自動のテストと、1回の人の目での確かめで示す（spec FR-001〜FR-003、research R6）。

**Independent Test**: AWS に何も送らずに、テストと手元のアプリだけで確かめられる（spec US1）。

- [x] T002 [US1] `{test}/logging/LogPrivacyTest.java` を新しく作る。`@SpringBootTest`・MockMvc・Testcontainers（今の API のテストと同じ DB の用意の仕方）・`OutputCaptureExtension` を使い、
  spec FR-001 の操作をすべて行う：申込の登録・状態の変更・差し戻し、入力のエラー、状態のぶつかり（楽観ロック）、予期しないエラー（DB の制約の違反など、実際に起こりうる形。research R6）、担当者のログイン・ログインの失敗・ログアウト。
  入力には目立つ架空の値（氏名・生年月日・電話番号・勤務先・年収・担当者名・パスワード）を使い、そのあいだにアプリが出したログに、その値が1つも入っていないことを確かめる。
  ~~本番と同じ `logstash` の形（`logging.structured.format.console=logstash`）でも同じことを確かめる~~（2026-12-21 にユーザーが変更。下の「完了の条件の変更」）。
  操作の API の形は、003・004・006 の contracts と、今の API のテスト（`{test}/cardapplication/web/`・`{test}/staff/`）に合わせる。
  **完了の条件**（2026-12-21 にユーザーが変更）：テストが通る。文の形で、spec FR-001 の操作がすべて入っている。今のテストの期待値は変えていない。
  あわせて、アプリが MDC などログに付ける項目に個人情報を入れていないことを、コードで確かめた。
  本番の JSON の形での確かめは、`LogstashFormatTest`（形）と T005（人の目。JSON の形のログで見る）で行う。
  **完了の条件の変更（2026-12-21、ユーザーが決定）**：
  - JSON の形（logstash）は、文の形と同じ文（`message`）とスタックトレース（`stack_trace`）を項目に入れるだけである。そのため、ログに個人情報が出ないことは、文の形のテストで足りるとした。
  - ただし JSON の形では、MDC などログに付ける項目も出る。そこに個人情報を入れていないことを、コードで確かめることを条件にした。
  - Spring のテストの文脈で JSON の形にする作りは、Logback が JVM で最初の文脈の設定しか使わず、流れる順で結果が変わるので、使わない（下の結果の1回目）。
  - **MDC などの確かめの結果（2026-12-21）**：`src/main` と `frontend/src` を `MDC`・`ThreadContext`・`addKeyValue`・`atInfo(` などで探して、0件だった。
    ログの設定のファイル（logback の XML）も、`application.properties` の `logging.` の設定もない。
    MDC に値を入れる部品（Micrometer Tracing・OpenTelemetry・logstash-logback-encoder）は、依存にない（`dependency:tree` で確かめた）。
    アプリが自分で書くログは `InitialStaffCreator` の `log.info("最初の担当者を作りました")` の1か所で、値を入れていない。
  **結果（2026-12-21）**：
  - `{test}/logging/LogPrivacyTest.java` を作った。テストは5本で、文の形では5本とも通った。
    1. 登録・状態の変更（審査中・承認）・差し戻し
    2. 入力のエラー（電話番号の誤り）
    3. 状態のぶつかり（古い version、409）
    4. DB の制約の違反（テストの中だけで CHECK 制約を足し、必ず消す）
    5. ログインの失敗・ログイン・ログアウト
  - 探す値：氏名（漢字・カナ）、生年月日、年収、勤務先、電話番号、担当者名（`TestStaff.NAME`）、パスワード（正しいものと誤ったもの）。
  - 4 は、MockMvc が Tomcat を通らないため、処理しきれなかった例外がログに書かれずにテストに返る（最初はこれで落ちた）。
    本番では Tomcat がこの例外を ERROR でスタックトレースごとログに書くので、例外の文とスタックトレースを直接確かめる形にした。
    文には制約の名前が入っていて、個人情報は入っていなかった（`logServerErrorDetail=false` が効いている）。
  - **`logstash` の形での確かめは、まだ入れていない（止めて人に報告した）**。理由：テストの途中でログの形を JSON に切りかえると、同じ JVM の後のテストにも JSON の形が残るおそれがある（Spring のテストの文脈を使い回すため）。
    また、JSON の形で日本語がそのまま出るか、`\uXXXX` に置きかわるかは未確認で、置きかわると日本語の値を探しても見つからず、テストが意味を持たない。
  - **追記（2026-12-21、スキル②のレビューの Important 2 を受けて、ユーザーの指示で足した）**：
    - 1回目：`LogPrivacyTest` を受け継いで `logging.structured.format.console=logstash` で流すクラスを作った。単独で流すと通ったが、全体の verify では形のテストが落ちた。
      原因（2回目のレビューで、Spring Boot 4.2.0 の中身を見て確かめた）：Logback は、JVM の中で最初に起動したテストの文脈の設定だけを使い、後から起動した文脈では設定し直さない。
      そのため、全体の verify では、受け継いだ5本も文の形で流れていて、JSON の形の確かめになっていなかった。このクラスは消した。
    - 2回目（今の形）：`{test}/logging/LogstashFormatTest.java` を作った。Spring のテストの文脈を使わず、Spring Boot の部品（`StructuredLogEncoder`、`logstash`）を直接動かして、
      ERROR のログが1行の JSON で、一番外側に `level`（`ERROR`）・`message`・`stack_trace` の項目を持つこと、日本語がそのまま出ることを確かめる（2本）。
    - red：一時的に形を `ecs` に変えると、2本とも落ちた。最初の書き方（文字の一部として探す）では `ecs` でも通ってしまったので、一番外側の項目として探す形に直してから確かめた。
    - JSON の形での個人情報の確かめは、自動のテストでは行わない。JSON は、文の形と同じ文とスタックトレースを項目に入れるだけなので、`LogPrivacyTest`（文の形）で確かめる。
      日本語が JSON でもそのまま出ることは、`LogstashFormatTest` と T009 で確かめた。本番の形のログを人の目で見るのは、T005 を `LOGGING_STRUCTURED_FORMAT_CONSOLE=logstash` で行う（quickstart.md A の2）。
    - 年収（4桁）は、時刻や PID の数字と偶然一致しうるので、値そのものではなく項目の名前（`annualIncome`・「年収」）を探す形に変えた（レビューの Minor 1）。
- [x] T003 [US1] T002 のテストが本当にログを見ていることを確かめる：一時的に `{main}` のどこか（例：申込の登録の処理）に、入力の氏名を INFO で出す行を足し、T002 のテストが落ちることを確かめてから、その行を消す（research R6 の1）。
  **完了の条件**：足した行でテストが落ちたこと（落ちた操作と形）と、行を消したあとに通ったことを、このタスクの下に書いた。`git diff {main}` が空である。
  **結果（2026-12-21）**：
  - `CardApplicationService.register` に、氏名（漢字）を INFO で出す一時的な行を足した。T002 の5本のうち、申込を登録する3本（1・3・4）が落ちた（文の形）。登録しない2本（2・5）は通った。
  - `git restore` でファイルを戻し、`git diff src/main` が空であることを確かめた。戻したあとの5本が通ることは、T002 の結果（行を足す前）と同じ。
- [x] T004 [US1] T002 で個人情報が出るところが見つかったときだけ、テストを先に書いてから（原則I、spec FR-003）、出ないように直す。見つからなければ、何もしない。
  **完了の条件**：見つかったもの・直したもの（ファイルと行）、または「見つからなかった」を、このタスクの下に書いた。直したときは T002 のテストが通る。
  **結果（2026-12-21）**：見つからなかった（文の形の `LogPrivacyTest`）。何も直していない。
- [x] T005 [US1] 人の目での確かめ（quickstart.md A の2）。AI は、手元でアプリを動かす手順と、行う操作・探す値の一覧を用意する。人が操作し、`logs/007-pii-check.log` を `grep` で探す。
  **完了の条件**：人が確かめ、行った操作・探した値・件数（0件であること。spec SC-005）を、このタスクの下に書いた。`logs/` のログはコミットしていない。
  **本番と同じ JSON の形のログで見る**（`LOGGING_STRUCTURED_FORMAT_CONSOLE=logstash` で起動する。quickstart.md A の2）。ログが1行1件の JSON になっていることも見る（2026-12-21 にユーザーが決定。T002 の「完了の条件の変更」）。
  **マージの前に行う。**
  **結果（2026-12-22 に人が確かめた）**：合格。本番の JSON の形のログで、入力した氏名を探して0件。
  ほかの値（電話番号・勤務先など）を探したかと、行った操作の一覧は、記録がない（未確認）。
  PR #83 は 2026-12-21 にマージしており、T005 はマージの後に行った。

**Checkpoint**: ここまでで、ログを AWS に送っても個人情報が出ないことを示せる。US2 はここが終わってから始める（spec US1「ほかのストーリーの前提」）。

---

## Phase 4: User Story 2 - デプロイしてもログが残り、AWS の画面で読める (Priority: P2)

**Goal**: 本番のアプリのログを、Docker の `awslogs` で CloudWatch Logs のロググループ `/card-payment-simulator/app` に送る設定を、`compose.prod.yaml` に入れる（research R2〜R5、contracts/prod-compose-app.md）。

**Independent Test**: 手元では、設定のテストと quickstart.md B で確かめる。EC2 では、人の AWS の設定のあとに quickstart.md C1〜C4 で確かめる（T017）。

- [x] T006 [US2] `{test}/ProdComposeLoggingTests.java` を新しく作る。今の `{test}/PostgresImageTests.java` と同じく、リポジトリの `compose.prod.yaml` と `.env.example` を読んで、contracts/prod-compose-app.md の約束を確かめる：
  - `app` の `logging.driver` が `awslogs`
  - `app` の `logging.options`：`awslogs-group` が `/card-payment-simulator/app`、`awslogs-region` が `${AWS_LOGS_REGION:?` で始まる（リージョンを直接書かない）、`mode` が `non-blocking`、`max-buffer-size` が `4m`、`awslogs-create-group` が**ない**
  - `db` に `logging` が**ない**（spec FR-005）
  - `app` の `environment` に `LOGGING_STRUCTURED_FORMAT_CONSOLE: logstash` と `SPRING_DATASOURCE_HIKARI_INITIALIZATIONFAILTIMEOUT: 60000`（または `"60000"`）がある
  - `.env.example` に `AWS_LOGS_REGION=` の行がある
  YAML を読む方法（テストで使えるライブラリがあるか）は、書く前に `pom.xml` と依存を見て決め、決めたことをこのタスクの下に書く。新しい依存を足す必要があるときは、止めて人に報告する。
  **完了の条件**：`compose.prod.yaml`・`.env.example` を変える前に流して、新しいテストが1件ずつ落ちることを確かめ、その結果をこのタスクの下に書いた。
  **結果（2026-12-21）**：
  - YAML は SnakeYAML で読む。Spring Boot を通して、すでに依存に入っていた（`dependency:tree` で `org.yaml:snakeyaml:2.7:compile`）。新しい依存は足していない。
  - テストは10本。変える前に流すと、9本がそれぞれ落ちた（設定がない・`.env.example` に行がない）。
  - 「DB のログは送らない」の1本は、今も `db` に logging がないので、最初から通った（守るためのテスト。red は見られない）。
- [x] T007 [US2] `compose.prod.yaml` の `app` に、contracts/prod-compose-app.md の `logging` と `environment` の2つを足す。`db` には何も足さない。足した設定の上に、理由（research R2〜R5 と ADR 0021 を指す）を短いコメントで書く。
  **完了の条件**：T006 のテストが通る。今の `compose.prod.yaml` のほかの設定（イメージのタグ、DB の設定、`depends_on`、`restart`）は変えていない。
  **結果（2026-12-21）**：compose の9本が通り、`.env.example` の1本だけが落ちた（T008 の分）。`docker compose -f compose.prod.yaml config` で、logging の設定が読めることを確かめた。ほかの設定は変えていない。
- [x] T008 [US2] `.env.example` に `AWS_LOGS_REGION` を足す。値は例の値だけにし、「ロググループのあるリージョン。本番では必須（ないと compose が止まる）。手順書 docs/log-monitoring-setup.md」の説明をコメントで書く。
  **完了の条件**：T006 の `.env.example` のテストが通る。実際のリージョン・アカウント ID を書いていない。
  **結果（2026-12-21）**：10本とも通った。値は空のままにし、例のリージョンはコメントにだけ書いた（今の `.env.example` の書き方に合わせた）。
- [x] T009 [US2] quickstart.md B の3つ（AWS に送れなくても起動する、DB より先に起動しても ERROR が出ない、同時に止めても ERROR が出ない）を手元で確かめる。AWS にはつながない。
  **完了の条件**：3つの結果（WARN・ERROR の件数を含む）を、このタスクの下に書いた。research R3・R5 と違う結果が出たら、止めて人に報告する。
  **結果（2026-12-21、作業環境の Docker 29.10.1）**：research R3・R5 と同じ結果だった。
  - AWS に送れなくても起動する：送り先を `http://127.0.0.1:9` にして `alpine` を起動した。`non-blocking`（`max-buffer-size=4m` つき）は起動した（終了コード 0）。比べるために `blocking` でも流すと、起動しなかった（終了コード 125、EC2 の権限を取れない）。
    なお、`max-buffer-size` は `non-blocking` のときしか付けられない（`blocking` と組み合わせると Docker が弾く）。
  - DB より先に起動しても ERROR が出ない：jar を `logstash` の形と DB を待つ設定（60000）で起動し、12秒後に DB を起動した。アプリは DB を待って起動した（約15秒）。WARN 0件・ERROR 0件。ログはすべて1行1件の JSON だった。
    1回目は、空の DB に最初の担当者の値を渡さなかったため、担当者の設定の誤りでアプリが止まった（確かめ方の誤り。DB を待つところは動いていた）。架空の担当者の値を渡してやり直した。
  - 同時に止めても ERROR が出ない：アプリへの SIGTERM と DB の停止を同時に行った。WARN 0件・ERROR 0件。
  - ついでに確かめたこと：`logstash` の形でも、日本語はそのまま出る（`\uXXXX` に置きかわらない）。最初の担当者の名前（架空）はログに出なかった。

**Checkpoint**: ここまでで、リポジトリの側の変更は終わる。ただし、人の AWS の設定（T015）の前にマージ・デプロイしてはならない（research R8 の1〜3）。

---

## Phase 5: User Story 3 - ログに ERROR が出たら、メールで知らせが届く (Priority: P3)

**Goal**: 人が AWS の設定を行えるように、手順書と ADR 0021 を書く（spec FR-013・FR-014、research R7〜R9、contracts/error-alert.md）。

**Independent Test**: 手順書だけを読んで、AWS の設定を最初から最後まで行える（spec SC-007）。EC2 では quickstart.md C5〜C8 で確かめる（T017）。

- [x] T010 [US3] `docs/log-monitoring-setup.md` を新しく作る（spec FR-013・FR-014・FR-015、research R8・R9）。少なくとも次を書く：
  - 設定の順番：マージの前（1 ロググループ `/card-payment-simulator/app`・保存期間30日、2 IAM のインラインポリシー `logs:CreateLogStream`・`logs:PutLogEvents` を `arn:aws:logs:<REGION>:<ACCOUNT_ID>:log-group:/card-payment-simulator/app:*` にだけ、3 EC2 の `.env` に `AWS_LOGS_REGION`）と、デプロイの後（4 SNS のトピックとメールの宛先・確認のリンク、5 メトリクスフィルター・アラーム）
  - 5 の値は data-model.md と contracts/error-alert.md のとおり：パターン `{ $.level = "ERROR" }`、名前空間 `CardPaymentSimulator`、メトリクス名 `AppErrorCount`、値 `1`、既定値は空、統計は合計・期間5分・1以上・1回中1回、欠落データは「良好（notBreaching）」、ALARM のときだけ SNS に送る、アラームの説明に見るロググループの名前を書く
  - AWS の設定のあとに、アプリのコンテナを作り直すこと（`docker compose -f compose.prod.yaml up -d --force-recreate app`。research R3）
  - それぞれの設定で、AWS の画面のどこで何を入れるか
  - 確かめ方（quickstart.md C1〜C10 を指す）と、C5 で ERROR を1件出す方法。方法は、アプリに ERROR を出すための API や画面を足さずにできるものから選ぶ（範囲外。原則VIII）。選んだ方法と理由を手順書に書く
  - やめるときの手順：5 → 4 → 3 → 2 → 1 の逆の順で外し、`compose.prod.yaml` の logging を戻してデプロイする。外したあと、ロググループ・アラーム・カスタムメトリクス・SNS のトピックが残っていないことを画面で見る（research R8）
  - 料金の見積もり：research R9 の表。確かめていない金額は「未確認」と書く（spec FR-014）
  **完了の条件**：上の項目がすべて入っている。本番の環境に固有の値（リージョン・アカウント ID・メールアドレス・ARN）を書いていない（`git grep` で `@`・12桁の数字・`arn:aws` を探して、置きかえる値だけであることを確かめた）。
  **結果（2026-12-21）**：
  - `docs/log-monitoring-setup.md` を作った。順番（マージの前・後）、1〜5 の設定の値、コンテナの作り直し、確かめ方、やめるとき、料金の見積もりを書いた。
  - C5 の ERROR の出し方は、AWS の CLI で確かめ用のストリームに ERROR の形のログを1件書く方法にした（アプリに手を入れずに、数える → アラーム → メールを確かめられる）。送るところは C1 で確かめる。コマンドの JSON が正しく読めることは手元で確かめた。
  - AWS の画面のメニューの名前は、画面を見て確かめていない（未確認と手順書に書いた）。
  - 新しいファイルは git の管理前なので、`git grep` ではなく `grep` で探した。見つかったのは IAM のポリシーの例の `arn:aws:logs:<REGION>:<ACCOUNT_ID>:…` だけで、置きかえる値だった。
- [x] T011 [P] [US3] `docs/adr/0021-ログと監視.md` を新しく作り（状態は Accepted、2026-12-21 に人が決定）、`docs/adr/README.md` の一覧に足す。今の ADR（0009・0015 など）の形（状態・背景・決定・検討した他の案・結果）に合わせる。少なくとも次を書く：
  - 決定：アプリのログを Docker の `awslogs`（`non-blocking`）で CloudWatch Logs に送り、30日残す（research R2・R3）。本番だけログを JSON（`logstash`）にする（R4）。本番だけ起動のときに DB を最大60秒待つ（R5）。ERROR をメトリクスフィルターで数え、アラームと SNS でメールを送る。欠落データは良好として扱う（R7）。DB のログは送らない（spec FR-005）
  - 検討した他の案：research R2・R4・R5・R7 の「ほかの案」
  - 悪い影響（弱点）として、次を書く：「ログが来ないときは良好として扱うので、アプリが落ちてログが出なくなったときは知らせが来ない。気づくには、外から動いているかを見に行く仕組み（今回は入れない）が必要」（plan「人が決めたこと」3）
  **完了の条件**：上の3つが入っていて、一覧からリンクで辿れる。
  **結果（2026-12-21）**：決定・検討した他の案・悪い影響（指定の弱点の文を含む）を書き、`docs/adr/README.md` の一覧に足した。
- [x] T012 [P] [US3] `README.md` の「ドキュメント」に、`docs/log-monitoring-setup.md` へのリンクを1行足す。
  **完了の条件**：リンク先があり、ほかの行は変えていない。
  **結果（2026-12-21）**：1行足した。ほかの行は変えていない。

**Checkpoint**: ここまでで、リポジトリの変更はすべて終わる。

---

## Phase 6: 仕上げ（verify・PR の前の確認・人の AWS の設定・EC2 での確かめ）

- [x] T013 動かしているアプリを止めて、`./mvnw verify` を流す（場所：リポジトリの根）。
  **完了の条件**：verify が通った（テスト・カバレッジ行と分岐90%以上・フォーマット・ESLint・Error Prone）。テストの JVM が止まったときは、CLAUDE.md の手順で証拠を残して報告する。
  **結果（2026-12-21）**：T009 で動かしたアプリと DB を止めたことを確かめてから流した。`./mvnw verify` が通った（66秒）。バックエンド 1355件（失敗0・飛ばし1）、フロント 474件。カバレッジの決まりも満たした。テストの JVM は止まらなかった。
- [x] T014 スキル②（pre-pr-check）を流す。金額の計算に関わるファイルは変えていない見込みだが、スキル②の決まりに従う。
  **完了の条件**：スキル②の結果の一覧ができ、問題があれば直したか、直さない理由を人が決めた。PR の作成と push は、人の指示を待つ。
  **結果（2026-12-21、1回目）**：
  - 1〜3 は通過。verify はバックエンド 1355件・フロント 474件、失敗0。カバレッジはバックエンド・フロントとも行・分岐 100%。grep・Semgrep とも0件。金額の計算に関わるファイルの変更はなく、スキル①は使っていない。
  - 4 の analyze は、CRITICAL 0・HIGH 0・MEDIUM 2（T002 の `logstash` の形、T005 の前に US2 に進んだこと）・LOW 1（手順書の画面の名前が未確認）。
  - 5 のコードレビューは、Critical 0・Important 2・Minor 5。
    - Important 1：手順書の「コンテナを作り直す」で、イメージのタグを取るコマンドが、`IMAGE_TAG` がないと compose が止まるため動かない（レビュー役の推測。実行はしていない）。
    - Important 2：本番の形（`logstash`）でのログを、テストで確かめていない。形が効かないと ERROR を数えられず、知らせが来ない。
      なお、`LOGGING_STRUCTURED_FORMAT_CONSOLE=logstash` で jar を起動するとログが1行1件の JSON になり、ERROR が `"level":"ERROR"` で出ることは、T009 の1回目（担当者の設定の誤りで止まったとき）で見ている。テストでは守っていない。
    - Minor：年収・生年月日の値が短く偶然の一致で落ちうる、手順書の CLI に `--region` がない、T015 の「デプロイの前」と手順書の「マージの前」の言葉の違い、CI の `docker compose logs` が dual logging に頼ること、テストが相対パスで読むこと。
  **2回目（2026-12-21、ユーザーの指示で Important 2件と Minor 5件を直してから）**：
  - 直している途中で、JSON の形のテストの1回目の作りが、全体の verify で落ちた（T002 の結果）。作り直して、全体の verify が通った（バックエンド 1357件・フロント 474件、失敗0、カバレッジは行・分岐とも 100%）。
  - 1〜4 は通過（analyze は CRITICAL 0・HIGH 0・MEDIUM 2・LOW 2）。5 のコードレビューは Critical 0・Important 0・Minor 4。
  - Minor 4件への判断（ユーザーが決定）：T002 の理由の書き足しと、research R6 を ADR に合わせることは直した。入れ子の項目の判定と、テストが OS の環境変数を読むことは、そのままにした。
- [x] T015 **人の作業（必ずマージの前に行う）**：PR をマージする前に、手順書の「マージの前」の設定（1 ロググループ、2 IAM、3 EC2 の `.env`）を行う（research R8）。AI は手順書を示すだけで、AWS には触れない。
  **完了の条件**：人が3つを終えたことを、このタスクの下に書いた（値そのものは書かない）。T015 が終わるまで、PR をマージしない。
  忘れてマージした場合は、デプロイが失敗する（前のアプリは動き続ける。spec Edge Cases）。そのときは T015 を行ってから、deploy のジョブを流し直す。
  **結果**：人が3つ（ロググループ、IAM、EC2 の `.env`）を終えた。行った日時は記録がない（未確認）。
- [x] T016 **人の作業**：PR をマージしてデプロイしたあと、手順書の「マージの後」の設定（4 SNS、5 メトリクスフィルター・アラーム）を行い、アプリのコンテナを作り直す。
  **完了の条件**：人が終えたことと、メールの宛先の確認のリンクを押したことを、このタスクの下に書いた。
  T015 と T016 のあいだに、手順書にないことを調べたか（調べたときは何を）を書いた（spec SC-007）。調べたことがあれば、手順書に足す。
  **結果**：人が終えた。宛先の確認のリンクを押したことは、T017 の C5 で知らせのメールが届いたことで確かめた（押していないと届かない）。
  **手順書だけでは足りなかったこと**（T015〜T017 で調べた。2026-12-22 に手順書・quickstart.md を直した）：
  1. アラーム：アラームの作成の画面でメトリクスを選ぶとき、メトリクスフィルターで作ったメトリクス（`CardPaymentSimulator` / `AppErrorCount`）が出てこなかった。ロググループの「メトリクスフィルター」のタブから作った。手順書の 5 を、その手順に直した。
  2. EC2 の `compose.prod.yaml` の置き場所が、手順書に書いていなかった。`sudo docker compose ls` で調べられることを、手順書の「アプリのコンテナを作り直す」に足した。
  3. C9 の `docker compose -f compose.prod.yaml logs --tail 5 app` は、`IMAGE_TAG` がないため動かなかった。人が見るときは `sudo docker ps` と `sudo docker logs --tail 5 <コンテナの名前>` にし、compose の形は CI の deploy のジョブが使うものだと書き分けた（quickstart.md C9、手順書の 6）。
  4. C1 の期待「操作のログが見える」は、実際と違った。アプリはふつうの操作ではログを書かない。「アプリのログ（起動のログなど）が見える」に直した（quickstart.md C1、spec の US2 の受け入れの条件 1）。

  手順書にないことを調べる必要があったので、spec SC-007（手順書だけを読んで、AWS の設定を最初から最後まで行える）は、この設定では満たせなかった。足りなかったところは、上のとおり手順書に足した。
- [x] T017 **人の作業**：quickstart.md C1〜C10 を確かめる（C1・C3 は spec FR-007 の時刻と文字での絞り込みを含む）。C8（止めている間メールが来ない）はふだんの夜の停止で、C10（料金）は1か月後の請求で確かめる。
  **完了の条件**：C1〜C9 の結果（C3・C5 の時間、C4 の時刻の表示、C7 の ERROR の件数、C9 の Docker の版を含む）を、このタスクの下に書いた。C10 は確かめる日を書いた。
  期待と違う結果（例：起動のときに ERROR が出る、メールが10分を超える）が出たら、spec・research を直すかを人が決める。
  **結果（人が確かめた。確かめた日は「日付」の列に書いた。日付の記録がある行は 2026-12-22〜12-23）**：
  | # | 日付 | 結果 | 記録 |
  |---|---|---|---|
  | C1 | 日付の記録なし | 合格 | 期待を「アプリのログ（起動のログなど）が見える」に直したうえで（T016 の4） |
  | C2 | 2026-12-22 | 合格 | デプロイの前と後のログストリームの両方が読めた。新しいほうの起動のログに ERROR はなかった |
  | C3 | 2026-12-23（測り直し） | 合格 | 画面を開いてから ERROR を見つけるまで 30秒（3分以内）。測り直しでは、直近1時間ではなく、前の日の点検用の ERROR を、Logs Insights で期間を指定して探した。はじめの確かめ（日付の記録なし）では、時間を記録していなかった |
  | C4 | 日付の記録なし | 合格 | 画面で日本時間で読めた |
  | C5 | 2026-12-22 | 合格 | 書いた時刻 2026-12-22 02:48:20 UTC、メールの届いた時刻 02:49:33 UTC（約1分13秒。10分以内）。メールにログの文と個人情報はなかった |
  | C6 | 日付の記録なし | 合格 | 続けて3件で、メールは1通 |
  | C7 | 2026-12-23（測り直し） | 合格 | 2026-12-23 の 11:38（日本時間）の起動から10分間で、ログは 18 件、ERROR は 0 件。メールは0通。はじめの確かめ（日付の記録なし）では、件数を記録していなかった |
  | C8 | 2026-12-22 の夜〜12-23 の朝 | 合格 | EC2 を止めている間のメールは0通 |
  | C9 | 日付の記録なし | 合格 | Docker の版は 25.0.18。この版で確かめたのは「ログが AWS に届く」と「EC2 の中でも `sudo docker logs` で読める」の2つ（T016 の3）。「AWS に送れなくてもアプリが起動する」は手元だけで確かめていて（research R3）、EC2 の版では未確認 |
  | C10 | 2027年2月上旬の予定 | 確かめる日を決めた | 1月分の請求が出たあとに、CloudWatch と SNS の額を見る。確かめる日と見る場所は `docs/sprint-plan.md` のバックログに書いた |

---

## Dependencies & Execution Order

### フェーズの依存

- **Phase 1**：すぐに始められる。
- **Phase 3（US1）**：Phase 1 のあと。**US2・US3 の前提**（spec US1「ほかのストーリーの前提」）。
- **Phase 4（US2）**：Phase 3 のあと。
- **Phase 5（US3）**：手順書（T010）は Phase 4 の設定の値（T007）を使うので、T007 のあと。ADR（T011）と README（T012）は T010 と並行できる。
- **Phase 6**：Phase 3〜5 のあと。T015（人）は T014 のあと、マージの前。T016・T017（人）はマージのあと。

### タスクの依存

- T002 → T003 → T004 → T005
- T006 → T007 → T008 → T009（T007 と T008 は別のファイルだが、T006 のテストを1つずつ green にするため順番に行う）
- T007 → T010（手順書は compose の設定の値を写す）
- T010・T011・T012 → T013 → T014 → T015 → （マージ・デプロイ。T015 が終わるまでマージしない）→ T016 → T017

### 並行の例

```text
# Phase 5 で、手順書と並行して進められるもの
T011 docs/adr/0021-ログと監視.md と docs/adr/README.md
T012 README.md
```

---

## Implementation Strategy

### MVP（US1 だけ）

1. Phase 1 → Phase 3（US1）。
2. **止めて確かめる**：ログに個人情報が出ないことが、テストと人の目で示せた。ここまでは AWS に何も送らないので、ここでやめても本番に影響はない。

### 少しずつ届ける

1. US1 → US2：リポジトリの設定だけ先に作る。マージは、人の「マージの前」の設定（T015）のあと。
2. US3：手順書と ADR。マージ・デプロイのあとに、人が残りの設定を行い、EC2 で確かめる。
3. US2 と US3 のリポジトリの変更は、1つの PR にまとめる（マージの前の設定が US2 と US3 で共通のため）。

---

## Notes

- この tasks.md の「結果」は、constitution「検証は人が行う」の記録の場所である（spec FR-002）。
- AWS の設定・EC2 の操作・マージは、AI は行わない。
