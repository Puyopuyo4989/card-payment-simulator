---
description: "カードの申込管理のタスク一覧"
---

# タスク：カードの申込管理

**Input**: `specs/003-card-application/` の設計文書

**Prerequisites**: [plan.md](plan.md)、[spec.md](spec.md)、[research.md](research.md)、[data-model.md](data-model.md)、[contracts/card-application-api.md](contracts/card-application-api.md)、[quickstart.md](quickstart.md)

**Tests**: constitution 原則I（TDD必須）により、すべての本番コードの前に、失敗するテストを書く。
テストのタスクは、対応する実装のタスクより前に置いている。テストを書いたら、**実装の前に失敗すること（red）を確かめる**。
型（Java の record・enum、TypeScript の型）・SQL（Flyway のマイグレーション）・設定（`application.properties`）も本番のものなので、
それを使うテストを先に書き、コンパイルの失敗やテストの失敗を red とする。
進め方は Superpowers の test-driven-development に従う（[ADR 0007](../../docs/adr/0007-ツールの使い分け.md)）。

**Organization**: 3つのまとまりに分け、それぞれの中を spec のユーザーストーリーごとのフェーズに分ける（sprint-plan の Day7 の午前・午後）。

| まとまり | フェーズ | 内容 |
|---|---|---|
| **A. バックエンド・DB**（Day7 午前） | Phase 1〜4 | DB と共通の部品 → US1〜US3 のドメイン・入力チェック・リポジトリ・API |
| **B. 画面**（Day7 午後） | Phase 5〜8 | タブとフロントの部品 → US1〜US3 の画面 |
| **C. Should**（Must がすべて終わってから） | Phase 9 | US4 キーワード検索とページ分け。**遅れたら、このフェーズごと外す** |
| 仕上げ | Phase 10 | 確認と PR |
| **D. ペアレビューの指摘**（2026-11-30。ブランチ `feature/review-feedback`） | Phase 11 | FR-023〜FR-026。画面だけを直す（API・DB は変えない） |
| **E. 承認・否決のあとの差し戻し**（2026-12-01。ブランチ `feature/decision-correction`） | Phase 12 | FR-027〜FR-032。DB（V3）・ドメイン・API（`POST …/corrections`）・画面。[ADR 0013](../../docs/adr/0013-承認・否決のあとの差し戻し.md) |

A が終われば、API だけで受け入れシナリオを確かめられる（`docs/sprint-plan.md`「遅れたときに削る順番」の2：画面を簡単にしても API は残る）。

## 書き方：`[ID] [P?] [Story] 内容`

- **[P]**：並行して進められる（別のファイルで、終わっていないタスクに依存しない）
- **[Story]**：どのユーザーストーリーのタスクか（US1〜US4）
- 内容には、正確なファイルのパスを書く

## パスの決まり（案A。[plan.md](plan.md)）

- `{main}` ＝ `src/main/java/com/example/cardpayment`、`{test}` ＝ `src/test/java/com/example/cardpayment`
- `{ca}` ＝ `cardapplication`（例：`{main}/{ca}/domain/` ＝ `src/main/java/com/example/cardpayment/cardapplication/domain/`）
- `{fe}` ＝ `frontend/src/features/application`。フロントのテストは対象のファイルの隣に `*.test.ts(x)` で置く

## 全タスクで守ること

- **個人情報はダミーだけ**（原則IV）。テスト・画面の例は research.md R11 の値だけを使う：氏名「テスト 太郎」／「テスト　タロウ」（カナの姓と名の間は**全角**スペース）・「見本 花子」／「ミホン　ハナコ」、
  勤務先「テスト株式会社」「見本商事」、電話番号 `0000000000`・`00000000000`、担当者名「テスト 担当A」「テスト 担当B」、否決の理由「テスト用の否決理由」。
- **カード番号は作らない**（FR-021）。入力欄・API の項目・DB の列のどこにも置かない。
- **個人情報をログ・例外に出さない**（research.md R11-1 の7つの決まり）：ログを書く処理を作らない、例外のメッセージに入力の値を入れない、
  エラーの本文は contracts の決まった文だけ、個人情報を持つ record は `toString` を上書きする、`console.log` を使わない。
- **「今」は `Clock` から取る**。本番のコードで `LocalDate.now()`・`LocalDateTime.now()`・`ZoneId.systemDefault()`・`TimeZone.getDefault()`・引数なしの `Instant.now()` を使わない。
  申込日は `BusinessTime.today(clock)`（＝ `LocalDate.ofInstant(clock.instant(), BusinessTime.JAPAN)`）。保存する時刻はマイクロ秒に切り捨てる（research.md R10）。
- **年収は `BigDecimal`**（万円、小数なし）。`double`・`float`・`int` にしない（原則III、R5）。比べるときは `compareTo`。
- **DB を使うテストのクラス**は、`@BeforeEach` で `CardApplicationTables.clear(jdbcClient)` を呼ぶ。テストを `@Transactional` にしない（R6）。
  テストは並列にしない（R6 で確かめた設定のまま。並列を有効にしない）。
- **`V1__init.sql` は変えない**。DB の変更は `V2__card_application.sql` だけ（ADR 0011）。V2 を一度コミット・デプロイしたら書き換えず、直すときは V3 を足す。
  （Phase 12 では、差し戻しの理由の列を `V3__status_history_correction_reason.sql` で足す。V1・V2 は変えない）
- **エラーのメッセージは contracts の「メッセージの一覧」の文を、一字一句そのまま使う**。テストの期待値も contracts から写す。
- MVP の範囲外（認証・自動審査・外部連携・通知・申込の削除・内容の変更・並べ替え・CSV・カード番号の発行・ルーター・JPA・新しい依存ライブラリ）は作らない（原則VIII）。
- **Should（Phase 9）は、Phase 1〜8 がすべて終わるまで始めない**。Must のコードに、Should のための引数や分岐を先に入れない（一覧の `{ "items": [...] }` の形だけは Must で作る。R8）。

---

# A. バックエンド・DB（Day7 午前）

## Phase 1: Foundational（DB と共通の部品）

**Purpose**: どのストーリーにも要る、表・テストの片付け・時刻・DB のエラーの扱い・状態の値。**ここが終わるまで、ストーリーは始めない。**

- [x] T001 テストの片付けの部品を作る：`{test}/{ca}/CardApplicationTables.java`（`public static void clear(JdbcClient jdbcClient)` が `TRUNCATE card_application_status_history, card_application RESTART IDENTITY` を実行する。`flyway_schema_history` は消さない。research.md R6）。テストのコードなので、T002 と一緒に書いてよい
- [x] T002 マイグレーションのテストを書く：`{test}/{ca}/repository/SchemaMigrationTest.java`（`@SpringBootTest` ＋ `@Import(TestcontainersConfiguration.class)`、`@BeforeEach` で `CardApplicationTables.clear`）。`JdbcClient` で SQL を直接実行して確かめる：(1) `flyway_schema_history` に version `2`・`success = true` の行がある、(2) 申込の表に必要な列だけを指定して `INSERT … RETURNING application_number` すると `A00000001`、続けて `A00000002`（`RESTART IDENTITY` で連番が1に戻ることも、2つ目のテストで `A00000001` から始まることで確かめる）、(3) 次の `INSERT` が制約で失敗する（`DataIntegrityViolationException`）：`annual_income` が `10000`・`-1`、`status` が `'UNKNOWN'`、`phone_number` が `'03-0000-0000'`・`'1000000000'`、`name_kanji` が51文字、履歴の `to_status = 'REJECTED'` で `rejection_reason` が NULL、`to_status = 'UNDER_REVIEW'` で `rejection_reason` がある、履歴の `application_number` が申込の表にない、(4) `name_kanji` が50文字（「𠮷」のような4バイトの文字を含む）は入る。red（V2 がないので失敗する）を確かめる
- [x] T003 `src/main/resources/db/migration/V2__card_application.sql` を作る。data-model.md 1 のとおり：連番 `card_application_number_seq`、表 `card_application`（`application_number varchar(9)` 主キー・既定値 `'A' || lpad(nextval('card_application_number_seq')::text, 8, '0')`、`name_kanji varchar(50) NOT NULL`、`name_kana varchar(50) NOT NULL`、`birth_date date NOT NULL`、`annual_income numeric(4, 0) NOT NULL CHECK (annual_income BETWEEN 0 AND 9999)`、`employer_name varchar(100) NOT NULL`、`phone_number varchar(11) NOT NULL CHECK (phone_number ~ '^0[0-9]{9,10}$')`、`status varchar(20) NOT NULL CHECK (status IN ('APPLIED', 'UNDER_REVIEW', 'APPROVED', 'REJECTED'))`、`applied_at timestamptz NOT NULL`、`updated_at timestamptz NOT NULL`、`version integer NOT NULL DEFAULT 0`）、`ALTER SEQUENCE card_application_number_seq OWNED BY card_application.application_number`、表 `card_application_status_history`（`id bigint GENERATED ALWAYS AS IDENTITY` 主キー、`application_number varchar(9) NOT NULL REFERENCES card_application`、`changed_at timestamptz NOT NULL`、`from_status`・`to_status varchar(20) NOT NULL` と状態の4つの値の `CHECK`、`staff_name varchar(50) NOT NULL`、`rejection_reason varchar(500)`、`CHECK ((to_status = 'REJECTED') = (rejection_reason IS NOT NULL))`）、索引 `card_application_status_history(application_number)`。各文に日本語のコメントを付ける。`V1__init.sql` は変えない。T002 が green になる
- [x] T004 [P] 時刻のテストを書く：`{test}/common/time/BusinessTimeTest.java` と `{test}/common/config/ClockConfigTest.java`（どちらも Spring を起動しない）。(1) `BusinessTime.JAPAN` が `ZoneId.of("Asia/Tokyo")`、(2) `new ClockConfig().clock().getZone()` が `Asia/Tokyo`、(3) `BusinessTime.today(Clock.fixed(instant, ZoneOffset.UTC))` が research.md R10 の表のとおり：`2026-11-24T14:59:59Z` → `2026-11-24`、`2026-11-24T15:00:00Z` → `2026-11-25`、`2026-11-24T23:59:59Z` → `2026-11-25`、`2026-11-25T00:00:00Z` → `2026-11-25`、(4) `BusinessTime.now(clock)` がマイクロ秒に切り捨てた `Instant` を返す（`…T01:30:00.123456789Z` → `…T01:30:00.123456Z`）、(5) JVM の既定のタイムゾーンを一時的に `UTC` にして（テストの最後に元に戻す）も (3) が同じ結果になる。red を確かめる
- [x] T005 `{main}/common/time/BusinessTime.java`（`public static final ZoneId JAPAN = ZoneId.of("Asia/Tokyo")`、`static LocalDate today(Clock clock)` ＝ `LocalDate.ofInstant(clock.instant(), JAPAN)`、`static Instant now(Clock clock)` ＝ `clock.instant().truncatedTo(ChronoUnit.MICROS)`。インスタンスを作らせない）と `{main}/common/config/ClockConfig.java`（`@Configuration`、`@Bean Clock clock()` ＝ `Clock.system(BusinessTime.JAPAN)`）を作る。T004 が green になる
- [x] T006 [P] テスト用の時計を作る：`{test}/common/config/MutableTestClock.java`（`Clock` を継承し、`set(Instant)`・`advance(Duration)` で時刻を変えられる。タイムゾーンは `ZoneOffset.UTC` にし、本番のコードが `Clock` のタイムゾーンに頼っていないことも一緒に確かめる）と `{test}/common/config/TestClockConfiguration.java`（`@TestConfiguration`、`@Bean @Primary MutableTestClock`。最初の時刻は `2026-11-25T01:30:00Z`）。API のテストは `@Import({TestcontainersConfiguration.class, TestClockConfiguration.class})` で使う
- [x] T007 [P] DB のエラーに行の中身が入らないことのテストを書く：`{test}/{ca}/repository/DatabaseErrorDetailTest.java`（`@SpringBootTest` ＋ Testcontainers、`@BeforeEach` で片付け）。`JdbcClient` で、`name_kanji` が「テスト 漏えい確認」で `annual_income` が `10000`（制約の違反）の行を `INSERT` し、出た例外とその原因（`getCause()` をたどったすべて）の `getMessage()` に「テスト 漏えい確認」が含まれないことを確かめる（research.md R11-1 の5）。今は PostgreSQL の `Failing row contains (…)` が入るので、red になることを確かめる
  - 2026-11-25：年収 `10000` では red にならなかった。`numeric(4, 0)` の桁あふれ（`numeric field overflow`）で CHECK より前に止まり、そのエラーには行の中身が入らないため。CHECK の違反になる年収 `-1` に変え、メッセージに `Failing row contains (A00000001, テスト 漏えい確認, …)` が入って red になることを確かめた
- [x] T008 `src/main/resources/application.properties` に `spring.datasource.hikari.data-source-properties.logServerErrorDetail=false` を足す（理由のコメント：制約の違反のとき、行の中身＝個人情報が例外のメッセージに入らないようにする。research.md R11-1）。T007 が green になる。green にならないとき（テストの DB に設定が効かないなど）は、別の書き方で回避せず、作業を止めて人に報告する
- [x] T009 [P] 状態の値のテストを書く：`{test}/{ca}/domain/ApplicationStatusTest.java`。`ApplicationStatus` に `APPLIED`・`UNDER_REVIEW`・`APPROVED`・`REJECTED` の4つがあり、`ApplicationStatus.parse(String)` が4つの値の文字列を enum に変え、それ以外（`""`・`"applied"`・`"UNKNOWN"`・`null`）は `Optional.empty()` を返す。次に進める状態は US3（T028・T035）で足す
- [x] T010 `{main}/{ca}/domain/ApplicationStatus.java` を作る（4つの値と `parse`）。T009 が green になる

**Checkpoint**: `./mvnw verify` が通る（既存の分割払い・リボ払いのテストも通る）。Flyway が V2 を当て、テストの DB の片付けと時計が使える。

---

## Phase 2: User Story 1 - 申込を登録する（バックエンド）(Priority: P1) 🎯 MVP

**Goal**: 6項目を API に送ると、申込番号が割り当てられ、状態「申込」で保存される。誤りがあれば、すべての項目のエラーが返り、何も保存されない。

**Independent Test**: `POST /api/card-applications` に contracts 1 の例を送る → 201・`Location: /api/card-applications/A00000001`・`status` `APPLIED`。DB を読み直しても同じ内容（US1-1・US1-2）。誤りのある入力 → 400・誤った項目すべての `errors`・件数が増えない（US1-3）。

### Tests for User Story 1（先に書き、red を確かめる）

- [x] T011 [P] [US1] 登録の入力チェックのテストを書く：`{test}/{ca}/web/CardApplicationInputValidatorTest.java`（Spring を起動しない。`Clock.fixed(Instant.parse("2026-11-25T03:00:00Z"), ZoneOffset.UTC)`、申込日は 2026-11-25）。メッセージは contracts 1「メッセージの一覧（登録）」の文をそのまま期待値にする。(1) 正しい6項目 → `NewCardApplication`（前後の空白・全角スペースを取り除いた値、`annualIncome` は `compareTo` で `450` と等しい `BigDecimal`、`birthDate` は `LocalDate`）。(2) `nameKanji`：未入力・`"　"`（全角スペースだけ）→ 未入力、50文字は通る・51文字は「50文字以内」、「𠮷」を含む50文字は通る（コードポイントで数える）。(3) `nameKana`：「テスト　タロウ」「ヴァーチャル」は通る、「テスト タロウ」（半角スペース）・「てすと」・「ﾃｽﾄ」・「テスト・タロウ」は形式の誤り、51文字は長さの誤り。(4) `birthDate`：未入力、`"2026-02-30"`・`"1990/04/01"`・`"19900401"` は形式の誤り、`"2026-11-26"` は「未来の日付」、`"2008-11-25"` は通る・`"2008-11-26"` は年齢の誤り、`"1925-11-26"` は通る・`"1925-11-25"` は年齢の誤り、`"1926-11-25"` は通る（data-model.md 2）。(5) `annualIncome`：`"0"`・`"9999"`・`"0450"` は通る、`"10000"` は範囲の誤り、`"1.5"`・`"-1"`・`"１００"`・`"1,000"`・`"abc"` は形式の誤り、半角数字21文字は範囲の誤り。(6) `employerName`：100文字は通る・101文字は長さの誤り。(7) `phoneNumber`：`"0000000000"`・`"00000000000"` は通る、9桁・12桁・`"1000000000"`・`"03-0000-0000"`・`"０００００００００００"` は形式の誤り。(8) 6項目すべてが誤り → `errors` が6件で、`nameKanji`→`nameKana`→`birthDate`→`annualIncome`→`employerName`→`phoneNumber` の順。(9) 例外のメッセージ（`getMessage()`）と `errors[].message` に、入力した値が含まれない
- [x] T012 [P] [US1] 申込日がずれないことのテストを書く：`{test}/{ca}/web/CardApplicationInputValidatorTimeZoneTest.java`。research.md R10 の表の4行を `@ParameterizedTest` にする：`Clock.fixed(…, ZoneOffset.UTC)` を `2026-11-24T14:59:59Z`・`2026-11-24T15:00:00Z`・`2026-11-24T23:59:59Z`・`2026-11-25T00:00:00Z` にして、生年月日 `2008-11-25` が「エラー・通る・通る・通る」、`1925-11-25` が「通る・エラー・エラー・エラー」になる（日本時間の 0:00〜8:59 は UTC では前の日なので、UTC の日付で判定していれば2・3行目が逆になる）
- [x] T013 [P] [US1] 個人情報を出さない `toString` のテストを書く：`{test}/{ca}/PersonalDataToStringTest.java`。`NewCardApplication`・`CardApplication`・`CardApplicationRequest` の `toString()` に、入れた氏名（漢字・カナ）・生年月日・年収・勤務先名・電話番号の文字列がどれも含まれず、`CardApplication` は申込番号を含む。`StatusHistoryEntry` の `toString()` に担当者名・否決の理由が含まれない（research.md R11-1 の4）。`StatusChangeRequest` は US3 の T030 で確かめる
- [x] T014 [US1] 登録のリポジトリのテストを書く：`{test}/{ca}/repository/CardApplicationRepositoryTest.java`（`@SpringBootTest` ＋ Testcontainers、`@BeforeEach` で片付け）。`insert(NewCardApplication, Instant now)` が `A00000001`、次が `A00000002` を返す。`findByNumber("A00000001")` が、入れた6項目・`status` `APPLIED`・`appliedAt` と `updatedAt` が `now`（マイクロ秒に切り捨て済みの値）・`version` 0 の `CardApplication` を返す（年収は `compareTo`、日時は `Instant` で比べる）。ない番号・`"abc"` は `Optional.empty()`。同じ内容を2回入れると、別の番号の2件になる（spec のエッジケース）
- [x] T015 [US1] 登録の API のテストを書く：`{test}/{ca}/web/CardApplicationApiTest.java`（`@SpringBootTest` ＋ `@AutoConfigureMockMvc` ＋ `@Import({TestcontainersConfiguration.class, TestClockConfiguration.class})`、`MockMvcTester`、`@BeforeEach` で片付けと時計を `2026-11-25T01:30:00Z` に戻す）。contracts 1 と照らし合わせる：(1) 例のリクエスト → 201・`Location: /api/card-applications/A00000001`・`Content-Type: application/json`・`applicationNumber` `A00000001`・6項目・`status` `APPLIED`・`version` 0・`history` が空・`appliedAt` と `updatedAt` が `"2026-11-25T01:30:00Z"`。(2) **本文の文字列**に `"annualIncome":450` が含まれ、`450.0`・`4.5E+2` が含まれない。(3) 項目に JSON の数値（`"annualIncome": 450`）が来ても 201。(4) 未入力・範囲外を混ぜた入力 → 400・`application/problem+json`・`title` `入力に誤りがあります`・`errors` の項目と順番が contracts のとおり・`errors[].message` に入力の値が含まれない、そのあと `SELECT count(*) FROM card_application` が 0（US1-3、SC-003）。(5) 本文が JSON として読めない → 400・`title` `リクエストの形式が正しくありません`・`errors` なし。(6) 登録したあと `CardApplicationRepository` で読み直すと同じ内容（US1-2。再起動しても残ることは quickstart で人が確かめる）

### Implementation for User Story 1

- [x] T016 [US1] T011・T013・T014 がコンパイルで失敗すること（red）を確かめてから、ドメインの型を作る：`{main}/{ca}/domain/NewCardApplication.java`（record。`String nameKanji`・`String nameKana`・`LocalDate birthDate`・`BigDecimal annualIncome`（万円）・`String employerName`・`String phoneNumber`。値のチェックはしない。`toString` は `"NewCardApplication[個人情報は表示しない]"` のような決まった文を返す）、`{main}/{ca}/domain/CardApplication.java`（record。`String applicationNumber`・上の6項目・`ApplicationStatus status`・`Instant appliedAt`・`Instant updatedAt`・`int version`。`toString` は申込番号と状態だけ）。テストはまだ失敗のまま
- [x] T017 [US1] `{main}/{ca}/web/CardApplicationRequest.java`（record。6項目とも `String`。`toString` は決まった文）と `{main}/{ca}/web/CardApplicationInputValidator.java`（`@Component`、`Clock` を受け取る）を作る。data-model.md 2 の表のとおり、`InputRules.strip` で前後の空白を取り除き、項目ごとに「必須 → 形式 → 範囲」で最初の1つを `FieldError` にし、誤りがあれば `InputValidationException` を投げる。文字数は `codePointCount`、カナは `[ァ-ヶー　]+`（U+30A1〜U+30F6・U+30FC・U+3000）、生年月日は `DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)`・申込日は `BusinessTime.today(clock)`・年齢は `Period.between(birthDate, today).getYears()` が 18〜100、年収は `InputRules.isInteger`・`InputRules.isTooLong`・`new BigDecimal(String)`・`compareTo(new BigDecimal("9999")) > 0`、電話番号は `0[0-9]{9,10}`。メッセージは contracts の文のまま。T011・T012 と、T013 の `NewCardApplication`・`CardApplication`・`CardApplicationRequest` の部分が green になる（`StatusHistoryEntry` の部分は T020 で green になる）
- [x] T018 [US1] `{main}/{ca}/repository/CardApplicationRepository.java` を作る（`@Repository`、`JdbcClient`）：`String insert(NewCardApplication, Instant now)`（`status = 'APPLIED'`・`applied_at = updated_at = now`・`version = 0` で `INSERT … RETURNING application_number`）、`Optional<CardApplication> findByNumber(String)`。`Instant` は `OffsetDateTime.ofInstant(now, ZoneOffset.UTC)` にして渡し、読むときは `OffsetDateTime` → `Instant`（research.md R10）。T014 が green になる
- [x] T019 [US1] `{main}/{ca}/service/CardApplicationService.java` を作る（`@Service`、`Clock` を受け取る）：`CardApplication register(NewCardApplication)`（`@Transactional`。`BusinessTime.now(clock)` で時刻を取り、`insert` して `findByNumber` で読み直す）
- [x] T020 [US1] `{main}/{ca}/web/CardApplicationDetailResponse.java`（record。contracts 3 の項目。`annualIncome` は `BigDecimal`（scale 0 のまま返す）、日時は `Instant`、`history` は `List<StatusHistoryResponse>`。`static from(CardApplication, List<StatusHistoryEntry>)`。US1 では空のリストを渡す）
  - 2026-11-25：US1 では履歴がいつも空で、`StatusHistoryEntry` → `StatusHistoryResponse` の変換を確かめるテストがないので、`from(CardApplication)`（`history` は空のリスト）だけを作った。履歴を付ける `from` は、T023 のテストを先に書いてから T027 で足す。レスポンスの型の `toString` の上書きも、タスクにないので作らなかった（`StatusHistoryEntry` の `toString` は T013 で確かめ、T016 と一緒に作った）と `{main}/{ca}/web/StatusHistoryResponse.java`（record。`changedAt`・`fromStatus`・`toStatus`・`staffName`・`rejectionReason`）、`{main}/{ca}/domain/StatusHistoryEntry.java`（record。`Instant changedAt`・`ApplicationStatus fromStatus`・`ApplicationStatus toStatus`・`String staffName`・`String rejectionReason`（否決のときだけ。ほかは null）。`toString` は状態の変化だけ）を作る
- [x] T021 [US1] `{main}/{ca}/web/CardApplicationController.java` を作る：`POST /api/card-applications`。`validator.validate(request)` → `service.register` → 201・`Location`・`CardApplicationDetailResponse`。ログを書く処理は入れない。T015 が green になる。`Instant` が ISO 8601 の文字列（`"2026-11-25T01:30:00Z"`）で返らないとき（Jackson の設定の違い）は、直し方を人に相談してから直す

**Checkpoint**: curl で quickstart.md 4 の「登録する」「複数の誤り」を確かめられる。

---

## Phase 3: User Story 2 - 申込の一覧と詳細を見る（バックエンド）(Priority: P2)

**Goal**: 一覧（申込日時の新しい順、状態で絞り込み）と、詳細（全項目・変更履歴）が API で取れる。

**Independent Test**: 3件登録して `GET /api/card-applications` → 新しい順の3件（4項目だけ）。`?status=APPLIED` で絞り込める。`GET /api/card-applications/A00000001` → 詳細。`A99999999` → 404（US2-1〜US2-7）。

### Tests for User Story 2（先に書き、red を確かめる）

- [x] T022 [US2] 一覧と履歴のリポジトリのテストを `{test}/{ca}/repository/CardApplicationRepositoryTest.java` に足す：(1) 申込日時の違う3件を入れると `findAll(Optional.empty())` が新しい順、(2) 同じ申込日時の2件は申込番号の大きい順（R10）、(3) 状態を SQL で直接 `UPDATE` して「申込」2件・「審査中」1件・「承認」1件にし、`findAll(Optional.of(APPLIED))` が「申込」の2件だけを新しい順で返す（US2-2）、(4) 0件のとき空のリスト、(5) 履歴を SQL で直接2行入れ（`changed_at` の古い行をあとに入れる）、`findHistory("A00000001")` が `changed_at` の古い順、同じ `changed_at` なら `id` の小さい順に返し、否決でない行の `rejectionReason` は null
  【2026-12-16 に変更】`findAll` を消したので、(1)〜(4) のテストは `CardApplicationRepositoryTest` から消した。(1)・(2) の並び順は `search` を呼ぶ形で `CardApplicationSearchRepositoryTest` に移した（「Minor 7 と一緒に扱う」の項目）
- [x] T023 [US2] 一覧と詳細の API のテストを `{test}/{ca}/web/CardApplicationApiTest.java` に足す（contracts 2・3）：(1) 時計を1分ずつ進めて3件登録 → `GET /api/card-applications` が 200・`items` が新しい順の3件で、各行が `applicationNumber`・`nameKanji`・`status`・`appliedAt` だけ（**本文の文字列**に `birthDate`・`phoneNumber`・`annualIncome` が含まれない）（US2-1）、(2) `?status=UNDER_REVIEW` で絞り込める、`?status=`（空）は「すべて」（US2-2・US2-3）、(3) 0件・該当なしのとき `{"items":[]}`（US2-4・US2-6）、(4) `?status=applied` → 400・`errors[0].field` `status`・contracts のメッセージ、(5) `GET /api/card-applications/A00000001` → 200・contracts 3 の全項目・`history`（SQL で入れた2行が古い順。`rejectionReason` は null または理由）（US2-5）、(6) `A99999999`・`abc` → 404・`application/problem+json`・`title` `申込が見つかりません`・`detail` `申込番号を確かめてください`（US2-7）

- [x] T075 [US2] 申込の内容を変えられない・削除できないことのテストを `{test}/{ca}/web/CardApplicationApiTest.java` に足す（spec FR-006、contracts 5。2026-11-25、analyze の G1 から足した。番号は最後の続き）：1件登録してから、`PUT`・`PATCH`・`DELETE` を `/api/card-applications/A00000001` に送ると、どれも 405。そのあと `GET /api/card-applications/A00000001` の本文が送る前と同じで、`SELECT count(*) FROM card_application` が 1 のまま。作らないことを確かめるテストなので、書いた時点で通る。002 の T061 と同じく、一時的に `PUT` を受ける処理を足してこのテストが失敗することを確かめてから、その処理を消す

### Implementation for User Story 2

- [x] T024 [US2] `CardApplicationRepository` に `List<CardApplication> findAll(Optional<ApplicationStatus> status)`（`ORDER BY applied_at DESC, application_number DESC`）と `List<StatusHistoryEntry> findHistory(String applicationNumber)`（`ORDER BY changed_at, id`）を足す。T022 が green になる
  【2026-12-16 に変更】`findAll` はどこからも呼ばれなくなったので消した（「Minor 7 と一緒に扱う」の項目）。`findHistory` は残っている
- [x] T025 [US2] `{main}/{ca}/service/ApplicationNotFoundException.java`（メッセージは決まった文と申込番号だけ）を作り、`CardApplicationService` に `list(Optional<ApplicationStatus>)` と `detail(String applicationNumber)`（申込と履歴を返す。ないときは `ApplicationNotFoundException`）を足す（`@Transactional(readOnly = true)`）
- [x] T026 [US2] `{main}/common/web/ApiExceptionHandler.java` に `ApplicationNotFoundException` → 404 の Problem Details（`type` `about:blank`・`title` `申込が見つかりません`・`detail` `申込番号を確かめてください`）を足す。既存の 400 の扱いは変えない
- [x] T027 [US2] `{main}/{ca}/web/CardApplicationSummaryResponse.java`（record。4項目）と `{main}/{ca}/web/CardApplicationListResponse.java`（record。`List<CardApplicationSummaryResponse> items`。Should のための項目はまだ足さない）を作り、`CardApplicationController` に `GET /api/card-applications`（`status` を `ApplicationStatus.parse`。空・省略は「すべて」、それ以外の誤りは `InputValidationException`（`status`、contracts 2 のメッセージ））と `GET /api/card-applications/{applicationNumber}` を足す。T023 が green になる

**Checkpoint**: curl で quickstart.md 4 の「一覧と詳細」を確かめられる。

---

## Phase 4: User Story 3 - 審査の状態を進める（バックエンド）(Priority: P3)

**Goal**: 状態を「申込 → 審査中 → 承認／否決」の順に変えられ、変更のたびに履歴が1行増える。許されない変更・担当者名のない変更・理由のない否決・ほかの担当者とぶつかった変更は行われない。

**Independent Test**: 1件を「申込 → 審査中 → 否決」と変え、詳細の `history` に2行。許されない変更・担当者名なし・理由なしは 400、古い `version` は 409 で、どれも状態と履歴が変わらない（US3-1〜US3-8、FR-019、SC-004）。

### Tests for User Story 3（先に書き、red を確かめる）

- [x] T028 [P] [US3] 次に進める状態のテストを `{test}/{ca}/domain/ApplicationStatusTest.java` に足す：`APPLIED.canChangeTo(UNDER_REVIEW)`、`UNDER_REVIEW.canChangeTo(APPROVED)`・`(REJECTED)` だけが true で、ほかの13通りは false。`APPROVED.isFinal()`・`REJECTED.isFinal()` が true、ほかは false（data-model.md 3）
- [x] T029 [P] [US3] 遷移のルールのテストを書く：`{test}/{ca}/domain/CardApplicationTest.java`（Spring も DB も使わない）。状態4つ × 頼む状態4つの16通りを `@ParameterizedTest` にし、data-model.md 3 の表のとおり：(1) 許される3通りは、`changeStatus(to, "テスト 担当A", reason, now)` が、状態が `to`・`updatedAt` が `now` の `CardApplication`（`version` は変えない。増やすのは DB）と、`fromStatus`・`toStatus`・`staffName`・`changedAt = now` の `StatusHistoryEntry` を返す、(2) `APPLIED` → `APPROVED`・`REJECTED` は `StatusTransitionException`（理由 `REVIEW_REQUIRED_FIRST`）、(3) `APPROVED`・`REJECTED` から → どれでも `ALREADY_DECIDED`、(4) `APPLIED → APPLIED`・`UNDER_REVIEW → APPLIED`・`UNDER_REVIEW → UNDER_REVIEW` は `NOT_ALLOWED`。あわせて (5) `REJECTED` への変更で理由が null なら `IllegalArgumentException`（入力チェックで先に止めるので、ここに来るのはコードの誤り）、(6) `REJECTED` 以外への変更で理由を渡しても、履歴の `rejectionReason` は null、(7) 元の `CardApplication` は変わらない、(8) 例外のメッセージに担当者名・理由が含まれない
- [x] T030 [P] [US3] 状態の変更の入力チェックのテストを書く：`{test}/{ca}/web/StatusChangeInputValidatorTest.java`。メッセージは contracts 4「メッセージの一覧（状態の変更）」の文をそのまま期待値にする：(1) 正しい入力 → `toStatus`・前後の空白を取り除いた `staffName`・`version`（`int`）、(2) `toStatus`：未入力、`"approved"`・`"X"` は値の誤り、(3) `staffName`：未入力・`"　 "`（空白だけ）は未入力、50文字は通る・51文字は誤り、(4) `rejectionReason`：`toStatus` が `REJECTED` のとき、未入力・空白だけは「否決の理由を入力してください」、500文字は通る・501文字は誤り。`REJECTED` 以外のときは、501文字でも誤りにせず、結果の理由は null（保存しない）、(5) `version`：未入力・`"-1"`・`"1.0"`・`"abc"`・`"99999999999"`（`int` に収まらない）は誤り、`"0"`・`"01"` は通る、(6) 4項目すべてが誤り → `toStatus`→`staffName`→`rejectionReason`→`version` の順（`toStatus` が値の誤りのときは、理由の要否が決まらないので `rejectionReason` は確かめない）、(7) 例外のメッセージと `errors[].message` に入力の値が含まれない、(8) `StatusChangeRequest` の `toString()` に担当者名・否決の理由が含まれない（R11-1 の4）
  - 2026-11-25：(6) の「4項目すべてが誤り」は起こらない。`toStatus` が誤りのときは `rejectionReason` を確かめないので、誤りは多くても3件になる。`toStatus` を `REJECTED` にして、ほかの3項目を誤りにしたとき `staffName`→`rejectionReason`→`version` の順になること、`toStatus` が誤りのときは `toStatus`→`staffName`→`version` になることを確かめる形にした
- [x] T031 [P] [US3] サービスの「保存の時点でぶつかった」場合のテストを書く：`{test}/{ca}/service/CardApplicationServiceTest.java`（Spring も DB も使わない。`CardApplicationRepository` を手書きの差し替え（`findByNumber` は `version` 1 の審査中の申込を返し、`updateStatus` は 0 を返す）にする）。`changeStatus(番号, APPROVED, "テスト 担当A", null, 1)` が `StatusConflictException` を投げ、`insertHistory` が呼ばれない。あわせて、読んだ `version`（1）と送られた `version`（0）が違うときも `StatusConflictException` で、`updateStatus` が呼ばれない。ない申込は `ApplicationNotFoundException`
- [x] T032 [US3] 状態の更新のリポジトリのテストを `{test}/{ca}/repository/CardApplicationRepositoryTest.java` に足す：(1) `updateStatus(番号, UNDER_REVIEW, now, 0)` が 1 を返し、`status`・`updated_at` が変わり `version` が 1 になる、(2) 古い `version`（0）でもう一度呼ぶと 0 を返し、何も変わらない、(3) ない番号は 0、(4) `insertHistory(番号, StatusHistoryEntry)` で入れた行を `findHistory` で読める（否決の行の理由を含む）
- [x] T033 [US3] 状態の変更の API のテストを `{test}/{ca}/web/CardApplicationApiTest.java` に足す（contracts 4）。どれも、エラーのときは状態・`version`・履歴の件数が変わらないことも確かめる：(1) 登録 → 時計を進めて `{"toStatus":"UNDER_REVIEW","staffName":"テスト 担当A","version":"0"}` → 200・`status` `UNDER_REVIEW`・`updatedAt` が進めた時刻・`version` 1・`history` に「申込→審査中」・変更日時・「テスト 担当A」の1行（US3-1）、(2) 続けて `APPROVED` → `history` 2行が古い順（US3-2・US3-8）、(3) 審査中から理由つきで `REJECTED` → 2行目に理由（US3-3）、(4) 審査中で理由なし・空白だけの `REJECTED` → 400・`rejectionReason`（US3-4）、(5) 担当者名なし・空白だけ → 400・`staffName`（US3-5）、(6) 申込から `APPROVED`・`REJECTED` → 400・`toStatus`・「承認・否決の前に、先に「審査中」にしてください」（US3-6）、(7) 承認・否決から `UNDER_REVIEW` → 400・「審査が終わった申込の状態は変えられません」（US3-7）、(8) 古い `version` → 409・`application/problem+json`・`title` `ほかの担当者が先に状態を変えました`・`detail` `最新の状態を確かめてから、もう一度操作してください`・`errors` なし（FR-019）、(9) ない申込 → 404、(10) ない申込に担当者名なし → 400（入力のチェックが先。data-model.md 4 の順番）、(11) 古い `version` で許されない遷移 → 409（version が先）
- [x] T034 [US3] 同時の変更のテストを書く：`{test}/{ca}/web/ConcurrentStatusChangeTest.java`（`@SpringBootTest` ＋ MockMvc ＋ Testcontainers、`@BeforeEach` で片付け。テストを `@Transactional` にしない）。審査中（`version` 1）の申込に、2つのスレッドが `CountDownLatch` で同時に、同じ `version` 1 で「承認」（テスト 担当A）と「否決」（テスト 担当B・理由つき）を送る。片方が 200、もう片方が 409 で、最後の状態は 200 だった方、`version` は 2、履歴は2行（spec のエッジケース「2人の担当者が同時に変更」）。結果がばらつかないことを、`@RepeatedTest(5)` で確かめる
  - 2026-11-25：UPDATE の `AND version = :version` を一時的に外す（事前の版のチェックだけが残る）と、5回とも両方が 200 になってテストが失敗することを確かめ、元に戻した

### Implementation for User Story 3

- [x] T035 [US3] `ApplicationStatus` に `boolean canChangeTo(ApplicationStatus)` と `boolean isFinal()` を足す（次に進める状態は enum の中に持つ）。T028 が green になる
- [x] T036 [US3] `{main}/{ca}/domain/StatusTransitionException.java`（理由の enum `Reason { REVIEW_REQUIRED_FIRST, ALREADY_DECIDED, NOT_ALLOWED }` を持つ。メッセージは理由と状態だけ）を作り、`CardApplication` に `StatusChange changeStatus(ApplicationStatus to, String staffName, String rejectionReason, Instant now)`（変更後の `CardApplication` と `StatusHistoryEntry` の組。record `StatusChange` は同じパッケージ）を足す。判定の順番：今の状態が最終 → `ALREADY_DECIDED`、`APPLIED` から `APPROVED`・`REJECTED` → `REVIEW_REQUIRED_FIRST`、`canChangeTo` が false → `NOT_ALLOWED`。T029 が green になる
- [x] T037 [US3] `{main}/{ca}/web/StatusChangeRequest.java`（record。`String toStatus`・`String staffName`・`String rejectionReason`・`String version`。`toString` は決まった文）と `{main}/{ca}/web/StatusChangeInputValidator.java` を作る（data-model.md 4 の表。結果は record `ValidStatusChange(ApplicationStatus toStatus, String staffName, String rejectionReason, int version)`）。T030 が green になる
- [x] T038 [US3] `CardApplicationRepository` に `int updateStatus(String applicationNumber, ApplicationStatus to, Instant now, int expectedVersion)`（`UPDATE card_application SET status = ?, updated_at = ?, version = version + 1 WHERE application_number = ? AND version = ?`。更新した行の数を返す）と `void insertHistory(String applicationNumber, StatusHistoryEntry)` を足す。T032 が green になる
- [x] T039 [US3] `{main}/{ca}/service/StatusConflictException.java`（メッセージは決まった文と申込番号だけ）を作り、`CardApplicationService` に `changeStatus(String applicationNumber, ApplicationStatus to, String staffName, String rejectionReason, int version)` を足す（`@Transactional`）。data-model.md 4 の 3〜6 の順：`findByNumber`（ない → `ApplicationNotFoundException`）→ `version` が違う → `StatusConflictException` → `changeStatus`（`BusinessTime.now(clock)`）→ `updateStatus` が 0 → `StatusConflictException`（トランザクションを戻す）→ `insertHistory` → 申込と履歴を読み直して返す。T031 が green になる
- [x] T040 [US3] `ApiExceptionHandler` に `StatusConflictException` → 409 の Problem Details（`type` `about:blank`・`title` `ほかの担当者が先に状態を変えました`・`detail` `最新の状態を確かめてから、もう一度操作してください`）を足す
- [x] T041 [US3] `CardApplicationController` に `POST /api/card-applications/{applicationNumber}/status-changes` を足す：`StatusChangeInputValidator` → `service.changeStatus` → 200・`CardApplicationDetailResponse`。`StatusTransitionException` は、理由に応じた contracts 4 のメッセージの `InputValidationException`（`field` `toStatus`）に変える（リボ払いの `RevolvingNotPayableException` と同じ形。002 の R4）。T033・T034 が green になる

**Checkpoint**: まとまり A が終わり。curl で quickstart.md 4 をすべて確かめられる。`./mvnw verify` が通り、バックエンドの行・分岐カバレッジが90%以上。

---

# B. 画面（Day7 午後）

## Phase 5: Foundational（タブとフロントの部品）

**Purpose**: どの画面にも要る、タブ・API の呼び出し・型・表示の整形・CSS の部品。

- [x] T042 [P] タブのテストを `frontend/src/App.test.tsx` に足す：タブが「分割払い」「リボ払い」「申込管理」の3つ、「申込管理」を選ぶと `aria-selected` が true になり、**本物の `ApplicationPage`** が「新規登録」のボタンを出す（`ApplicationPage` は `vi.mock` で差し替えない。2026-11-25、analyze の C1 から直した）。Phase 7 で一覧が最初に API を呼ぶようになったときのために、差し替えてよいのは `{fe}/api.ts` だけ（`list` は `{ kind: 'success', result: { items: [] } }` を返す）。既存の分割払い・リボ払いのタブのテストは変えない
  - 2026-11-25：既存のテスト「タブ「分割払い」「リボ払い」がある」は、タブがちょうど2つであること（`toEqual(['分割払い', 'リボ払い'])`）を確かめていて、3つ目のタブを足すと必ず失敗する。このテストだけは、名前と期待値を3つのタブに直した。ほかの分割払い・リボ払いのタブのテストは変えていない
- [x] T043 [P] 表示の整形のテストを書く：`frontend/src/shared/formatDateTime.test.ts` と `{fe}/formatManYen.test.ts`（FR-011）。日時の表示は **`2026/11/25 00:00` の形（年/月/日、月・日・時・分は2桁、24時間制、日本時間）**（2026-11-25、analyze の U1 から人が決めた）：`"2026-11-24T15:00:00Z"` → `"2026/11/25 00:00"`、`"2026-11-25T01:30:00Z"` → `"2026/11/25 10:30"`、`"2026-01-04T23:05:00Z"` → `"2026/01/05 08:05"`、`"2026-11-25T14:59:00Z"` → `"2026/11/25 23:59"`（UTC の日付・時刻と違う値なので、ブラウザやテストの実行環境のタイムゾーンに頼っていれば失敗する）。年収：`0` → `"0万円"`、`450` → `"450万円"`、`9999` → `"9,999万円"`
- [x] T044 [P] 状態の表示のテストを書く：`{fe}/statusLabels.test.ts`。`APPLIED`→「申込」、`UNDER_REVIEW`→「審査中」、`APPROVED`→「承認」、`REJECTED`→「否決」。出すボタン：`APPLIED` → `UNDER_REVIEW`（「審査中にする」）だけ、`UNDER_REVIEW` → `APPROVED`（「承認する」）と `REJECTED`（「否決する」）、`APPROVED`・`REJECTED` → なし（research.md R12）
- [x] T045 [P] API の呼び出しのテストを書く：`{fe}/api.test.ts`（`fetch` を `vi.fn` で差し替える）。`register`・`list(status?)`・`getDetail(number)`・`changeStatus(number, request)` が contracts の URL・メソッド・本文で呼ぶ（入力は文字列のまま送る。`list` は `status` が空なら付けない）。結果の種類：200・201 → `success`、`errors` のある 400 → `inputError`、404 → `notFound`、409 → `conflict`（`detail` を持つ）、それ以外・`errors` のない 400・通信の失敗 → `unexpectedError`
- [x] T046 T042〜T045 が失敗すること（red）を確かめてから、`{fe}/types.ts`（contracts と同じ項目名の型。状態は4つの値の union）、`frontend/src/shared/formatDateTime.ts`（`Intl.DateTimeFormat('ja-JP', { timeZone: 'Asia/Tokyo', year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })`。T043 の形にならないときは、`formatToParts` で組み立てる）、`{fe}/formatManYen.ts`（`Intl.NumberFormat('ja-JP')`。表示だけで、計算しない）、`{fe}/statusLabels.ts`、`{fe}/api.ts` を作る。`api.ts` は `shared/postSimulation.ts` を変えずに、この機能の中に書く（返す種類が違うため）。`console.log` を使わない
- [x] T047 T042 が失敗すること（red）を確かめてから、`{fe}/ApplicationPage.tsx` を「新規登録」のボタン（`.button-secondary`）だけを出す形で作り（押したときの動きと、一覧・登録・詳細の切り替えは Phase 6〜8 で、それぞれのテストを先に書いてから足す）、`frontend/src/App.tsx` の `TABS` に `{ id: 'application', label: '申込管理' }` を足して表示する。見出し「カード支払シミュレーション」は変えない。T042 が green になる
- [x] T048 `frontend/src/index.css` に、足りない部品だけを足す：注意書きの枠（`.notice`）、状態の小さな札（`.status-badge`）、控えめなボタン（`.button-secondary`。一覧に戻る・新規登録を開く）。色・間隔・角の丸みは `styles/tokens.css` の変数だけを使い、新しい色の変数は足さない（足すときは `styles/contrast.test.ts` にも足す）。狭い画面（`@media`）での並びは既存の `.form-field` に合わせる

**Checkpoint**: タブ「申込管理」が出る。API の呼び出しと整形の部品がテストで確かめられている。

---

## Phase 6: User Story 1 - 申込を登録する（画面）(Priority: P1) 🎯 MVP

**Goal**: 登録の画面で6項目を入力して登録でき、誤りは項目ごとに赤字で出る。

**Independent Test**: 登録の画面で架空の6項目を入れて登録 → その申込の詳細が開き、状態「申込」。誤りがあれば、誤った項目すべての下にメッセージ（US1-1・US1-3、FR-020）。

### Tests for User Story 1（先に書き、red を確かめる）

- [x] T049 [P] [US1] 登録のフォームのテストを書く：`{fe}/ApplicationForm.test.tsx`（`api.ts` は `vi.mock`）。(1) 6項目の入力欄（氏名（漢字）・氏名（カナ）・生年月日（`type="date"`）・年収（`inputMode="numeric"`、単位「万円」の表示）・勤務先名・電話番号（`inputMode="numeric"`））があり、ラベルで探せる、(2) 「ダミーの情報だけを入力してください。本物の氏名・電話番号などは入力しないでください」の注意書きがある（FR-020）、(3) カード番号の入力欄がない（FR-021）、(4) 入力した文字列をそのまま `register` に渡す、(5) `inputError` のとき、各項目の入力欄のすぐ下に `role="alert"` でメッセージを出し、入力欄に `aria-invalid="true"`、(6) 登録の実行中はボタンを押せない、(7) もう一度登録するとき、前のエラーを消す、(8) `unexpectedError` のとき、予期しないエラーのメッセージを出す、(9) `success` のとき `onRegistered(applicationNumber)` を呼ぶ
- [x] T050 [P] [US1] 登録から詳細へ移ることのテストを `{fe}/ApplicationPage.test.tsx` に書く：「新規登録」を押すと登録のフォームが出る、登録が成功すると、その申込の詳細（`getDetail` を返した申込番号で呼ぶ）が出る
  - 2026-11-25：T052 では詳細の中身を作らず、申込番号を見出しに出すだけなので、Phase 6 のテストは「見出し「申込番号 A00000001」が出て、登録のフォームが消える」までにした。`getDetail` を返した申込番号で呼ぶことは、Phase 7（T056）で詳細を組み込むときに、`ApplicationPage.test.tsx` にテストを足して確かめる

### Implementation for User Story 1

- [x] T051 [US1] `{fe}/ApplicationForm.tsx` を作る。既存の部品（`.form`・`.form-field`・`.button`・`.field-error`、`shared/fieldErrors.tsx`・`shared/useReturnFocus.ts`）と T048 の `.notice` を使う。T049 が green になる
- [x] T052 [US1] `{fe}/ApplicationPage.tsx` の「新規登録」のボタン（T047 で作った）に、登録のフォームを開く動きと、登録 → 詳細の切り替えを足す（詳細の中身は Phase 7 で作るので、ここでは申込番号を見出しに出すだけでよい）。T050 が green になる

**Checkpoint**: 画面から登録でき、quickstart.md 5 の #2〜#4 を確かめられる。

---

## Phase 7: User Story 2 - 申込の一覧と詳細を見る（画面）(Priority: P2)

**Goal**: 一覧を状態で絞り込み、1件を選んで詳細（全項目・変更履歴）を見られる。

**Independent Test**: 一覧に新しい順で出て、状態で絞り込め、0件のときはメッセージ。1件を選ぶと詳細。ない申込は「申込が見つかりません」（US2-1〜US2-7）。

### Tests for User Story 2（先に書き、red を確かめる）

- [x] T053 [P] [US2] 一覧のテストを書く：`{fe}/ApplicationList.test.tsx`（`api.ts` は `vi.mock`）。(1) 表の列が申込番号・氏名（漢字）・状態（表示名）・申込日時（日本時間）で、API が返した順のまま並べる（並べ替えない）、(2) 状態の `select` は「すべて」「申込」「審査中」「承認」「否決」で、最初は「すべて」、選ぶと `list(status)` を呼び直す、「すべて」に戻すと `status` なしで呼ぶ（US2-2・US2-3）、(3) `items` が空のとき「該当する申込はありません」（US2-4・US2-6）、(4) 申込番号のボタンを押す（キーボードでも）と `onSelect(applicationNumber)` を呼ぶ（US2-5）、(5) 一覧を開くたびに API を呼び、最新の状態を出す（spec のエッジケース「絞り込んだあとに、ほかの担当者が状態を変えた」）
- [x] T054 [P] [US2] 詳細のテストを書く：`{fe}/ApplicationDetail.test.tsx`。(1) 全項目・状態・申込日時・更新日時（日本時間）が出る。年収は「450万円」（FR-010・FR-011）、(2) 変更履歴の表（変更日時・変更前→変更後・担当者名・否決の理由）が API の順（古い順）で出る。履歴が0行のときは「変更履歴はありません」、(3) `notFound` のとき「申込が見つかりません」と、一覧に戻るボタン（US2-7）、(4) 一覧に戻るボタンで `onBack` を呼ぶ

### Implementation for User Story 2

- [x] T055 [US2] `{fe}/ApplicationList.tsx` を作る（`.form-field` の `select`、`.table-wrap`・`.schedule-table` の表、`.status-badge`）。T053 が green になる
- [x] T056 [US2] `{fe}/ApplicationDetail.tsx` を作る（`.summary` の `dl`、履歴は `.table-wrap`・`.schedule-table`、`.button-secondary` の一覧に戻るボタン）。`ApplicationPage.tsx` の最初の表示を一覧にし、一覧 → 詳細 → 一覧の切り替えを足す。T054 と T050 が green のまま
  - 2026-11-25：`ApplicationPage.test.tsx` に、(1) 最初は一覧を出す、(2) 一覧で選んだ申込の詳細を出し、一覧に戻ると一覧を読み直す、(3) 登録のフォームから登録せずに一覧に戻れる、(4) 登録が返した申込番号で `getDetail` を呼ぶ（T050 の注記）を足した。一覧の申込番号のボタンは文字だけの形（`.link-button`）にし、`index.css` に足した。色の変数は足していないが、新しい組み合わせ（`--color-primary` の文字を `--color-row-alt` の行の上に出す）を先に `styles/contrast.test.ts` に足して確かめた。一覧・詳細の「続けて切り替えたとき、古い応答で上書きしない」は、ガードを一時的に外すとテストが失敗することを確かめた

**Checkpoint**: quickstart.md 5 の #1・#5〜#7 を確かめられる。

---

## Phase 8: User Story 3 - 審査の状態を進める（画面）(Priority: P3)

**Goal**: 詳細の画面で、担当者名（と否決の理由）を入力し、今の状態から許される変更だけをボタンで行える。ぶつかったら、最新の状態を見せる。

**Independent Test**: 申込 → 審査中 → 否決と変え、そのたびに状態と履歴が更新される。担当者名なし・理由なしはエラー、承認・否決の申込にはボタンが出ない、ぶつかったらメッセージと最新の状態（US3-1〜US3-8、FR-019）。

### Tests for User Story 3（先に書き、red を確かめる）

- [x] T057 [P] [US3] 状態の変更のフォームのテストを書く：`{fe}/StatusChangeForm.test.tsx`（`api.ts` は `vi.mock`）。(1) 状態が「申込」のとき「審査中にする」だけ、「審査中」のとき「承認する」「否決する」だけが出る（US3-6）、(2) 「承認」「否決」のとき、フォームの代わりに「審査が終わった申込の状態は変えられません」（US3-7）、(3) 担当者名と否決の理由の入力欄（理由は「審査中」のときだけ出す）、(4) ボタンを押すと `changeStatus(番号, { toStatus, staffName, rejectionReason, version })` を呼ぶ。`version` は詳細で受け取った値を文字列にして送る。担当者名などは入力のまま送る、(5) `inputError` のとき、該当する入力欄の下に `role="alert"` でメッセージ（US3-4・US3-5）、(6) `conflict` のとき、フォームの上に `role="alert"` で `detail` を出し、`onConflict` を呼ぶ。入力していた担当者名は残す（FR-019、research.md R12）、(7) `success` のとき `onChanged(detail)` を呼び、担当者名と理由の入力欄を空にする、(8) 実行中はボタンを押せない
- [x] T058 [P] [US3] 詳細と状態の変更のつながりのテストを `{fe}/ApplicationDetail.test.tsx` に足す：(1) 変更が成功すると、返った詳細で状態・更新日時・履歴が置き換わる（US3-1）、(2) `conflict` のあと、`getDetail` を呼び直して最新の状態と履歴を出し、ぶつかったことのメッセージは残る

### Implementation for User Story 3

- [x] T059 [US3] `{fe}/StatusChangeForm.tsx` を作る（どのボタンを出すかは `statusLabels.ts` で決める。フロントは遷移の正しさを判定しない）。T057 が green になる
- [x] T060 [US3] `{fe}/ApplicationDetail.tsx` に `StatusChangeForm` を組み込み、成功のときの置き換えと、ぶつかったときの読み直しを足す。T058 が green になる
  - 2026-11-25：T057 に、(a) 「審査中にする」は否決の理由を空で送る、(b) 変更後の状態（遷移の誤り）と版のエラーは入力欄がないのでフォームの上に出す、(c) 予期しないエラーのメッセージ、(d) もう一度押すとき前のメッセージを消す、を足した。「承認する」「否決する」が並ぶので、`index.css` の `.form-actions` にボタンの間のすき間（`gap`）を足した（ボタンが1つの既存のフォームの見た目は変わらない）
  - 2026-11-25：PR 前のコードレビューで、実行が終わったときにフォーカスを戻す先がいつも1つ目のボタン（「承認する」）だったことが分かった。「否決する」のあと入力エラーが返ると、フォーカスが「承認する」に移り、続けて Enter を押すと承認されてしまう（取り消せない）。T057 に「承認する・否決する のどちらでも、押したボタンにフォーカスを戻す」テストを足し、「否決する」が red になることを確かめてから、押したボタンを覚えて戻す形に直した

**Checkpoint**: まとまり B が終わり。quickstart.md 5 の #1〜#14 を確かめられる。**Must はここまで。**

---

# C. Should（Must がすべて終わってから。遅れたら、このフェーズごと外す）

## Phase 9: User Story 4 - キーワードで探し、ページを分けて見る (Priority: P4・Should)

**Goal**: 一覧をキーワード（氏名（漢字）・氏名（カナ）・申込番号の部分一致）で絞り込み、20件ずつのページで見られる。

**Independent Test**: 25件登録して、1ページ目に新しい順の20件、2ページ目に5件。キーワード「タロウ」で該当だけ、状態と組み合わせられる（US4-1〜US4-4）。

**外すとき**: このフェーズで足したパラメーター（`keyword`・`page`）・項目（`page`・`totalPages`・`totalItems`）・画面の部品と、そのテストを外す。Phase 1〜8 のコードとテストは変えずに済む（research.md R13。ただし Must のテストは2か所だけ変えた。「T061〜T066 の記録」を参照）。

### Tests for User Story 4（先に書き、red を確かめる）

- [x] T061 [P] [US4] 検索とページのリポジトリのテストを `{test}/{ca}/repository/CardApplicationSearchRepositoryTest.java` に書く（Testcontainers、`@BeforeEach` で片付け）：(1) 氏名（カナ）「テスト　タロウ」・「ミホン　ハナコ」と、氏名（漢字）に「タロウ」を含む申込を入れ、キーワード「タロウ」で、漢字・カナ・申込番号のどれかに含むものだけが出る（US4-1）、(2) 申込番号の一部（`"00002"`）でも探せる、(3) キーワードと状態の両方に合うものだけ（US4-2）、(4) 25件で、1ページ目が新しい順の20件・2ページ目が5件・`totalItems` 25・`totalPages` 2、3ページ目は空（US4-3）、(5) 0件のとき `totalPages` 0、(6) キーワード `%`・`_`・`\` は文字そのものとして探す（全件が出ない）
- [x] T062 [P] [US4] 検索とページの API のテストを `{test}/{ca}/web/CardApplicationSearchApiTest.java` に書く（contracts 6）：(1) `?keyword=タロウ&status=APPLIED&page=2` の形で呼べ、`items`・`page`・`totalPages`・`totalItems` が返る、(2) `keyword` を省略・空・空白だけ → 絞り込まない、(3) `keyword` 51文字 → 400・`keyword`・contracts のメッセージ、(4) `page` が `0`・`-1`・`abc` → 400・`page`、省略は1、(5) Must の `GET /api/card-applications`（パラメーターなし）の `items` は今までと同じ
- [x] T063 [P] [US4] 一覧の画面のテストを `{fe}/ApplicationListSearch.test.tsx` に書く：キーワードの入力欄と「検索」ボタンで `list({ status, keyword, page: 1 })` を呼ぶ、「前へ」「次へ」と「n / m ページ」、最初のページで「前へ」、最後のページで「次へ」を押せない、該当なしは「該当する申込はありません」（US4-4）

### Implementation for User Story 4

- [x] T064 [US4] `CardApplicationRepository` に `search(Optional<ApplicationStatus>, Optional<String> keyword, int page)`（`ILIKE '%…%' ESCAPE '\'`、`%`・`_`・`\` をエスケープ、`LIMIT 20 OFFSET (page - 1) * 20`、件数は `count(*)`）を足す。Must の `findAll` は変えない。T061 が green になる
  【2026-12-16 に変更】`findAll` は消した（「Minor 7 と一緒に扱う」の項目）
- [x] T065 [US4] `CardApplicationService` に `search` を、`CardApplicationListResponse` に `page`・`totalPages`・`totalItems` を、`CardApplicationController` の一覧に `keyword`・`page` のパラメーターとそのチェック（contracts 6 のメッセージ）を足す。T062 が green になり、Must の一覧のテスト（T023）も green のまま
- [x] T066 [US4] `{fe}/api.ts` の `list` に `keyword`・`page` を、`{fe}/types.ts` に3つの項目を、`{fe}/ApplicationList.tsx` にキーワードの入力欄とページの切り替えを足す。T063 が green になり、T053 も green のまま

**T061〜T066 の記録（2026-11-25）**

- Must のテストを2か所だけ変えた（research.md R13 の「Must のテストは変えずに済む」は、この2か所では成り立たなかった）。どちらも、確かめる中身は変えず、Should で足したものを比べる対象から外しただけ：
  - `CardApplicationApiTest`「該当する申込がないときは空のitemsを返す」：本文全体を `{"items":[]}` と比べていたので、`$.items` が空であることを比べる形にした
  - `ApplicationList.test.tsx` の3つの `toHaveBeenLastCalledWith('')`・`('UNDER_REVIEW')`：`list` の2つ目の引数（キーワードとページ）が増えたので、1つ目の引数（状態）だけを比べる形にした
- `list` は、タスクの `list({ status, keyword, page })` ではなく、Must の `list(status)` に2つ目の引数 `{ keyword, page }` を足す形にした（Must の呼び方とテストを残すため）
- `page` は、半角数字の9桁まで（`int` に収まる範囲）を受け付け、それより長いものは 400 にした（500 にしないため）。先頭の0（`01`）は受け付ける。空（`?page=`）は省略と同じ1
- 状態・キーワード・ページの誤りは、まとめて1つの 400 で返す（Must の `status` だけのときと同じ本文の形）
- 画面：状態かキーワード（「検索」を押したとき）を変えたら1ページ目に戻る。キーワードは入力しただけでは読み直さない。`types.ts` の3つの項目は、Should を外しやすいよう省略できる形にした（ないときはページの切り替えを出さない）

### 画面の直し（Must の PR の前に見つけたもの。2026-11-25 に足した）

Must の画面の目視（ユーザー、T072）と、PR 前のコードレビュー（pre-pr-check の 5）で見つかったもの。どれも Must の PR では直さず、Should で直すとユーザーが決めた。キーワード検索・ページ分け（T061〜T066）とは別のことなので、それを外すときも、こちらは残してよい（逆も同じ）。どのタスクも、先にテストを書いて red を確かめる（見た目だけの直しで jsdom では確かめられないものは、直す前と後に画面で確かめ、その結果をタスクの下に記録する）。

**目視で見つけたもの（既知の4件）**

- [x] T076 [P] [US2] 一覧の「新規登録」ボタンと、「状態」の絞り込みの行の間にすき間を空ける（`{fe}/ApplicationPage.tsx`・`frontend/src/index.css`）。すき間は `tokens.css` の `--space-*` を使い、新しい値を作らない
- [x] T077 [P] [US2] 申込の詳細の項目の値を、年収も含めてすべて左寄せにし、ラベルの列の幅をそろえる（登録のフォームと同じ形。`--form-label-width` と同じ考え方）。返済表と、分割払い・リボ払いの要約（`InstallmentSummary.tsx`・`RevolvingSummary.tsx` の `.summary`）の右寄せは変えない。原因は `.summary > div` の `justify-content: space-between` なので、`.summary` そのものは変えず、詳細の `dl`（`{fe}/ApplicationDetail.tsx`）にだけ別のクラスを付ける。分割払い・リボ払いの画面が変わらないことも画面で確かめる
- [x] T078 [P] [US3] ほかの担当者とぶつかったとき（409）、`title`「ほかの担当者が先に状態を変えました」も画面に出す（いまは `detail` だけ。contracts 4）。`{fe}/api.ts` の `conflict` に `title` を持たせ（本文にないときは決まった文）、`{fe}/StatusChangeForm.tsx` で `title` と `detail` を出す。先に `api.test.ts`・`StatusChangeForm.test.tsx` に、`title` が出ることのテストを足す
- [x] T079 [P] [US2] 幅 360px のとき、変更履歴の表を横にスクロールさせ、変更日時・「変更前 → 変更後」・担当者名は言葉の途中で折り返さない（`{fe}/ApplicationDetail.tsx`・`frontend/src/index.css`）。否決の理由の列は折り返してよい。返済表（`.schedule-table`・`.table-wrap`）の見た目は変えない。一覧の表も同じように見え方を確かめる

**T076〜T079 の記録（2026-11-25）**

- T078：`api.test.ts`・`StatusChangeForm.test.tsx` のテストを先に足して red を確かめ、直して green。409 の本文に `title` がないときは「ほかの担当者が先に状態を変えました」を出す
- T076・T077・T079：見た目だけの直しで、jsdom では確かめられない。この環境にはブラウザーがないので、**直す前と後の画面の確認はまだしていない**（チェックはまだ付けない。人が画面で確かめたら付ける）。直した内容：
  - T076：一覧の「新規登録」を `.page-actions`（`margin-bottom: var(--space-4)`）で囲んだ（`ApplicationPage.tsx`・`index.css`）
  - T076 の続き（2026-11-25、ユーザーの画面の確認で見つかったもの）：「状態」の行と表の間、409 のエラーの枠と「担当者名」の行の間にもすき間がなかった。
    1か所ずつ直さず、`index.css` の `.stack > * + * { margin-top: var(--space-4) }` だけで「部品と部品の間のすき間」を決める形にした。
    `.stack` は申込管理のタブ全体（`ApplicationPage.tsx`）と状態の変更（`StatusChangeForm.tsx` の `section`）に付けた。`.page-actions` と `.pager` の `margin-top` は消した。
    分割払い・リボ払いの画面は `.stack` を使わず、今回変えた CSS（`.stack`・`.search-field`・`.pager`）もそこでは使っていないので、見た目は変わらない（画面での確認はユーザー）。
    一覧の「検索」ボタンが `auto` の列いっぱいに伸びていたので、`justify-self: start` で文字に合わせた幅にした
- 状態の変更の不具合（2026-11-25、ユーザーの画面の確認で見つかったもの）：審査中で何も入力せずに「決定する」を押すと、「承認か否決を選んでください」だけが出て、担当者名の誤りが出なかった（画面で止めて API を呼んでいなかった）。
  登録（FR-003）と同じく誤りを一度に出すため、選んでいなくても `toStatus` を空で送り、サーバーが返す誤り（`toStatus`・`staffName`・`rejectionReason`）をすべてそれぞれの欄の下に出すようにした。
  `toStatus` の誤りは、審査の結果を選んでいないときは選ぶ欄の下に「承認か否決を選んでください」と出す。選んだらその誤りだけを消す。
  `StatusChangeForm.test.tsx` にテストを先に足し、red（API を呼ばない）を確かめてから直した。「審査中にする」で担当者名の誤りが出ることのテストも足した
  - T077：詳細の `dl` に `.detail-summary` を足し、`justify-content: flex-start` と、`dt` の幅 `var(--form-label-width)` にした。`.summary` そのものは変えていない
  - T079：変更履歴の表に `.history-table` を足し、セルを `white-space: nowrap` に、否決の理由の列だけ折り返す（最小の幅 `var(--form-input-width)`）。横のスクロールは今の `.table-wrap` のまま。`.schedule-table`・`.table-wrap` は変えていない

**レビューで見つけたもの（Minor 2〜6）**

- [x] T080 [P] [US3] 否決の理由（500文字まで）の入力欄を、1行の `<input type="text">` から `<textarea>` にする（`{fe}/StatusChangeForm.tsx`）。ラベル・`aria-invalid`・`aria-describedby`・エラーの表示は今と同じにする。先に `StatusChangeForm.test.tsx` に、理由の欄が複数行の入力欄（`textbox` で `<textarea>`）であることのテストを足す
- [x] T081 [US3] 承認・否決を押し間違えたときの守りを足す。いまは、理由を入れたまま「承認する」を押すと、理由は保存されずに捨てられ（contracts 4 のとおり）、取り消せない承認・否決に確認もない。やり方（確認のダイアログを出す、または否決を選んだときだけ理由の欄を出す、など）は、着手の前に人が決める。決めたやり方で、先に `StatusChangeForm.test.tsx` にテストを足す
- [ ] T082 【次のスプリントに送る（2026-11-25 にユーザーが決定）。`common` に共通の例外の型を置き、各機能が継承する形にする。下の記録を参照】`common/web/ApiExceptionHandler.java` が、機能のパッケージ（`cardapplication.service`）の例外（`ApplicationNotFoundException`・`StatusConflictException`）を import している。依存の向きが共通 → 機能と逆なので、機能ごとの `@RestControllerAdvice`（`{main}/{ca}/web/` に置く）に分けるか、共通の例外の型を作る（どちらにするかは着手の前に決める。plan.md の構成の文も合わせて直す）。`CardApplicationApiTest` の 404・409 のテストと、分割払い・リボ払いの API のテストが、変えずに green のままであること
- [x] T083 [P] [US2] 一覧と詳細の読み込み中に、読み込み中であることが分かる表示を出す（`{fe}/ApplicationList.tsx`・`{fe}/ApplicationDetail.tsx`。いまは、詳細は「一覧に戻る」ボタンだけ、一覧は表がまだない）。先に、API の応答を待たせたまま表示を確かめるテストを足す。読み込みが終わったら消えることも確かめる
- [x] T084 [US3] ほかの担当者とぶつかった（409）あとの読み直しが失敗したとき、詳細の画面全体を「詳細を読み込めませんでした」に変えず、今の詳細と 409 のメッセージを残したまま、読み直せなかったことを知らせる（`{fe}/ApplicationDetail.tsx`）。先に `ApplicationDetail.test.tsx` に、2回目の `getDetail` が `unexpectedError` のときのテストを足す

**2回目のレビューで見つけたもの（Minor 1・2）**

- [x] T085 [US3] 状態の変更が成功したあと、フォーカスを変わった状態の近く（例：見出し「状態の変更」か、状態の表示に `tabIndex={-1}` を付けてそこ）に移す（`{fe}/StatusChangeForm.tsx`・`{fe}/ApplicationDetail.tsx`）。いまは、押したボタンが成功で消えるので、フォーカスが body に落ち、キーボードの利用者はページの先頭からたどり直すことになる。移す先は、T081（押し間違えの守り）と一緒に、着手の前に人が決める。先に `ApplicationDetail.test.tsx` に、成功のあとのフォーカスの先を確かめるテストを足す
- [x] T086 [P] [US3] 成功したあと、取り消せない決定のボタンにフォーカスが勝手に移らないことを守るテストを `{fe}/ApplicationDetail.test.tsx` に足す：「審査中にする」が成功して「承認する」「否決する」が出たあと、どちらにもフォーカスがない（T085 を直したあとは、T085 で決めた先にある）。いまの実装で満たしているので、書いた時点で通る。2026-11-25 に直す前の形（フォーカスを戻す先をいつも1つ目のボタンにする）に一時的に戻して、このテストが失敗することを確かめてから元に戻す

**T080・T083・T084・T086 の記録（2026-11-25）**

- T080：テストを先に足して red（`INPUT`）を確かめ、`<textarea rows={3}>` にした。`index.css` の `.form-field > input` などの決まりに `textarea` も足した（見た目は画面での確認待ち）
- T083：一覧・詳細とも、最初の読み込みのあいだ `role="status"` で「読み込み中です」を出す。絞り込みを変えて読み直すあいだは、前の表を出したまま（「読み込み中です」は出さない）
- T084：409 のあとの読み直しが失敗したら、今の詳細と 409 のメッセージ・担当者名を残し、「最新の状態を読み込めませんでした。一覧に戻って、開き直してください」を出す。そのあと変更が成功したら、この知らせは消す
- T086：書いた時点で通ることを確かめ、`StatusChangeForm.tsx` を一時的に「いつも1つ目のボタンにフォーカスを戻す」形にして、このテスト（と、既存の「否決する」のテスト）が失敗することを確かめてから元に戻した
- T081・T082・T085 は、着手の前に人がやり方を決めるタスクなので、この時点では手を付けなかった（下の記録を参照）

**T081・T082・T085 の記録（2026-11-25。やり方はユーザーが決めた）**

- T081：承認・否決は「選んでから決定する」2段階にした。ラジオボタン「承認」「否決」（見出し「審査の結果」）と「決定する」のボタン1つ。最初はどちらも選ばない。
  否決の理由（textarea）は「否決」を選んだときだけ出し、承認のときは理由を送らない（いままでは、理由を入れたまま承認すると黙って捨てていた）。
  何も選ばずに「決定する」を押すと、選ぶ欄の下に「承認か否決を選んでください」を出し、API は呼ばない
  （**のちに変更**：担当者名の誤りも一度に出すため、選んでいなくても `toStatus` を空で送り、サーバーの誤りをまとめて出す形にした。「T076〜T079 の記録」の「状態の変更の不具合」を参照）。申込 → 審査中は取り消せる段階なので、今までどおり「審査中にする」のボタン1回で変える。
  `statusLabels.ts` の審査中の `label` を「承認」「否決」に変えた。research.md R12 と quickstart.md 5 の #9 の文も合わせて直した
- T085：成功したら「○○に変更しました」（○○は変更後の状態の表示名）を `role="status"`・`tabIndex={-1}` で出し、そこにフォーカスを移す。次に押したときに消す。
  `StatusChangeForm.test.tsx`（3つの変更）・`ApplicationDetail.test.tsx` にテストを足し、red を確かめてから直した。
  フォーカスを移す処理を一時的に外すと、フォーカスが「決定する」（取り消せない決定のボタン）に落ちて、T086 のテストも失敗することを確かめた
- T082：**今回は直さない**（ユーザーが決めた）。次のスプリントで「`common` に共通の例外の型を置き、各機能の例外（`ApplicationNotFoundException`・`StatusConflictException` など）がそれを継承する」形にする。
  そのとき `ApiExceptionHandler` は共通の型だけを import し、plan.md の構成の文も合わせて直す

**PR 前の確認（pre-pr-check）の指摘の記録（2026-11-25。直すものと保留するものはユーザーが決めた）**

- Important 1（直した）：51文字のキーワードで検索すると、サーバーの「キーワードは50文字以内で入力してください」が捨てられ、
  「一覧を読み込めませんでした。もう一度お試しください」が出て表も消えていた。キーワード・ページ（と状態）の入力の誤り（400）は、
  キーワードの欄の下・ページの切り替えの下（状態は選ぶ欄の下）に赤字で出し、前に読めた表とページの切り替えは残すようにした（`{fe}/ApplicationList.tsx`。
  誤りを返す項目の型 `ListField` を `{fe}/types.ts` に足した）。`ApplicationListSearch.test.tsx` にテストを先に足し、red（予期しないエラーの文が出る）を確かめてから直した
- Important 2・I1・I2（直した）：research.md R12（選ばずに「決定する」を押したとき）・R13（画面の誤りの出し方、Must のテストを2か所変えたこと）、
  この tasks.md の T081 の記録、plan.md の `StatusChangeForm.tsx` の説明を、今の実装に合わせた

**次のスプリントで検討（保留。2026-11-25 にユーザーが決定）**

PR 前の確認（pre-pr-check）のコードレビューと `/speckit-analyze` で見つかったもの。今回は直さない。

- Minor 1：`{fe}/api.ts` の `CONFLICT_TITLE` の上に、古い JSDoc（「409 の本文に detail がないときに出す文」）が、新しい `//` のコメントと重なって残っている。JSDoc の方を消す
- Minor 2：`\` を探すテスト（`CardApplicationSearchRepositoryTest`）が、エスケープしなくても通る（パターン `%\%` は「`%` で終わる文字列」になり、データにも当たらないので空のまま通る）。`\` を含む申込を入れ、それだけが見つかる形にする
- Minor 3：キーワードの50文字をコードポイントで数えることのテスト（`"𠮷".repeat(50)` が 200 になる）がない（research.md R9）
- Minor 4【2026-11-30：Phase 11 の T095 で直した（research.md R16-3。T093 の (6) で確かめている）】：ほかの人の操作で件数が減ったあと、古い画面で「次へ」を押すと、最後のページより後を読んで「該当する申込はありません」が出て、ページの切り替えも消える。`items` が空でも `totalItems > 0` なら「前へ」を出すか、最後のページを読み直す
- Minor 5：審査の結果のラジオボタン自身に `aria-invalid` がない（`aria-describedby` は fieldset にだけ付けている）。スクリーンリーダーによっては、ラジオボタンに移ったときに誤りが読まれない
- Minor 6：送信中もラジオボタンと担当者名を変えられる（ボタンだけ押せなくしている）。fieldset などに `disabled={submitting}` を付ける
- Minor 7：`CardApplicationService.list`・`CardApplicationRepository.findAll` が本番のコードから呼ばれなくなった。Should を外すときに戻す先として残しているので、その意図を JavaDoc に書く
  【2026-12-16 に変更】JavaDoc は書かず、2つとも消した（「Minor 7 と一緒に扱う」の項目）
- Minor 8：件数（`count(*)`）と一覧を別の `SELECT` で読んでいるので、間に登録が入ると `totalItems` と `items` が1件ずれることがある（100件規模では実害はほぼない）。必要なら `count(*) OVER()` で1回にまとめる
- Minor 9【2026-11-30 に足した。T100 の画面の確認で気づいた】：一覧の読み込みに失敗したとき、キーワードの欄・「検索」のボタン・「状態」の選択が残ることを確かめるテストがない。
  今のテスト（`ApplicationList.test.tsx` の「一覧を読み込めなかったときはメッセージを出す」）は、メッセージが出ることだけを確かめている。
  コードでは、main でもこのブランチでも、この3つは失敗したときも描く（`713b4a1` から変わっていない）。
  画面の確認で3つが消えて見えたのは、古いタブに残っていた前の版だったとユーザーが判断した（今日の変更の不具合ではない）。
  `list` が `unexpectedError` を返したとき、`getByRole('textbox', { name: 'キーワード' })`・`getByRole('button', { name: '検索' })`・`getByRole('combobox', { name: '状態' })` があることを確かめるテストを足す
- Minor 10【2026-12-01、`feature/review-feedback` の pre-pr-check のコードレビューの Minor 1。今回はコードを変えない（ユーザーが決定）】：
  `{fe}/ApplicationList.tsx` の effect（`list` を呼ぶもの）の中で、最後のページに直すときに `changeQuery` → `onQueryChange` を呼んでいるが、依存の配列は `[status, keyword, page]` だけ。
  今は `onQueryChange` に変わらない関数（`ApplicationPage` の `setListQuery`）を渡しているので実害はないが、親がその場で作る関数を渡すと古い関数が呼ばれうる。
  「`onQueryChange` は変わらない関数を渡す」とコメントに書くか、ref に入れて呼ぶ
  - 【2026-12-09 に直した（ユーザーが決定を変更）】ESLint（ADR 0017）の `react-hooks/exhaustive-deps` がこの箇所を指摘したため、
    effect の中からは `useEffectEvent` で作った関数を呼ぶようにした（依存に入れずに、いつも最新の `onQueryChange` を使う）。
    `ApplicationListQuery.test.tsx` に「読み込みの途中で親が知らせ先を変えたら、新しい知らせ先に知らせる」「親が描き直されても読み直さない」の2つを足した
- Minor 11【2026-12-01、同じレビューの Minor 2。今回はコードを変えない】：登録の直後の画面（`RegistrationComplete`）で「続けて登録する」「一覧に戻る」を押すと、
  押したボタンが画面から消えて、フォーカスが body に落ちる（キーボード・読み上げの利用者が位置を見失う）。詳細の「一覧に戻る」など、今までの戻り方も同じで、このブランチで新しく生じたものではない。
  移った先の見出しや最初の入力欄にフォーカスを移すかを検討する
- Minor 12【2026-12-01、同じレビューの Minor 4。今回はコードを変えない】：アプリは `main.tsx` で `StrictMode` を使うが、テストは `StrictMode` なしで描いている。
  FR-023 の描画の中の setState（`ApplicationPage` の `backToListSignal`）と、effect が2回動くことを前提にした作りなので、`App.test.tsx` の FR-023 のテストのどれか1つを `<StrictMode>` で包んで確かめる
- Minor 13【2026-12-02、`feature/decision-correction` の2回目の pre-pr-check のコードレビューの Minor 2。今回は直さない（ユーザーが決定）】：
  `isFinal` → `isDecided`、`ALREADY_DECIDED` → `CORRECTION_REQUIRED` の名前の変更に、日付が2つ書かれている。
  コードのコメント（`ApplicationStatus.java:28`・`StatusTransitionException.java` など）は「2026-12-01 に変えた」、ADR 0013・data-model.md の注記は「2026-12-02 から」（変えたコミット `9a64b59` は 2026-12-02）。
  どちらかにそろえるか、「2026-12-01 に決め、2026-12-02 の `9a64b59` で変えた」と書く
- Minor 14【2026-12-02、同じレビューの Minor 3。今回は直さない】：`{fe}/StatusChangeForm.tsx` の `decidedAtConflict`（409 のときの欄の種類を覚える ref）は、
  読み直しても欄が入れ替わらなかったときや、読み直しに失敗したときに、値が残ったままになる。今は「欄が入れ替わるのは、操作の成功（その前に null に戻す）か 409 のあとの読み直しだけ」なので不具合にならないが、
  定期的に読み直す処理などを足すと、思わぬときに 409 のメッセージへフォーカスが移るおそれがある。前提をコメントに書くか、読み直しが終わったときに null に戻す
- Minor 15【2026-12-02、同じレビューの Minor 4。今回は直さない】：`{fe}/ApplicationDetail.test.tsx` の「409 のあと読み直しても欄が入れ替わらなければ、押したボタンにフォーカスを戻す」は、
  jsdom が押せなくなったボタンからフォーカスを外さないため、`useReturnFocus` がなくても通るおそれがある（レビューの見立てで、まだ確かめていない）。
  `expect(alert).not.toHaveFocus()` を足すか、テストの名前を「409 のメッセージにはフォーカスを移さない」寄りにする
- 2026-12-01 に T072 から移した（ユーザーが決定）：quickstart の 2（Flyway の V2 の適用）・4（curl で API）と、SC-006（100件で一覧が1秒以内）を行う。
  2026-11-25 から未実施。2026-11-30〜12-01 は、ペアレビューの指摘（FR-023〜FR-026）の取り込みを優先したため、次のスプリントで行う
- C1（`/speckit-analyze`）：テストに、R11 で決めた架空の値以外の値がある（漢字の「テスト タロウ」「テスト%太郎」など）。どれも明らかに架空なので原則IV の違反ではないが、T061 の指示と R11 の決まりがもともと食い違っている。どちらに合わせるかを決める
- 2026-12-02 に足した（ユーザーが決定。Phase 12 の T106〜T109・T113 で気づいた）：VS Code の Java の拡張機能と Maven が `target/` を取り合う。
  拡張機能が、ソースを直した直後に、コンパイルできないテストの .class（「Unresolved compilation problems」を投げる形）を `target/test-classes` に書くため、
  `./mvnw test-compile` が「Nothing to compile」で通ってしまい、コンパイルの失敗として red を確かめられないことがあった。
  devcontainer の設定で `java.autobuild.enabled` を `false` にするかを検討する。
  あわせて、11/26・11/30 に誰かが動かした verify の件（テスト用の JVM が止まった件など）と関係があるかも調べる。
  それまでは、`target/` の古いクラスを消したいときは `rm -rf` ではなく `./mvnw clean` を使う（ユーザーの指示）
- 2026-12-02 に足した（ユーザーが決定）：2026-12-02、スキル②の verify の最中に、Stop の hook が2つ目の verify を動かし、npm ci で node_modules が作り直されて1つ目が失敗した。
  11/26・11/30 の、誰も動かしていない verify と同じ形。other_builds.py の検出が効かなかった理由を調べ、hook どうしがぶつからない仕組みを入れる

- Minor 7 と一緒に扱う（2026-11-25 にユーザーが決定）：Should の変更で、バックエンドの行のカバレッジが1行だけ落ちた（`CardApplicationService.java` の `list` の `return repository.findAll(status);`。
  一覧の API が `search` を呼ぶようになり、本番のコードから呼ばれなくなったため）。Should を外すときの戻り先として、この1行は残す。
  次のスプリントで、JavaDoc に意図を書くか、`list` を消すかを決める
  - 2026-12-16 に変えた（ユーザーが決定）：11/25 の「残す」をやめ、`CardApplicationService.list` を消した。
    どこからも呼ばれておらず、バックエンドの行のカバレッジが 100% にならない理由の1つだったため。
    Should を外すことになったら、`search` を呼ぶ形のまま戻すか、そのときに `list` を作り直す。
    `list` が呼んでいた `CardApplicationRepository.findAll` は、リポジトリのテストがあるので残した（同じ日に消した。次の項目）
  - 2026-12-16 に変えた（ユーザーが決定）：`CardApplicationRepository.findAll`（自分で書いたもの。Spring Data のものではない）も、どこからも呼ばれていないので消し、
    `CardApplicationRepositoryTest` の一覧のテスト4つと、そこでだけ使っていた `setStatus` も消した。
    消したテストのうち、並び順の2つ（申込日時の新しい順、同じ日時なら申込番号の大きい順。research.md R10）は、ほかのテストでは確かめていなかった
    （`search` の並び順から申込日時を一時的に外しても、どのテストも失敗しなかった）。
    そのため、`search` を呼ぶ形に書き直して `CardApplicationSearchRepositoryTest` に足し、並び順を一時的に崩すと失敗することを確かめてから元に戻した。
    状態での絞り込みは `CardApplicationApiTest`（一覧を状態で絞り込める）、0件の一覧は `CardApplicationSearchRepositoryTest`（該当なしのときは0ページ）で確かめている

**カバレッジと画面の確認の記録（2026-11-25）**

- `CardApplicationController.parsePage` の「空（`?page=`）は1ページ目」の分岐にテストがなかった（分岐のカバレッジが1つ落ちていた）。
  `CardApplicationSearchApiTest` に「ページが空なら1ページ目を返す」を足し、空の判定（`page.isEmpty()`）を一時的に外すと 400 になって失敗することを確かめてから、元に戻した
- 画面の確認（ユーザー、2026-11-25）：すき間（`.stack`）、「検索」ボタンの幅、ラジオボタン（T081）、キーワードのエラー（PR 前の確認の Important 1）、T076・T077・T079 は、すべて問題なし。
  分割払い・リボ払いの画面も変わっていない。T076・T077・T079 にチェックを付けた

**Checkpoint**: quickstart.md 7 を確かめられる。T076〜T086 を直したときは、quickstart.md 5 の画面の確認（特に #1・#3・#7・#12・#14）をもう一度行う。

---

## Phase 10: Polish & Cross-Cutting Concerns

**Purpose**: 仕上げと、PR を出す前の確認（原則VI）。

- [x] T067 [P] 金額（年収）に `double`・`float`・`int` を使っていないことを確かめる：自作スキル①（money-calc-review）で `src/main/java` と `frontend/src` 全体を確かめる。年収は `BigDecimal` で、比べるのは `compareTo`、`new BigDecimal` の引数は文字列だけ、丸めはない（原則III、R5）。結果をこのタスクの下に記録する
  - 2026-11-25（pre-pr-check の 3a）：スキル①の確認1〜6はすべて通過で、違反0件・要確認0件。年収は `NewCardApplication`・`CardApplication`・`CardApplicationDetailResponse` で `BigDecimal`、DB から `rs.getBigDecimal`、入力は `new BigDecimal(annualIncomeText)`（文字列）、上限 `MAX_ANNUAL_INCOME = new BigDecimal("9999")` と `compareTo` で比べる。`cardapplication` に丸め・`intValue()`・`equals` での金額の比較はない。フロントは `formatManYen` で表示するだけで、入力は文字列のまま送る。丸めは 001・002 の既存の4か所（`InstallmentCalculator.java:30・59・84`、`RevolvingCalculator.java:66`）だけで、どれも `divide(…, 0, RoundingMode.DOWN)`
- [x] T068 [P] タイムゾーンの決まりを確かめる：`grep -rnE 'LocalDate\.now\(|LocalDateTime\.now\(|ZonedDateTime\.now\(|Instant\.now\(\)|ZoneId\.systemDefault|TimeZone\.getDefault' src/main/java` が何も出さない。`Asia/Tokyo` が `BusinessTime.java` の1か所だけにある。フロントの日時の表示がすべて `formatDateTime`（`timeZone: 'Asia/Tokyo'`）を通っている（R10）。結果をこのタスクの下に記録する
  - 2026-11-25：grep に出たのは `BusinessTime.java:13` のコメント（「使わない」と書いた行）だけで、コードにはない。`Asia/Tokyo` は `BusinessTime.java:17`（`ZoneId.of("Asia/Tokyo")`）の1か所だけ。フロントの日時は `ApplicationList.tsx`・`ApplicationDetail.tsx` とも `formatDateTime` を通している（`shared/formatDateTime.ts` が `timeZone: 'Asia/Tokyo'`）
- [x] T069 [P] 個人情報をログ・例外に出さない決まりを確かめる（R11-1）：(1) `grep -rnE '\blog(ger)?\.|System\.(out|err)|printStackTrace' src/main/java/com/example/cardpayment/cardapplication` が何も出さない、(2) `grep -rn 'new [A-Za-z]*Exception(' src/main/java/com/example/cardpayment/cardapplication` で出た行を全部読み、引数に入力の値（氏名・生年月日・年収・勤務先名・電話番号・担当者名・理由）を入れていない、(3) `grep -rnE 'console\.' frontend/src --include='*.ts' --include='*.tsx' | grep -v '\.test\.'` が何も出さない、(4) `application.properties` に `log-request-details`・`logging.level.org.springframework.web`・アクセスログの設定がない、(5) contracts のメッセージの一覧に、入力を埋め込む文がない。結果をこのタスクの下に記録する
  - 2026-11-25：(1) 何も出ない。(2) 出た12行を全部読んだ。引数は申込番号（`ApplicationNotFoundException`・`StatusConflictException`）、遷移の理由と状態（`StatusTransitionException`）、決まった文（`InputValidationException`・`IllegalArgumentException("否決には理由が要ります")`）だけで、入力の値はない。(3) 何も出ない。(4) どれもない。(5) contracts 4 の `title`・`detail`・`errors[].message` はすべて決まった文
  - 2026-11-25：PR 前のコードレビューで、`*Response` の `toString` が record の既定のままで個人情報が出ることが分かった（守りは (4) の設定だけだった）。`PersonalDataToStringTest` にテストを3つ足して red を確かめてから、`CardApplicationDetailResponse`・`CardApplicationSummaryResponse`・`StatusHistoryResponse` の `toString` を上書きした。research.md R11-1 の4 の対象にも `*Response` を足した
- [x] T070 [P] カード番号と本物の個人情報が入っていないことを確かめる（原則IV）：`git diff main --stat` の全ファイルで、テスト・例の値が research.md R11 の架空の値だけであること、カード番号の形（13〜19桁の数字の並び）がないことを読んで確かめる。結果をこのタスクの下に記録する
  - 2026-11-25：差分の足した行で13桁以上の数字の並びは、入力のあふれを確かめるテストの値（21桁の `123456789012345678901`）だけで、カード番号ではない。氏名・勤務先・担当者名・理由・電話番号の例は「テスト 太郎」「見本 花子」「テスト株式会社」「テスト 担当A」「テスト用の否決理由」「0000000000」など R11 の架空の値だけ。カード番号の入力欄はなく、`ApplicationForm.test.tsx` の「カード番号の入力欄はない」で確かめている
- [x] T071 起動しているアプリ（`spring-boot:run`・`npm run dev`）を止めてから、`./mvnw verify` で、全テストが通り、行・分岐カバレッジがバックエンド・フロントエンドとも90%以上であることを確かめる（原則II）。結果（件数・カバレッジ）をこのタスクの下に記録する。テスト用の JVM が途中で止まったときは、`clean` の前に CLAUDE.md の手順で証拠を残し、人に報告する
  - 2026-11-25（PR 前のレビューの指摘を直したあと）：起動しているアプリがないことを確かめてから実行し、BUILD SUCCESS。テストはバックエンド 976件・フロント 184件で、失敗0件。行・分岐カバレッジは、バックエンド 555/555・188/188、フロント 209/209・111/111（どちらも100%）。新しい除外はない。Spotless・Prettier も通った。JVM は止まらなかった
- [x] T072 [quickstart.md](quickstart.md) の 1〜5（Should を作ったときは 7 も）を上から順に行う。SC-001・SC-002・SC-006 と、画面の #1〜#14 は人が確かめる。結果をこのタスクの下に記録する
  - 2026-11-25：**未完了**（Must の PR の時点）。
    - 5（画面）の #1〜#14 の目視は、ユーザーが済ませた。見た目の Minor 4件が見つかり、Must の PR では直さず、Phase 9 の T076〜T079 に足した。
    - **quickstart 5 の #14（表の横スクロール）は満たさない。** 幅 360px で、変更履歴の表が横にスクロールせず、言葉の途中で折り返す。T079 で直す。
    - 1（verify）は T071 のとおり。3（jar の起動）は、画面の目視のために行っている。
    - **quickstart の 2（Flyway の V2）・4（curl で API）と、SC-006（100件で一覧が1秒以内）は未実施。**
    - SC-001（2分以内に登録）・SC-002（10秒以内に詳細を確かめる）は、目視の中で確かめたかどうかの記録がない。
    - 7 は Should を作っていないので行っていない。
  - 2026-12-01：今の事実に合わせて、済んだことと残ったことを分けた（ユーザーの指示）。**まだ完了ではない**（残ったものがあるため、印は付けない）。
    - 済んだこと：
      - 1（verify）：T071 のとおり。
      - 3（jar の起動）：画面の目視のために行った。
      - 5（画面）の #1〜#14：ユーザーが 2026-11-25 に目視した。#14（表の横スクロール）は、T079 で直したあと、2026-11-25 にユーザーが画面で確かめたので済みとする（Phase 9 の「画面の確認」の記録）
    - 次のスプリントで行う（「次のスプリントで検討」に移した）：quickstart の 2（Flyway の V2）・4（curl で API）と、SC-006（100件で一覧が1秒以内）。
      理由：2026-11-30〜12-01 は、ペアレビューの指摘（FR-023〜FR-026）の取り込みを優先したため
    - 2026-11-25 の記録のまま、扱いをまだ決めていないもの：SC-001（2分以内に登録）・SC-002（10秒以内に詳細を確かめる）を目視の中で確かめたかどうかの記録がない。
      7（Should のキーワード検索とページ分け）は、Should を作ったあと（PR #36）に行った記録が、このタスクの下にない
      （→ 2026-12-01 の EC2 での確認で済んだ。次の記録）
  - 2026-12-01（ユーザーが EC2 で確かめた）：
    - quickstart 7（キーワード検索とページ分け）の #1〜#5：手順どおりに行い、すべて期待どおりだった
    - SC-001：登録の画面を開いてから登録が終わるまで約40秒（目標は2分以内）。満たす
    - SC-002：一覧から詳細を開いて状態が見えるまで1秒かからなかった（目標は10秒以内）。満たす
    - これで、このタスクの中で残っているのは、次のスプリントに移した quickstart の 2・4 と SC-006 だけになった。
      それらは「次のスプリントで検討」に移したので、このスプリントの T072 は完了とする（2026-12-01 にユーザーが決定）
- [x] T073 PR を出す前に、スキル②（pre-pr-check）を使い、結果の一覧を PR の説明文に貼る（CLAUDE.md）。AI の出力を人が確かめた結果は、人が `docs/ai-review-log.md` に記録する
  - 2026-12-02：ユーザーが用意したレビューログ（#113〜#130）を `docs/ai-review-log.md` に反映した。完了の条件を満たしたとユーザーが判断し、印を付けた（ユーザーの指示）
- [x] T074 main に入ったあと、EC2 で quickstart.md 6 を確かめる（Flyway の V2 の適用、日本時間の表示、ログに個人情報がないこと。sprint-plan の Day7 のゴール）→ **判断③**
  - 2026-12-01（ユーザーが EC2 で確かめた）：quickstart 6 を手順どおりに行い、期待どおりだった
    （5 の #3・#7・#12、Flyway の V2 の適用、申込日時が日本時間で出ること、アプリのログに入力した氏名・電話番号が出ないこと）

---

# D. ペアレビューの指摘（2026-11-30）

## Phase 11: 画面の行き来・登録のあと・必須の印（FR-023〜FR-026）

**Purpose**: 2026-11-30 のペアレビューで受けた指摘4つを直す。設計は plan.md「2026-11-30 の追加」と research.md R15・R16。
**変えるのは `frontend/src` だけ。** API・DB・contracts・data-model.md・バックエンドのテストは変えない。

**Independent Test**: quickstart.md 8 の #1〜#13（#8-1・#8-2 を含む）。

**このフェーズで守ること**（「全タスクで守ること」に加えて）

- 各タスクの「**完了の条件**」をすべて満たしたら、チェックを付ける。テストのタスクは、**実装の前に red（失敗）を確かめた**ことを、タスクの下に記録する
- 既存のテストの期待値を変えるのは、下の表のものだけ。変えるときは、確かめる中身を弱めない（比べる値を減らす・あいまいな比べ方にする、をしない）。
  表にないテストの期待値を変える必要が出たら、変えずに作業を止めて、人に報告する
- 色は `styles/tokens.css` の既存の変数だけを使い、`tokens.css` は変えない
- 「申込管理」タブの中のどの戻り方（タブ・「一覧に戻る」）でも、状態の絞り込みとキーワードを保つ。ページ番号は「一覧に戻る」では保ち、タブでは1ページ目に戻す
  （R15-1・R15-2。2026-11-30 にユーザーが決定）。保って戻ったときは、「状態」の選ぶ欄とキーワードの入力欄に保っている条件が出ていることをテストで確かめる（T102・T103）
- FR-026 のテストは、見た目の「*」ではなく、名前（`getByRole('textbox', { name: '氏名（漢字）' })`。「*」も「必須」も入らない）と、
  必須になっていること（`toBeRequired()`）で確かめる。「*」は `aria-hidden="true"` で `<label>` の外に置くので、既存のテストの期待値は変えない（research.md R16-5。2026-11-30 にユーザーが指示）

**既存のテストで期待値を変えるもの（要件が変わったため）**

| テスト | 変える前 | 変えた後 | 理由 | タスク |
|---|---|---|---|---|
| `{fe}/ApplicationPage.test.tsx`「登録が成功すると、その申込の詳細が出る」 | 登録のあと詳細（見出し「申込番号 A00000001」）が開き、`getDetail('A00000001')` を呼ぶ | 登録のあと「申込を登録しました」と3つのボタンが出て、詳細は開かず、`getDetail` を呼ばない。今まで確かめていた「`getDetail` を登録が返した申込番号で呼ぶ」ことは、「申込詳細を見る」を押したときのテストに移して残す | FR-025（登録に成功したら詳細を開く、から、3つから選ぶ、に要件が変わった） | T091 |

### Tests for FR-026 必須の印（US1。先に書き、red を確かめる）

- [x] T087 [US1] 必須の印のテストを `{fe}/ApplicationForm.test.tsx` に足す。既存のテストは変えない（ラベルの文字が変わらないため。research.md R16-5）。
  見た目の「*」（文字の色・位置）では確かめない。足すテスト：
  (1) 名前と必須：文字の5項目が `getByRole('textbox', { name })` で、名前「氏名（漢字）」「氏名（カナ）」「年収（万円）」「勤務先名」「電話番号」のとおりに（一字一句で）見つかり、どれも `toBeRequired()`。
  生年月日は `getByLabelText(/^生年月日/)` で見つけ、`toHaveAccessibleName('生年月日')` と `toBeRequired()`（名前に「*」も「必須」も入らない＝「必須」が2回読まれない）、
  (2) 6項目の入力欄に `required` 属性はない（`not.toHaveAttribute('required')`。R16-5：ブラウザの未入力のチェックで FR-003 の表示を止めないため。`toBeRequired()` は `aria-required` で満たす）、
  (3) 6項目それぞれに、`aria-hidden="true"` の「*」が1つあり、その「*」は `<label>` の中にない（`closest('label')` が null）。`<label>` の文字は項目名だけ（`toHaveTextContent` を一字一句で）、
  (4) 「* は必須項目です」の文があり、文書の順で、ダミーの注意書きより後、最初の入力欄より前にある（`compareDocumentPosition`）、
  (5) 6項目を空のまま「登録する」を押すと、`register` が空の文字列6つで呼ばれる（ブラウザに止められない）。
  **完了の条件**：(1)・(3)・(4) が、今の `ApplicationForm.tsx` で失敗する（red。必須になっていない・「*」がない・説明の文がない）ことを確かめ、記録した。
  (2)・(5) は今も通ることを確かめ、記録した（守るためのテスト）。既存のテストに変更がない（`git diff` で、`ApplicationForm.test.tsx` の変更が足した行だけ）。テストの値は R11 の架空の値だけ
- [x] T088 [P] [US1] `frontend/src/styles/contrast.test.ts` の `PAIRS` に2行を足す：`['--color-error', '--color-surface', TEXT, '登録フォームの必須の印（*）']`・`['--color-text-muted', '--color-surface', TEXT, '登録フォームの「* は必須項目です」']`。
  色の組み合わせはすでに確かめている組と同じなので、書いた時点で通る。
  **完了の条件**：2行を足して `contrast.test.ts` が通る。`styles/tokens.css` に変更がない（`git diff main -- frontend/src/styles/tokens.css` が空）

### Implementation for FR-026

- [x] T089 [US1] `{fe}/ApplicationForm.tsx` の6項目を `<span className="field-label"><label htmlFor>…</label><span className="required-mark" aria-hidden="true">*</span></span>` の形にし、入力欄に `aria-required="true"` を付け、ダミーの注意書き（`.notice`）のすぐ下に `<p className="required-note">* は必須項目です</p>` を出す。
  `frontend/src/index.css` に `.form-field > .field-label`（`grid-column: 1`・`font-weight: bold`。狭い画面の `@media` の中にも足す）・`.required-mark`（`color: var(--color-error)`、ラベルとのすき間 `var(--space-1)`）・`.required-note`（`color: var(--color-text-muted)`、`font-size: var(--font-size-sm)`）を足す。`.form-field > label` の決まりは変えない（research.md R16-5）。
  **完了の条件**：T087・T088 が green。`ApplicationForm.test.tsx`・`ApplicationPage.test.tsx` の既存のテストが、期待値を変えずに green。分割払い・リボ払いのフォームのテストも green のまま。`required` 属性を使っていない（`grep -n 'required[ =}]' {fe}/ApplicationForm.tsx` が `aria-required` の行だけ）。新しい色の変数がない

**T087〜T089 の記録（2026-11-30）**

- T087：5つのテストを足した。実装の前に、(1)「6項目とも必須で、名前には「*」も「必須」も入らない」（`toBeRequired` が偽）・(3)「「*」は読み上げず、ラベルの外にある」（`aria-hidden` の「*」がない）・
  (4)「「* は必須項目です」を…」（文がない）の3件が red になることを確かめた。(2)「required 属性は付けない」・(5)「空のまま登録しても…空の文字列で送る」は、守るためのテストとして今も通ることを確かめた。
  既存のテストは1行も変えていない（`git diff` で消した行が0行）
- T088：`PAIRS` に2行を足し、書いた時点で通った（すでに確かめていた組と同じ色のため）。`tokens.css` に変更はない
- T089：実装したあと、フロントのテストは 25ファイル・286件すべて green。`ApplicationForm.test.tsx`・`ApplicationPage.test.tsx` の既存のテストは、期待値を変えずに通った。
  `required` 属性は使っていない（`grep` で出たのは `aria-required` の行と、そのことを書いたコメントの行だけ）
- 作業の記録：T087 を書いた直後、PostToolUse の hook の vitest が、テストの失敗ではなくワーカーの起動の失敗（`Worker exited unexpectedly`）で止まった。
  同じときに、私が手で別の vitest（`npx vitest`。ローカルではなく npx が取ってきたもので、jsdom がなく失敗した）を動かしていた。
  hook と同じコマンドを動かし直すと落ちずに、想定どおりの red 3件になった。2つの vitest が重なったことが原因とみられる（確定ではない）。以後、vitest は `npx --no-install` か `npm test` で動かす
- 見た目（「*」の色・すき間・360px）は、画面での確認（T100）で人が確かめる

### Tests for FR-025 登録の直後の画面（US1。先に書き、red を確かめる）

- [x] T090 [P] [US1] 登録の直後の画面のテストを `{fe}/RegistrationComplete.test.tsx` に書く（`api.ts` は `vi.mock`）。props は `applicationNumber`・`onRegisterAnother`・`onShowDetail`・`onBackToList`：
  (1) `role="status"` の「申込を登録しました」があり、表示した直後にそこにフォーカスがある（`toHaveFocus`）、`tabIndex` が `-1`、
  (2) 「申込番号 A00000001」が出る、
  (3) 「続けて登録する」「申込詳細を見る」「一覧に戻る」の3つのボタンがあり、押すとそれぞれ `onRegisterAnother`・`onShowDetail('A00000001')`・`onBackToList` を1回だけ呼ぶ、
  (4) 「審査中にする」「決定する」のボタン、「担当者名」の入力欄がない。`register`・`getDetail`・`changeStatus` を呼ばない。
  **完了の条件**：`RegistrationComplete.tsx` がないので失敗する（red）ことを確かめ、記録した
- [x] T091 [US1] 登録のあとの切り替えのテストを `{fe}/ApplicationPage.test.tsx` で直し・足す。上の表のとおり「登録が成功すると、その申込の詳細が出る」を「登録が成功すると「申込を登録しました」と3つのボタンを出し、詳細は開かない」に直す：
  `role="status"` の「申込を登録しました」と3つのボタンが出る、見出し「申込番号 A00000001」・「審査中にする」・「登録する」が出ない、`getDetail` を呼ばない。足すテスト：
  (1) 「申込詳細を見る」を押すと、見出し「申込番号 A00000001」の詳細が出て、`getDetail('A00000001')` を呼ぶ（直す前のテストが確かめていたことを、ここで確かめる）、
  (2) 6項目に入力して登録したあと「続けて登録する」を押すと、登録フォームが出て、6項目の値がすべて空、
  (3) 「一覧に戻る」を押すと一覧が出て、`list` をもう一度呼ぶ（最新の一覧を読む）。
  **完了の条件**：直したテストと (1)〜(3) が、今の `ApplicationPage.tsx` で失敗する（red）ことを確かめ、記録した

### Implementation for FR-025

- [x] T092 [US1] `{fe}/RegistrationComplete.tsx` を作り（research.md R16-4：`.notice` の `role="status"`・`tabIndex={-1}` で表示したときにフォーカス、申込番号、`.form-actions` に3つの `.button-secondary`）、
  `{fe}/ApplicationPage.tsx` の表示に `{ name: 'registered'; applicationNumber }` を足して、登録の成功でこの表示にする。「続けて登録する」は登録フォームを作り直して出す。
  `ApplicationForm` の `onRegistered` の形は変えない。
  **完了の条件**：T090・T091 が green。`ApplicationForm.test.tsx` の (9)「成功したら申込番号を伝える」が、期待値を変えずに green。`ApplicationDetail.test.tsx`・`StatusChangeForm.test.tsx` に変更がない

**T090〜T092 の記録（2026-11-30）**

- T090：`RegistrationComplete.test.tsx` に6つのテストを書き、`RegistrationComplete.tsx` がないので red（import の失敗）になることを確かめた
- T091：上の表のとおり、もとのテストを「登録が成功すると「申込を登録しました」と3つのボタンを出し、詳細は開かない」に直し（理由のコメントをテストの上に書いた）、3つのテストを足した。
  実装の前に4つとも red になることを確かめた。
  - 最初に書いた「一覧に戻る」のテストは、今の実装でも詳細の「一覧に戻る」を押せてしまい、正しくない理由で通っていた。
    「申込を登録しました」が出るのを待ち、そのとき「一覧に戻る」がちょうど1つであること・`getDetail` を呼ばないことを確かめる形に強めて、red にした
  - もとのテストが確かめていた「登録が返した申込番号で詳細を読む（`getDetail('A00000001')`）」は、「「申込詳細を見る」を押すと…」のテストに移して残した（弱めていない）
- T092：`RegistrationComplete.tsx` を作り、`ApplicationPage.tsx` に `registered` の表示を足した。「続けて登録する」は、`ApplicationForm` の `key` を変えて作り直す（6項目が空になる）。
  フロントのテストは 26ファイル・295件すべて green。`ApplicationForm.test.tsx` の (9) は期待値を変えずに green。`ApplicationDetail.test.tsx`・`StatusChangeForm.test.tsx` に変更はない
- 作業の記録：T092 の Edit のさなか（06:56〜06:58）に、私が動かしていない `./mvnw verify` が動いていた（npm のログ：06:56 ごろ `npm ci` で `node_modules` を作り直し、
  06:56:38 `npm run build`・06:56:41 `npm test`・06:57:40 `format:check`・06:57:42 `coverage`）。そのあいだ PostToolUse の hook は、`node_modules/vite/module-runner`・`prettier` が見つからない、で失敗した。
  何が動かしたかは分からない（Stop の hook は同期で動くもので、このときは動いていない）。終わってから、フロントのテストと `format:check` を動かし直して通ることを確かめた

### Tests for FR-024 一覧の条件を保つ（US2。先に書き、red を確かめる）

- [x] T093 [P] [US2] 一覧の条件を受け取る・知らせる・最後のページに直すテストを、新しいファイル `{fe}/ApplicationListQuery.test.tsx` に書く（既存の `ApplicationList.test.tsx`・`ApplicationListSearch.test.tsx` は変えない。`api.ts` は `vi.mock`）：
  (1) `initialQuery={{ status: 'APPLIED', keyword: 'タロウ', page: 2 }}` で表示すると、最初の `list` が `('APPLIED', { keyword: 'タロウ', page: 2 })` で呼ばれ、「状態」の選択が「申込」、キーワードの入力欄が「タロウ」、
  (2) 状態を変える・「検索」を押す・「次へ」を押すたびに、`onQueryChange` が新しい条件（状態とキーワードを変えたときは `page: 1`）で呼ばれる。キーワードを入力しただけ（検索を押す前）では呼ばれない、
  (3) `page: 2` で読み、`items` が空・`totalPages` 1 が返ると、`list` を `page: 1` で読み直し、その行を出す。読み直しの応答を待たせたあいだに「該当する申込はありません」が出ない。`onQueryChange` が `page: 1` で呼ばれる、
  (4) `page: 2` で読み、`items` が空・`totalPages` 0 が返ると、`page: 1` で読み直し、「該当する申込はありません」を出す。そのあと `list` をそれ以上呼ばない（くり返さない）、
  (5) `items` が空で `totalPages` がない応答（Should を外したときの形）では、読み直さない、
  (6) 1ページ目（`totalPages` 2）を出したあと、「次へ」で読んだ2ページ目が `items` 空・`totalPages` 1 だと、1ページ目を読み直して行を出し、「該当する申込はありません」にならない
  （「次のスプリントで検討」の Minor 4。research.md R16-3）。
  **完了の条件**：(1)〜(4)・(6) が、今の `ApplicationList.tsx` で失敗する（red）ことを確かめ、記録した。(5) は今も通ることを確かめた。テストの値は R11 の架空の値だけ
- [x] T094 [US2] 一覧に戻ったときに条件を保つテストを `{fe}/ApplicationPage.test.tsx` に足す（spec US2-10・US2-11・US2-14）：
  (1) 状態を「審査中」にし、キーワード「タロウ」で検索し、「次へ」で2ページ目にしてから1件の詳細を開き、「一覧に戻る」を押すと、`list` が `('UNDER_REVIEW', { keyword: 'タロウ', page: 2 })` で**もう一度**呼ばれ（最新を読む）、
  ページの切り替えに「2 / 2 ページ」が出る（欄に出る条件の表示は T102 で確かめるので、ここでは確かめない。2026-11-30、analyze の D2 から分けた）、
  (2) 状態を絞り込んでから「新規登録」→ 登録フォームの上の「一覧に戻る」で、同じ条件の一覧（R15-2）、
  (3) 状態を絞り込んでから「新規登録」→ 登録 →「一覧に戻る」（T092 の画面）で、同じ条件の一覧（R15-2）。
  **完了の条件**：(1)〜(3) が、今の `ApplicationPage.tsx` で失敗する（red）ことを確かめ、記録した
- [x] T102 [US2] 条件を保って「一覧に戻る」で戻ったとき、保っている条件が画面に出ていることのテストを `{fe}/ApplicationPage.test.tsx` に足す
  （spec FR-024・US2-14。登録したばかりの申込が絞り込みで見えないとき、担当者が理由に気づけるように。2026-11-30 にユーザーが指示。番号は最後の続き）。
  「状態」の選ぶ欄は、値ではなく画面に出る文字で `toHaveDisplayValue('承認')` のように、キーワードの入力欄は `toHaveValue('タロウ')` で確かめる：
  (1) 状態「承認」・キーワード「タロウ」で絞り込んでから「新規登録」→ 登録（`register` は `A00000002` を返す）→ 登録の直後の画面の「一覧に戻る」を押すと、
  `list` が `('APPROVED', { keyword: 'タロウ', page: 1 })` で呼ばれ、その応答（`A00000002` を含まない承認の1件）の表が出る。`A00000002` のボタンは出ない。
  「状態」の欄に「承認」、キーワードの欄に「タロウ」が出ている、
  (2) (1) と同じ条件で「新規登録」→ 登録フォームの上の「一覧に戻る」で、「状態」の欄に「承認」、キーワードの欄に「タロウ」が出ている、
  (3) (1) と同じ条件で1件の詳細を開き →「一覧に戻る」で、「状態」の欄に「承認」、キーワードの欄に「タロウ」が出ている、
  (4) キーワードの欄に「ハナコ」と入力して「検索」を押さずに詳細を開き、「一覧に戻る」を押すと、キーワードの欄は最後に検索した「タロウ」（R16-2。表の中身と欄の表示が合う）。
  **完了の条件**：(1)〜(4) が、今の `ApplicationPage.tsx` で失敗する（red。戻ると「すべて」・空のキーワードになる）ことを確かめ、記録した。テストの値は R11 の架空の値だけ

### Implementation for FR-024

- [x] T095 [US2] `{fe}/ApplicationList.tsx` に、省略できる prop `initialQuery`・`onQueryChange` と、最後のページに直す処理を足す（research.md R16-2・R16-3。条件の型 `ListQuery` は `{fe}/types.ts`）。
  `{fe}/ApplicationPage.tsx` で条件を覚え、一覧を出すときに `initialQuery` として渡す。キーワードの入力欄には、最後に検索したキーワードを入れる。
  **完了の条件**：T093・T094・T102 が green。`ApplicationList.test.tsx`・`ApplicationListSearch.test.tsx` に変更がなく（`git diff main` で確かめる）green。API の呼び方（`list(status, { keyword, page })`）と `{fe}/api.ts`・バックエンドに変更がない。
  T093 の (6) が green になったので、「次のスプリントで検討」の Minor 4 に「T095 で直した」と記録した

**T093〜T095・T102 の記録（2026-11-30）**

- T093：`ApplicationListQuery.test.tsx` に6つのテストを書いた。実装の前に (1)〜(4)・(6) の5件が red（`initialQuery` を使わず、最後のページに直さない）になり、
  (5)（ページの数がない応答では読み直さない）は今も通ることを確かめた
- T094・T102：`ApplicationPage.test.tsx` に、T094 の3件と T102 の4件を足した。実装の前に7件とも red になることを確かめた（戻ると「すべて」・空のキーワード・1ページ目になる）。
  T102 (1) は、状態「承認」・キーワード「タロウ」で登録し、一覧に `A00000002` が出ないこと、欄に「承認」「タロウ」が出ていることを確かめる
- T095：`ApplicationList.tsx` の条件を1つの `ListQuery`（`types.ts`）にまとめ、`initialQuery`・`onQueryChange` を足した。
  `items` が空で、ページの数があり、`page > max(totalPages, 1)` のときは、最後のページを読み直す（そのあいだは表示を変えない）。`ApplicationPage.tsx` で条件を覚える。
  フロントのテストは 27ファイル・308件すべて green。`ApplicationList.test.tsx`・`ApplicationListSearch.test.tsx`・`api.ts`・バックエンドに変更はない
- 「次のスプリントで検討」の Minor 4 に、T095 で直したことを書いた

### Tests for FR-023 タブで一覧に戻る（US2。先に書き、red を確かめる）

- [x] T096 [US2] タブのテストを `frontend/src/App.test.tsx` に足す（`ApplicationPage` は差し替えず本物を使う。差し替えるのは `{fe}/api.ts` だけ。既存のテストは変えない）。
  タブで戻ったときは、状態とキーワードを保ち、ページだけ1ページ目に戻す（R15-1・R16-1。2026-11-30 にユーザーが決定）：
  (1) 一覧から詳細を開き、選んでいる「申込管理」タブを押すと、一覧（「状態」の選択）が出て、タブの `aria-selected` は true のまま、フォーカスはタブにある（spec US2-8）、
  (2) 「新規登録」で6項目のいくつかに入力し、タブを押すと、`window.confirm` を呼ばずに一覧が出る。押した**直後**（`findBy` で待たずに）に「登録する」のボタンがない（前の画面を一度も描かない。R16-1）。もう一度「新規登録」を開くと、6項目が空（US2-9）、
  (3) 状態を「審査中」・キーワード「タロウ」で絞り込み、「次へ」で2ページ目にしてから詳細を開き、タブを押すと、`list` が `('UNDER_REVIEW', { keyword: 'タロウ', page: 1 })` で**もう一度**呼ばれ、
  1ページ目が出る（US2-13）。続けて1件の詳細を開いて「一覧に戻る」を押すと、`page: 1` で呼ばれる（覚えている条件のページも1に戻っている。R16-1）、
  (4) 一覧の2ページ目を出しているときにタブを押すと、`list` を同じ状態・キーワードの `page: 1` でもう一度呼ぶ。キーワードの入力欄に入力して検索していない文字は、最後に検索したキーワードに戻る（R16-1）、
  (5) 状態を絞り込んでから「分割払い」のタブに切り替え、「申込管理」に戻ると、「状態」が「すべて」（今までと同じ。US2-15）、
  (6) 「分割払い」のタブで入力してから、選んでいる「分割払い」のタブをもう一度押しても、入力が残る（ほかのタブの動きを変えていないことを守る）、
  (7) 状態を「審査中」で絞り込んでから「新規登録」→ 登録し、登録の直後の画面（T092）で選んでいる「申込管理」タブを押すと、「申込を登録しました」が消えて一覧が出て、
  `list` が `('UNDER_REVIEW', { keyword: '', page: 1 })` で**もう一度**呼ばれる（FR-023 の「下層の画面」、R15-1）。
  **完了の条件**：(1)〜(4)・(7) が、今の `App.tsx` で失敗する（red）ことを確かめ、記録した。(5)・(6) は今も通ることを確かめ、記録した
- [x] T103 [US2] タブで戻ったとき、保っている条件が画面に出ていることのテストを `frontend/src/App.test.tsx` に足す（spec FR-024・US2-13。2026-11-30 にユーザーが指示。番号は最後の続き）。
  T102 と同じく、「状態」の欄は `toHaveDisplayValue`、キーワードの欄は `toHaveValue` で確かめる：
  (1) 状態「承認」・キーワード「タロウ」で絞り込んでから「新規登録」→ 登録（`A00000002`）→ 登録の直後の画面で、選んでいる「申込管理」タブを押すと、
  表に `A00000002` のボタンは出ず、「状態」の欄に「承認」、キーワードの欄に「タロウ」が出ている、
  (2) 同じ条件で詳細を開いてタブを押したとき、登録フォームを開いてタブを押したときも、「状態」の欄に「承認」、キーワードの欄に「タロウ」が出ている、
  (3) 1ページ目に戻ったことが画面で分かる（ページの切り替えに「1 / 2 ページ」が出る）。
  **完了の条件**：(1)〜(3) が、今の `App.tsx` で失敗する（red）ことを確かめ、記録した。テストの値は R11 の架空の値だけ

### Implementation for FR-023

- [x] T097 [US2] `frontend/src/App.tsx` に数 `applicationBackToList` を持ち、選んでいる「申込管理」タブが押されたら1増やして、`ApplicationPage` の prop `backToListSignal` で渡す。
  `{fe}/ApplicationPage.tsx` は、この数が変わったら（描画の中で前の値と比べる。`useEffect` は使わない。R16-1）、表示を一覧にし、覚えた条件の `page` だけを 1 にして、一覧を作り直す
  （状態とキーワードは保つ）。`ApplicationPage` の `key` は変えない。
  **完了の条件**：T096・T103 が green。T102 も green のまま。`App.test.tsx` の既存のテストが、期待値を変えずに green。分割払い・リボ払いのタブを押したときの動きは変わらない（T096 の (6)）

**T096・T103・T097 の記録（2026-11-30）**

- T096・T103：`App.test.tsx` の最後に `describe('選んでいる「申込管理」タブを押したとき')` を足し、T096 の7件と T103 の3件を書いた（既存の10件は変えていない）。
  実装の前に、T096 の (1)〜(4)・(7) と T103 の (1)〜(3) の8件が red、T096 の (5)・(6) の2件は通ることを確かめた
- T096 (6) は、最初 `toHaveValue('100000')` と書いたが、利用金額の欄は欄から離れたときに桁区切りに整える（`InstallmentForm` の `onBlur`、今までの動き）ため、
  `'100,000'` を期待する形に直した。足したばかりのテストの書き方の誤りで、既存のテストの期待値は変えていない
- T097：`App.tsx` に `applicationBackToList` と `selectTab` を足し、`ApplicationPage` に `backToListSignal` を渡す。`ApplicationPage` は描画の中で前の値（`seenSignal`）と比べ、
  一覧にして、覚えた条件の `page` を 1 にする。一覧を出しているときにも読み直し、検索していない入力を戻すため、`ApplicationList` に `key={listKey}` を付けて作り直す
  （`ApplicationPage` の `key` は変えていない）。フロントのテストは 27ファイル・318件すべて green

### Polish（Phase 11）

- [x] T098 起動しているアプリ（`spring-boot:run`・`npm run dev`）を止めてから `./mvnw verify` を行う。
  **完了の条件**：BUILD SUCCESS。テストの失敗が0件。フロントの行・分岐カバレッジが90%以上（2026-11-25 は100%。下がったときは、どの行かを記録する）。新しい除外がない。Spotless・Prettier が通る。結果（件数・カバレッジ）をこのタスクの下に記録した。
  テスト用の JVM が途中で止まったときは、`clean` の前に CLAUDE.md の手順で証拠を残し、人に報告する（このタスクは完了にしない）

  **記録（2026-11-30 17:10 ごろ、`c796caa` の上で `./mvnw --batch-mode verify`）**：動かす前に、`spring-boot:run`・`npm run dev`・ほかの maven が動いていないことを `pgrep` で確かめた。
  BUILD SUCCESS。バックエンド 1003件（失敗・エラー 0）、行 668/669（残る1行は、今までと同じ `CardApplicationService.list` の1行）、分岐 206/206。
  フロント 27ファイル・318件すべて green、文 298/298・分岐 181/181（100%）。Spotless・Prettier（`format:check`）が通る。
  `pom.xml`・`frontend/vite.config.ts`・`frontend/package.json` は main から変えておらず、新しい除外はない。JVM は止まらなかった
- [x] T099 [P] 決まりを `grep` などで確かめる：(1) `git diff main --stat` に `src/main`・`src/test`・`contracts/`・`data-model.md`・`styles/tokens.css` がない、(2) `grep -rnE 'console\.' frontend/src --include='*.ts' --include='*.tsx' | grep -v '\.test\.'` が何も出さない、(3) 足したテストの値が R11 の架空の値だけで、カード番号の形（13〜19桁の数字の並び）がない。
  **完了の条件**：(1)〜(3) の結果をこのタスクの下に記録した

  **記録（2026-11-30）**：
  (1) `git diff main --stat`（19ファイル）に `src/main`・`src/test`・`contracts/`・`data-model.md`・`styles/tokens.css` はない。
  (2) テスト以外の `frontend/src` に `console.` はない。
  (3) 足したテスト（`App.test.tsx`・`ApplicationForm.test.tsx`・`ApplicationListQuery.test.tsx`・`ApplicationPage.test.tsx`・`RegistrationComplete.test.tsx`・`contrast.test.ts`）の足した行に、
  13〜19桁の数字の並びも、4桁ずつ区切った数字もない。使った値は「テスト 太郎」「テスト　タロウ」「テスト株式会社」`0000000000`（R11 のとおり）と、キーワードの「タロウ」「ハナコ」
  （R11 の架空の名前の一部）、生年月日 `1990-04-01`・日時 `2026-11-25T01:30:00Z`（main の既存のテストで使っている値と同じ）だけ
- [x] T100 [quickstart.md](quickstart.md) の 8 の #1〜#13（#8-1・#8-2 を含む）と、5 の #3（変えた行）・#13・#14 を、人が画面で行う。
  **完了の条件**：人が確かめた結果をこのタスクの下に記録した。見た目（「*」の色・すき間・360px）で直すものが見つかったら、新しいタスクとして足し、直すかどうかは人が決める

  **記録（2026-12-01、ユーザーが画面で確かめた）**：quickstart.md 8 の手順は、すべて期待どおりだった（FR-023〜FR-026）。見た目で直すものの報告はなく、新しいタスクは足していない。
  5 の #3・#13・#14 の結果は、ユーザーの報告に個別には書かれていない（AI が渡した手順の一覧では、8 の手順と一緒に並べていた）。
  確かめている途中で、一覧の読み込みに失敗したときに検索の欄が消えて見えたが、古いタブに残っていた前の版だったとユーザーが判断した（今日の変更の不具合ではない。テストがない点は「次のスプリントで検討」の Minor 9）
- [x] T101 PR を出す前に、スキル②（pre-pr-check）を使う（CLAUDE.md）。
  **完了の条件**：結果の一覧を PR の説明文に貼った。AI の出力を人が確かめた結果は、人が `docs/ai-review-log.md` に記録する
  - 2026-12-02：ユーザーが用意したレビューログ（#113〜#130）を `docs/ai-review-log.md` に反映した。完了の条件を満たしたとユーザーが判断し、印を付けた（ユーザーの指示）

**Checkpoint**: quickstart.md 8 がすべて通る。spec の US1-4〜US1-8・US2-8〜US2-15 を満たす。

---

# E. 承認・否決のあとの差し戻し（2026-12-01）

## Phase 12: User Story 3 - 承認・否決を審査中に差し戻し、選び直す（FR-027〜FR-032）(Priority: P3・Must)

**Purpose**: 相手のメンバーの要望で、承認・否決を確定したあとに、理由を入力して「審査中」に差し戻し、そこから選び直せるようにする。
設計は plan.md「2026-12-01 の追加」、research.md R17〜R21、data-model.md 8、contracts 7、[ADR 0013](../../docs/adr/0013-承認・否決のあとの差し戻し.md)。
ブランチ `feature/decision-correction`。

**Independent Test**: quickstart.md 9（DB・API・画面の #1〜#9）。spec の US3-7・US3-9〜US3-16 を満たす。

**このフェーズで守ること**（「全タスクで守ること」に加えて）

- 各タスクの「**完了の条件**」をすべて満たしたら、チェックを付ける。テストのタスクは、**実装の前に red（失敗）を確かめた**ことを、タスクの下に記録する
- **2つの操作を分ける**（spec FR-032。2026-12-01 にユーザーが決定）：`status-changes`（`changeStatus`）では、承認・否決の申込を `UNDER_REVIEW` を含むどの状態にも変えない。
  `corrections`（`correct`）は、承認・否決の申込だけを受け付け、申込・審査中は断る。どちらもドメインと API のテストで確かめる
- 変更履歴は**足すだけ**。差し戻しても、それまでの行（否決の理由を含む）を書き換えない・消さない（FR-028）。テストでは、差し戻しの前の行が、差し戻しのあとも同じ値で返ることを確かめる
- **DB の変更は `V3__status_history_correction_reason.sql` だけ**。`V1__init.sql`・`V2__card_application.sql` は変えない（ADR 0011。`git diff main` で確かめる）
- 差し戻しの理由も個人情報として扱う（research.md R11-1）。ログ・例外のメッセージ・`toString` に出さない
- テストの値は R11 の架空の値だけ。差し戻しでは、担当者名「テスト 担当C」「テスト 担当D」、差し戻しの理由「テスト用の差し戻し理由」を足して使う
- 確認には、ブラウザのポップアップ（`window.confirm`）を使わない（FR-031）。テストでも `window.confirm` を呼ばないことを確かめる
- 既存のテストの期待値を変えるのは、下の表のものだけ。変えるときは、確かめる中身を弱めない。表にないテストの期待値を変える必要が出たら、変えずに作業を止めて、人に報告する。
  `StatusHistoryEntry`・`StatusHistoryResponse` の引数が1つ増えるので、それらを作っているテストのコードに `null` を足すのはよい（確かめる中身は変えない）

**既存のテストで期待値を変えるもの（要件が変わったため）**

| テスト | 変える前 | 変えた後 | 理由 | タスク |
|---|---|---|---|---|
| `{test}/{ca}/domain/ApplicationStatusTest.java` の `isFinal` のテスト | `isFinal()` | `isDecided()`（真偽の期待値は同じ） | R19（2026-12-01 にユーザーが決定） | T106 |
| `{test}/{ca}/domain/CardApplicationTest.java` の16通りの表 | 承認・否決から → `ALREADY_DECIDED`（8行） | `CORRECTION_REQUIRED`（8行。`UNDER_REVIEW` への2行を含む） | FR-015・FR-032、R19 | T107 |
| `{test}/{ca}/web/CardApplicationApiTest.java`「審査が終わった申込の状態は変えられない」 | 400「審査が終わった申込の状態は変えられません」 | 400「承認・否決を変えるときは、先に「審査中」に差し戻してください」（テストの名前も直す） | US3-7、contracts 4 | T115 |
| `{fe}/StatusChangeForm.test.tsx`「%s のときはフォームの代わりにメッセージを出す」 | 承認・否決で「審査が終わった申込の状態は変えられません」、ボタン・担当者名の欄がない | 差し戻しの欄（担当者名・差し戻しの理由・「差し戻す」）が出る。ラジオボタン（承認・否決）と「決定する」は出ない | FR-027、R18 | T121 |
| `{fe}/ApplicationDetail.test.tsx`「変更履歴を API の順（古い順）で表に出す」 | 列「否決の理由」、セルは理由だけ | 列「理由」、否決の行のセルは「否決：テスト用の否決理由」 | FR-018、R20 | T120 |
| `{fe}/ApplicationDetail.test.tsx` の、状態が「承認」になったあとに「審査が終わった申込の状態は変えられません」を待つ2つのテスト（409 で読み直す、読み直せなかった知らせを消す） | 「審査が終わった申込の状態は変えられません」が出る | 「差し戻す」のボタンが出る（承認になったことを、差し戻しの欄が出たことで確かめる。ほかの期待値は変えない） | FR-027、R18 | T120 |

### Tests for 差し戻し：DB（先に書き、red を確かめる）

- [X] T104 [US3] V3 のテストを `{test}/{ca}/repository/SchemaMigrationTest.java` に足す（`JdbcClient` で SQL を直接実行。既存のテストは変えない）：
  (1) `flyway_schema_history` に version `3`・`success = true` の行がある、
  (2) 差し戻しの行（`from_status` が `'APPROVED'`・`'REJECTED'`、`to_status = 'UNDER_REVIEW'`）で `correction_reason` が NULL の `INSERT` は `DataIntegrityViolationException`、
  (3) 差し戻しでない行（`APPLIED → UNDER_REVIEW`、`UNDER_REVIEW → APPROVED`、`UNDER_REVIEW → REJECTED`（`rejection_reason` あり））に `correction_reason` がある `INSERT` は失敗する、
  (4) 差し戻しの行に `correction_reason` と `rejection_reason` の両方がある `INSERT` は失敗する（V2 の制約）、
  (5) 差し戻しの行に `correction_reason` が500文字（「𠮷」のような4バイトの文字を含む）は入り、501文字は失敗する（`varchar(500)`）、
  (6) 差し戻しでない行で `correction_reason` が NULL のものは、今までどおり入る。
  **完了の条件**：(1)〜(5) が、V3 がないので失敗する（red）ことを確かめ、記録した。(6) は今も通ることを確かめた。「FlywayがV2を当てている」など既存のテストに変更がない（`git diff` で足した行だけ）

### Implementation for 差し戻し：DB

- [X] T105 [US3] `src/main/resources/db/migration/V3__status_history_correction_reason.sql` を作る（data-model.md 8.1 のとおり）：
  `ALTER TABLE card_application_status_history ADD COLUMN correction_reason varchar(500);` と、
  `ALTER TABLE card_application_status_history ADD CHECK (((from_status IN ('APPROVED', 'REJECTED')) AND to_status = 'UNDER_REVIEW') = (correction_reason IS NOT NULL));`。
  各文に日本語のコメント（何のための列・制約か、ADR 0013・research.md R19）を付ける。
  **完了の条件**：T104 が green。`git diff main -- src/main/resources/db/migration/V1__init.sql src/main/resources/db/migration/V2__card_application.sql` が空。
  DB を使う既存のテスト（`CardApplicationRepositoryTest`・`CardApplicationApiTest` など）が、期待値を変えずに green

**T104・T105 の記録（2026-12-02）**

- T104：`SchemaMigrationTest` に10件（パラメーターを含めて11通り）を足した。既存の16件は変えていない（`git diff` で消した行が0行）。
  V3 の前に、(1)〜(5) の9通りが red になることを確かめた（V3 の行がない `EmptyResultDataAccessException`、列がない `BadSqlGrammarException`）。
  (6)「差し戻しでない履歴は差し戻しの理由を指定しなくても今までどおり入る」は今も通ることを確かめた
- T105：V3 を作った。`SchemaMigrationTest` 25件、`CardApplicationRepositoryTest`・`CardApplicationSearchRepositoryTest`・`CardApplicationApiTest`・`ConcurrentStatusChangeTest`・
  `DatabaseErrorDetailTest` が、期待値を変えずにすべて green。`git diff main` で V1・V2 に変更がない

### Tests for 差し戻し：ドメイン（先に書き、red を確かめる）

- [X] T106 [P] [US3] `{test}/{ca}/domain/ApplicationStatusTest.java` の `isFinal()` の4つの確かめを `isDecided()` に直す（上の表。真偽の期待値は変えない：申込・審査中は false、承認・否決は true）。
  **完了の条件**：`isDecided` がないのでコンパイルに失敗する（red）ことを確かめ、記録した。ほかのテストに変更がない
- [X] T107 [US3] `{test}/{ca}/domain/CardApplicationTest.java`（Spring も DB も使わない）を直し・足す（data-model.md 8.2）：
  (1) 16通りの表のうち、承認・否決から の8行の理由を `CORRECTION_REQUIRED` に直す（上の表。`APPROVED → UNDER_REVIEW`・`REJECTED → UNDER_REVIEW` を含む＝ FR-032 の「`changeStatus` では審査中に戻さない」）。ほかの8行は変えない、
  (2) `correct("テスト 担当C", "テスト用の差し戻し理由", now)` が、`APPROVED`・`REJECTED` の申込から、状態が `UNDER_REVIEW`・`updatedAt` が `now`・`version` は変えない申込と、
  `fromStatus` が元の状態・`toStatus = UNDER_REVIEW`・`staffName`・`changedAt = now`・`correctionReason` が渡した理由・`rejectionReason` が null の履歴の行を返す（2通り）、
  (3) `APPLIED`・`UNDER_REVIEW` の申込の `correct(…)` は `StatusTransitionException`（理由 `NOT_DECIDED`）（2通り。FR-032）、
  (4) `correct` の理由が null なら `IllegalArgumentException`（入力チェックで先に止めるので、コードの誤り）、
  (5) `correct` を呼んでも元の `CardApplication` は変わらない、
  (6) `NOT_DECIDED`・`CORRECTION_REQUIRED` の例外のメッセージに、担当者名・理由が含まれない（R11-1）、
  (7) `changeStatus` で作る履歴の行（3通りの許される変更）の `correctionReason` は null。
  **完了の条件**：(1)〜(7) が、今のコードで失敗する（red。`CORRECTION_REQUIRED`・`NOT_DECIDED`・`correct`・`correctionReason` がないのでコンパイルの失敗）ことを確かめ、記録した。テストの値は R11 と上の架空の値だけ
- [X] T108 [P] [US3] `{test}/{ca}/PersonalDataToStringTest.java` に足す（R11-1 の4）：`correctionReason` を入れた `StatusHistoryEntry` の `toString` に、
  担当者名「テスト 担当C」と理由「テスト用の差し戻し理由」が含まれない。
  ここでは `StatusHistoryEntry` の分だけを書く（`CorrectionRequest`・`ValidCorrection` は T110、`StatusHistoryResponse` は T117 で書く。
  まだない型を使うと、テスト全体がコンパイルできず、ほかのテストを動かせなくなるため。analyze の F1）。
  **完了の条件**：`StatusHistoryEntry` に `correctionReason` がないのでコンパイルに失敗する（red）ことを確かめ、記録した

### Implementation for 差し戻し：ドメイン

- [X] T109 [US3] ドメインを変える（data-model.md 8.2・8.5、research.md R19）：
  `{main}/{ca}/domain/ApplicationStatus.java` の `isFinal()` を `isDecided()` に名前を変える（`canChangeTo` は変えない）。
  `{main}/{ca}/domain/StatusTransitionException.java` の理由を `{ REVIEW_REQUIRED_FIRST, CORRECTION_REQUIRED, NOT_ALLOWED, NOT_DECIDED }` にする（`ALREADY_DECIDED` は名前を変える）。
  `{main}/{ca}/domain/StatusHistoryEntry.java` に `String correctionReason`（差し戻しの行だけ。ほかは null）を最後の引数として足し、`toString` には出さない。
  `{main}/{ca}/domain/CardApplication.java` に `StatusChange correct(String staffName, String correctionReason, Instant now)` を足す（承認・否決でなければ `NOT_DECIDED`、理由が null なら `IllegalArgumentException`）。
  `changeStatus` は判定の順番を変えず、承認・否決のときの理由を `CORRECTION_REQUIRED` にする。
  `StatusHistoryEntry` を作っている本番のコード（`CardApplicationRepository`・`CardApplicationDetailResponse`）とテストのコードは、ここでは `correctionReason` に null を渡す形にだけ直す（読み書きは T114）。
  `CardApplicationController` の `transitionMessage` は、`CORRECTION_REQUIRED` にはまだ今の文（「審査が終わった申込の状態は変えられません」。T118 で新しい文に変える）を、
  `NOT_DECIDED` には contracts 7 の文「差し戻せるのは、承認・否決の申込だけです」を当てる（`switch` を網羅にする。`status-changes` から `NOT_DECIDED` が出ることはない。analyze の U1）。
  **完了の条件**：T106・T107・T108 が green。ほかの既存のテストが、上の表のもの以外は期待値を変えずに green（`./mvnw test` で確かめる。
  `CardApplicationApiTest` の「審査が終わった申込の状態は変えられない」も、この時点では今の文のまま green）

**T106〜T109 の記録（2026-12-02）**

- T106・T107・T108：テストを書いた（T106 は `isFinal` → `isDecided` と名前の変更だけ。T107 は16通りの表の8行を `CORRECTION_REQUIRED` に直し、
  `changeStatus` の履歴に差し戻しの理由がない3通りと、`correct` の7通り（成功2・`NOT_DECIDED` 2・理由が null・元の申込が変わらない）を足した。T108 は1件）。
- red の確かめ方（記録）：`./mvnw test-compile` は「Nothing to compile - all classes are up to date」で通ってしまった。エディターの Java の拡張機能が、
  ソースを直した1秒後に、コンパイルできないテストの .class（「Unresolved compilation problems」を投げる形）を `target/test-classes` に書いていたため（とみられる。確定ではない）。
  `target/test-classes` を消してやり直そうとした `rm -rf` は、PreToolUse の hook で止められたので、作業を止めてユーザーに報告した。
  そのあと Stop の hook の `./mvnw verify`（`target/verify-on-stop.log`、00:38）で、エラーが今回足した3クラスだけ
  （`PersonalDataToStringTest` 1件・`ApplicationStatusTest` 1件・`CardApplicationTest` 29件。どれも `isDecided`・`correct`・`NOT_DECIDED`・`correctionReason`・
  6引数の `StatusHistoryEntry` がないこと）であることを確かめ、これを red とした
- T109：実装した。`changeStatus` と `correct` の「状態と更新日時だけを変えた申込」は `withStatus` にまとめた。`CardApplicationRepository` の `findHistory`・
  テスト（`PersonalDataToStringTest`・`CardApplicationRepositoryTest`）の `StatusHistoryEntry` には、差し戻しの理由に `null` を渡す形にだけ直した（確かめる中身は変えていない）。
  `transitionMessage` は、`CORRECTION_REQUIRED` に今の文、`NOT_DECIDED` に contracts 7 の文を当てた。
  `./mvnw test` でバックエンド 1023件すべて green（`CardApplicationApiTest` の「審査が終わった申込の状態は変えられない」も今の文のまま green）

### 差し戻し：入力チェック（テスト → 実装の1組）

テストと実装を1組ずつ進める（analyze の F2）。まだない型・メソッドを使うテストを書いたまま次のテストに進むと、テスト全体がコンパイルできず、
次のテストの red を正しい理由で確かめられないため。

- [X] T110 [US3] 差し戻しの入力チェックのテストを、新しいファイル `{test}/{ca}/web/CorrectionInputValidatorTest.java` に書く（DB も Spring も使わない。data-model.md 8.3、contracts 7 のメッセージを一字一句で）。
  あわせて `{test}/{ca}/PersonalDataToStringTest.java` に、`CorrectionRequest`・`ValidCorrection` の `toString` に担当者名「テスト 担当C」と理由「テスト用の差し戻し理由」が含まれないことを足す（analyze の F1。T108 から移した）：
  (1) 正しい入力で `ValidCorrection(staffName, correctionReason, version)` を返し、前後の空白（全角スペースを含む）を取り除いた値になる、
  (2) `staffName` が未入力・空白だけ →「担当者名を入力してください」、50文字ちょうど（4バイトの文字を含む）は通り、51文字 →「担当者名は50文字以内で入力してください」、
  (3) `correctionReason` が未入力・空白だけ（全角スペースだけを含む）→「差し戻しの理由を入力してください」、500文字ちょうど（4バイトの文字を含む）は通り、501文字 →「差し戻しの理由は500文字以内で入力してください」、
  (4) `version` が未入力・半角数字でない・`int` に収まらない →「画面を開き直してから、もう一度操作してください」（`StatusChangeInputValidatorTest` の version の場合と同じ値で）、
  (5) 3項目とも誤りのとき、`errors` が `staffName` → `correctionReason` → `version` の順に3件（一度に返す。R17）、
  (6) 誤りのメッセージ（例外のメッセージを含む）に、入力した担当者名・理由が含まれない（R11-1）。
  **完了の条件**：型がないのでコンパイルに失敗する（red）ことを確かめ、記録した
- [X] T111 [US3] `{main}/{ca}/web/CorrectionRequest.java`（record。`staffName`・`correctionReason`・`version` の3つの文字列。JSON の数値も文字列として受ける。`toString` に担当者名・理由を出さない）、
  `{main}/{ca}/web/ValidCorrection.java`（record。`String staffName`・`String correctionReason`・`int version`。`toString` は `version` だけ）、
  `{main}/{ca}/web/CorrectionInputValidator.java`（`@Component`。`staffName` の上限は50、`correctionReason` の上限は500、文字数はコードポイント、`version` の読み方は `StatusChangeInputValidator` と同じ。
  共通にできる部分（担当者名・version の確かめ）は、重ねて書かずに1か所にまとめる）を作る。
  **完了の条件**：T110 が green（`PersonalDataToStringTest` の足した分を含む）。`StatusChangeInputValidatorTest` が期待値を変えずに green。バックエンドのテストがすべて green

**T110・T111 の記録（2026-12-02）**

- T110：`CorrectionInputValidatorTest` を書いた（22通り）。`PersonalDataToStringTest` に `CorrectionRequest`・`ValidCorrection` の2件を足した。
  `./mvnw test` が COMPILATION ERROR（`CorrectionInputValidator`・`CorrectionRequest`・`ValidCorrection` がない）になることを確かめ、red とした
  （新しいファイルなので、今回は Maven がコンパイルし直した）
- T111：3つの型を作った。担当者名・version・文字数の数え方は、新しいクラス `{main}/{ca}/web/OperationInputRules.java`（パッケージの中だけで使う）にまとめ、
  `StatusChangeInputValidator` からも使う形に直した（重ねて書かない）。`CorrectionInputValidatorTest` 22件・`StatusChangeInputValidatorTest` 35件（期待値は変えていない）・
  `PersonalDataToStringTest` 10件を含め、バックエンド 1047件すべて green

### 差し戻し：リポジトリ・サービス（テスト → 実装の1組）

- [X] T112 [US3] `{test}/{ca}/repository/CardApplicationRepositoryTest.java` に足す（Testcontainers。`@BeforeEach` で `CardApplicationTables.clear`）：
  (1) `correctionReason` のある差し戻しの行を `insertHistory` で入れると、`findHistory` が同じ `correctionReason` を返す、
  (2) 差し戻しでない行の `correctionReason` は null で返る、
  (3) 「申込→審査中」「審査中→否決」「否決→審査中」「審査中→承認」の4行を入れると、`findHistory` が4行を入れた順（`changed_at`・`id` の古い順）に返し、2行目の `rejectionReason` は入れたときと同じ値。
  **完了の条件**：(1)・(3) が、`correction_reason` を読み書きしていないので失敗する（red）ことを確かめ、記録した。(2) は通ることを確かめた
- [X] T113 [US3] `{test}/{ca}/service/CardApplicationServiceTest.java` に `correct` のテストを足す（今の `changeStatus` のテストと同じ書き方で。既存のテストは変えない）：
  (1) 申込がない → `ApplicationNotFoundException`、
  (2) 読んだ `version` と送られた `version` が違う → `StatusConflictException`、状態の `UPDATE` も履歴の `INSERT` もしない、
  (3) `UPDATE … WHERE version = ?` が0行 → `StatusConflictException`、履歴の `INSERT` をしない（トランザクションが戻る）、
  (4) 申込・審査中の申込 → `StatusTransitionException`（`NOT_DECIDED`）、何も保存しない、
  (5) 承認の申込 → 状態 `UNDER_REVIEW` で `UPDATE` し、差し戻しの履歴を1行 `INSERT` し、変更後の詳細を返す。
  **完了の条件**：`correct` がないので失敗する（red。コンパイルの失敗）ことを確かめ、記録した。T112 の red は、T113 を書く前に確かめておく
- [X] T114 [US3] `{main}/{ca}/repository/CardApplicationRepository.java` の `insertHistory` の `INSERT` と `findHistory` の `SELECT` に `correction_reason` を足す。
  `{main}/{ca}/service/CardApplicationService.java` に `CardApplicationDetail correct(String applicationNumber, String staffName, String correctionReason, int version)` を足す
  （`@Transactional`。読む → 404 → version → `CardApplication.correct` → `updateStatus` が0行なら 409 → `insertHistory` → 詳細を返す）。
  `changeStatus` と共通の流れ（読む・version・`updateStatus`・`insertHistory`・詳細）は1つの private メソッドにまとめ、ドメインの呼び出しだけを渡す（research.md R19）。
  **完了の条件**：T112・T113 が green。`CardApplicationServiceTest` の既存の `changeStatus` のテストが、期待値を変えずに green。バックエンドのテストがすべて green

**T112〜T114 の記録（2026-12-02）**

- T112：3件を足した。(1)・(3) が、`correction_reason` を書かないので V3 の CHECK に反して `DataIntegrityViolationException` になる（red）ことを確かめた。(2) は通った
- T113：`correct` のテストを6通り（(4) は申込・審査中の2通り）足した。既存の3件は変えず、スタブに `updatedTo`・`updatedExpectedVersion` を記録する形だけを足した
  （`underReview` は、新しい `in(status, version)` を使う形にした）。red は、エディターが先に書いた .class のため Maven はコンパイルし直さず、
  9件すべてが「Unresolved compilation problems」（`correct` がない）のエラーになることで確かめた
- T114：`insertHistory`・`findHistory` に `correction_reason` を足した。`CardApplicationService` は、読む・版・保存・履歴・詳細の流れを private の `apply` にまとめ、
  `changeStatus` と `correct` はドメインの呼び出しだけを渡す形にした（`UPDATE` の状態は、ドメインが返した変更後の申込の状態を使う）。
  `CardApplicationServiceTest` 9件・`CardApplicationRepositoryTest` 19件を含め、バックエンド 1056件すべて green

### Tests for 差し戻し：API（先に書き、red を確かめる）

- [X] T115 [US3] `{test}/{ca}/web/CardApplicationApiTest.java` に、`POST /api/card-applications/{n}/corrections` のテストを足し、既存の1つを直す（Testcontainers。データは登録と状態の変更の API で作る。contracts 7 の文を一字一句で）：
  (1) 否決の申込（`version` 2）に正しい入力 → 200。`status` が `UNDER_REVIEW`、`version` 3、`history` が3行で、3行目が `REJECTED → UNDER_REVIEW`・担当者名・`correctionReason`・`rejectionReason` null。
  1・2行目は差し戻しの前の `GET` の結果と同じ値（2行目の否決の理由が残る。FR-028）、
  (2) 承認の申込でも 200（`APPROVED → UNDER_REVIEW`。US3-9）、
  (3) 差し戻したあと `status-changes` で `REJECTED` に選び直すと 200、`history` が4行で、古い順に「申込→審査中」「審査中→承認」「承認→審査中」「審査中→否決」（US3-13・FR-030）、
  (4) 3項目とも誤り → 400、`errors` が `staffName` → `correctionReason` → `version` の順に3件（一度に返す）。状態・履歴・`version` が変わらない（US3-11・US3-12）、
  (5) **申込・審査中の申込** → 400、`errors` が `[{ field: "status", message: "差し戻せるのは、承認・否決の申込だけです" }]`。状態・履歴・`version` が変わらない（FR-032・US3-16。2通り）、
  (6) **承認・否決の申込に `status-changes` で `toStatus: "UNDER_REVIEW"`** → 400、`toStatus` に「承認・否決を変えるときは、先に「審査中」に差し戻してください」。状態・履歴・`version` が変わらない（FR-032・US3-7。2通り）、
  (7) 古い `version` → 409（`title`・`detail` は contracts の共通の文）、何も変わらない（FR-029）。
  ほかの担当者が先に差し戻して選び直したあと（`version` が2つ進んだあと）に、元の `version` で差し戻しても 409（research.md R21）、
  (8) ない申込番号 → 404、本文が JSON として読めない → 400（`errors` なし）、
  (9) `GET` の詳細で、差し戻しでない行の `correctionReason` が `null` で返る（項目がある）、
  (10) 上の表のとおり、既存の「審査が終わった申込の状態は変えられない」の期待値を新しい文に直し、テストの名前も今の要件に合わせる（確かめる中身は弱めない）、
  (11) 2回差し戻す：登録した申込を「審査中」→「承認」→ 差し戻し →「否決」→ 差し戻し →「承認」と変えると、`history` が6行で、古い順に
  「申込→審査中」「審査中→承認」「承認→審査中」「審査中→否決」「否決→審査中」「審査中→承認」。
  2回目の差し戻しのあとの1〜4行目は、2回目の差し戻しの前の `GET` の結果と同じ値（前の行が変わらない。4行目の否決の理由も残る。spec のエッジケース、FR-028。analyze の C1）。
  **完了の条件**：(1)〜(11) が、今のコードで失敗する（red。API がない・文が違う）ことを確かめ、記録した。ほかの既存のテストに変更がない
- [X] T116 [P] [US3] `{test}/{ca}/web/ConcurrentStatusChangeTest.java` に、同じ承認の申込に同じ `version` で2つのスレッドが同時に差し戻すテストを足す（今の同時の変更のテストと同じ書き方）：
  片方だけが 200、もう片方は 409。履歴は1行だけ増える（差し戻しの行が1つ）。`version` は1だけ増える（FR-029・US3-14）。
  **完了の条件**：API がないので失敗する（red）ことを確かめ、記録した。既存のテストに変更がない

- [X] T117 [US3] `{test}/{ca}/PersonalDataToStringTest.java` に、`correctionReason` を入れた `StatusHistoryResponse` の `toString` に、担当者名「テスト 担当C」と理由「テスト用の差し戻し理由」が含まれないことを足す
  （analyze の F1。T108 から移した。T115・T116 の red を確かめたあとに書く。先に書くと、テスト全体がコンパイルできず、T115・T116 を動かせないため）。
  **完了の条件**：`StatusHistoryResponse` に `correctionReason` がないのでコンパイルに失敗する（red）ことを確かめ、記録した

### Implementation for 差し戻し：API

- [X] T118 [US3] `{main}/{ca}/web/CardApplicationController.java` に `POST /{applicationNumber}/corrections` を足す（`CorrectionInputValidator` → `service.correct`）。
  `corrections` の経路の `StatusTransitionException`（`NOT_DECIDED`）は `InputValidationException(List.of(new FieldError("status", "差し戻せるのは、承認・否決の申込だけです")))` に変える。
  `transitionMessage` の `CORRECTION_REQUIRED` を「承認・否決を変えるときは、先に「審査中」に差し戻してください」にする。
  `{main}/{ca}/web/StatusHistoryResponse.java` に `correctionReason` を足し、`CardApplicationDetailResponse` で詰める。404・409 は今の `ApiExceptionHandler` のまま（変えない）。
  **完了の条件**：T115・T116・T117 がすべて green。バックエンドのテストがすべて green（`./mvnw test`）。`ApiExceptionHandler` に変更がない

**T115〜T118 の記録（2026-12-02）**

- T115：(1)〜(9)・(11) を12件のテストにし（(5) は申込・審査中の2件、(7) は古い版・選び直したあとの元の版の2件）、(6)・(10) は既存の2件
  （「審査が終わった申込の状態は変えられない」「否決した申込も状態は変えられない」）の期待値を新しい文に直し、名前を
  「承認した申込は状態の変更では審査中に戻せず差し戻しを促す」「否決した申込も状態の変更では審査中に戻せず差し戻しを促す」に変えた（状態・版・履歴が変わらないことの確かめはそのまま）。
  前の行が変わらないことは、差し戻しの前の `GET` の `history` と、あとの `history` の先頭の行を、JSON の値として丸ごと比べて確かめる。
  red：41件のうち、足した・直した14件がすべて失敗（API がない・文が違う）し、ほかの27件は通ることを確かめた
- T116：同時に差し戻すテストを `@RepeatedTest(5)` で足した（承認は API で先に済ませる）。`send` は、URI を受け取る形を足し、既存のテストの呼び方は変えていない。
  red：足した5回がすべて失敗し、既存の5回は通ることを確かめた
- T117：1件を足し、既存の `rejectedHistory` の引数に `null` を足した。red：`StatusHistoryResponse` の引数の数が合わず、COMPILATION ERROR になることを確かめた
- T118：実装した。`CardApplicationApiTest` 41件・`ConcurrentStatusChangeTest` 10件・`PersonalDataToStringTest` 11件を含め、バックエンド 1074件すべて green。
  `ApiExceptionHandler`（`common/` の下）に変更がないことを `git diff main` で確かめた

### Tests for 差し戻し：画面（先に書き、red を確かめる）

- [X] T119 [P] [US3] `{fe}/api.test.ts` に `correct` のテストを足す（今の `changeStatus` のテストと同じ書き方。`fetch` を差し替える）：
  (1) `POST /api/card-applications/A00000001/corrections` に、本文 `{ staffName, correctionReason, version }` を JSON で送る、
  (2) 200 → `success`、400 → `inputError`（`errors` の `field` は `staffName`・`correctionReason`・`version`・`status`）、404 → `notFound`、409 → `conflict`（`title`・`detail`）。
  **完了の条件**：`correct` がないので失敗する（red）ことを確かめ、記録した
- [X] T120 [P] [US3] `{fe}/ApplicationDetail.test.tsx` の変更履歴の表のテストを直し・足す（R20）：
  上の表のとおり、「変更履歴を API の順（古い順）で表に出す」の列名を `['変更日時', '変更前 → 変更後', '担当者名', '理由']`、否決の行のセルを「否決：テスト用の否決理由」に直し、
  (1) 差し戻しの行（`REJECTED → UNDER_REVIEW`、`correctionReason`「テスト用の差し戻し理由」）のセルが「差し戻し：テスト用の差し戻し理由」、ほかの行は空、
  (2) 4行の履歴が API の順に出る、を足す。
  あわせて、上の表のとおり、状態が「承認」になったあとに「審査が終わった申込の状態は変えられません」を待っていた2つのテストを、「差し戻す」のボタンが出るのを待つ形に直す（ほかの期待値は変えない）。
  テストのデータの `StatusHistory` には `correctionReason: null` を足す。
  **完了の条件**：直したテストと (1)・(2) が、今の `ApplicationDetail.tsx` で失敗する（red）ことを確かめ、記録した
- [X] T121 [US3] 差し戻しのフォームのテストを、新しいファイル `{fe}/CorrectionForm.test.tsx` に書き、`{fe}/StatusChangeForm.test.tsx` の1つを直す（`api.ts` は `vi.mock`。R18 案A。props は `detail`・`onChanged`・`onConflict`）：
  (1) 「承認」「否決」の詳細で、担当者名・差し戻しの理由（`textarea`）の欄と「差し戻す」のボタンが出る。ラジオボタンと「決定する」は出ない、
  (2) 入力して「差し戻す」を押すと、`correct` を**呼ばず**、同じ欄の中に「この申込を「審査中」に差し戻します。元の承認の履歴は消えずに残ります。」（否決のときは「元の否決の履歴」）と、
  「差し戻しを確定する」「やめる」のボタンが出る。確認の文にフォーカスがある。確認のあいだ、担当者名・理由の欄は変えられない（`readOnly` か `disabled`）。`window.confirm` を呼ばない（`vi.spyOn(window, 'confirm')`）、
  (3) 「やめる」を押すと、確認が消え、`correct` を呼ばず、入力は残り、「差し戻す」にフォーカスが戻る（US3-15）、
  (4) 「差し戻しを確定する」を押すと、`correct('A00000001', { staffName, correctionReason, version: '2' })` を1回だけ呼び、押しているあいだはボタンを押せない。
  成功したら `onChanged` に結果を渡す。【2026-12-02 に変更】この欄の中には知らせを出さない（成功するとこの欄は外れ、「審査中に変更しました」は外側の `StatusChangeForm` が出してフォーカスを移す。PR 前の確認での指摘1）、
  (5) 400 のとき、確認を閉じて入力に戻り、`staffName`・`correctionReason` の誤りをそれぞれの欄の下に一度に出す（`aria-invalid`・`aria-describedby` は今の状態の変更のフォームと同じ）。`status`・`version` の誤りはフォームの上に出す、
  (6) 409 のとき、【2026-12-02 に変更】`title` と `detail` を `onConflict(title, detail)` で外に渡し、この欄の中には出さない。
  外側の `StatusChangeForm` が、読み直して欄が入れ替わっても消えない場所に `role="alert"` で出す（spec FR-029。T126 の画面の確認での指摘）。入力した担当者名と理由は残る、
  (7) 予期しないエラーのとき、「状態を変えられませんでした。もう一度お試しください」、
  (8) 空のまま「差し戻す」→「差し戻しを確定する」でも、API に空の文字列で送る（入力のチェックはサーバーだけ。R1）。
  `StatusChangeForm.test.tsx` は、上の表のとおり「%s のときはフォームの代わりにメッセージを出す」を、「%s のときは差し戻しの欄を出す」（担当者名・差し戻しの理由・「差し戻す」が出る。ラジオボタン・「決定する」・「審査中にする」は出ない）に直す。
  **完了の条件**：(1)〜(8) と直したテストが、`CorrectionForm.tsx` がない・今の `StatusChangeForm.tsx` なので失敗する（red）ことを確かめ、記録した。テストの値は R11 と上の架空の値だけ

### Implementation for 差し戻し：画面

- [X] T122 [US3] `{fe}/types.ts` の `StatusHistory` に `correctionReason: string | null` を、差し戻しのリクエストの型 `CorrectionRequest`（`staffName`・`correctionReason`・`version` の文字列）と項目名の型 `CorrectionField`（`staffName`・`correctionReason`・`version`・`status`）を足す。
  `{fe}/api.ts` に `correct(applicationNumber, request)` を足す（今の `call`・`postJson` を使う）。
  `{fe}/ApplicationDetail.tsx` の履歴の列を「理由」にし、否決の行は「否決：…」、差し戻しの行は「差し戻し：…」、ほかは空を出す。
  **完了の条件**：T119 と、T120 のうち変更履歴の表の分が green。`api.test.ts` の既存のテストが期待値を変えずに green
- [X] T123 [US3] `{fe}/CorrectionForm.tsx` を作り（R18 案A：入力 →「差し戻す」→ 同じ欄の中の確認 →「差し戻しを確定する」「やめる」。成功の知らせとフォーカスは T085 と同じ形、409・400・予期しないエラーの表示は `StatusChangeForm` と同じ形）、
  `{fe}/StatusChangeForm.tsx` で、承認・否決のとき（`nextActions` が空のとき）に「審査が終わった申込の状態は変えられません」の代わりに `CorrectionForm` を出す。
  `{fe}/statusLabels.ts` の `NEXT_ACTIONS` は変えない（差し戻しは状態の変更の操作ではないため。FR-032）。
  確認の枠に今の部品（`.notice`・`.form-actions`・`.button`・`.button-secondary`）で足りなければ、`frontend/src/index.css` に1つだけ足し、色は `tokens.css` の既存の変数だけを使う（足したら `styles/contrast.test.ts` の `PAIRS` にも足す）。
  **完了の条件**：T120・T121 がすべて green。フロントのテストがすべて green。`window.confirm` を使っていない（`grep -rn 'confirm(' frontend/src --include='*.tsx' | grep -v '\.test\.'` が何も出さない）。`styles/tokens.css` に変更がない

**T119〜T123 の記録（2026-12-02）**

- T119：`correct` のテストを5件足した。red：5件すべて `correct is not a function` で失敗
- T120：表のテスト1件を直し（列「理由」、否決の行は「否決：…」）、2件を足した（差し戻しの行、4行）。表のセルを読む部分は `rowsOf` にまとめた。
  「承認」になったあとを待つ2件は、「差し戻す」のボタンが出るのを待つ形に直した（ほかの期待値は変えていない）。データの `StatusHistory` に `correctionReason: null` を足した。
  `api` の `vi.mock` に `correct` を足した。red：直した・足した5件がすべて失敗し、ほかの9件は通った
- T121：`CorrectionForm.test.tsx` を書いた（(1)〜(8) を13件。(1)・(2) は承認・否決の2通り、確認のあいだ欄を変えられないこと、版・状態のエラーをフォームの上に出すことを1件ずつ）。
  `StatusChangeForm.test.tsx` の1件を、表のとおり「%s のときは差し戻しの欄を出す」に直した。red：`CorrectionForm` がなくテストファイルを読み込めないこと、`StatusChangeForm` の2件が失敗することを確かめた
- T122：型・`correct`・履歴の「理由」の列（`reasonOf`）を足した。T119 と、T120 のうち表の3件が green。`api.test.ts` の既存のテストも green
- T123：`CorrectionForm.tsx` を作った。確認の枠は今の部品（`.notice`・`.stack`・`.form-actions`・`.button`・`.button-secondary`）で足りたので、`index.css` は変えていない。
  確認のあいだは、担当者名・理由の欄を `readOnly` にした。`StatusChangeForm` は、承認・否決のときに `CorrectionForm` を出す。差し戻すと詳細が審査中になり `CorrectionForm` は消えるので、
  「審査中に変更しました」の知らせとフォーカスは、`StatusChangeForm` の今の知らせ（`changedTo`）で出す形にした。
  フロントのテスト 337件すべて green、`tsc --noEmit` も通った。`window.confirm` を使っていない（grep で何も出ない）。`styles/tokens.css` に変更がない

### Polish（Phase 12）

- [X] T124 起動しているアプリ（`spring-boot:run`・`npm run dev`）を止めてから `./mvnw verify` を行う。
  **完了の条件**：BUILD SUCCESS。テストの失敗が0件。バックエンド・フロントの行・分岐カバレッジが90%以上（下がったときは、どの行かを記録する）。新しい除外がない。Spotless・Prettier が通る。
  結果（件数・カバレッジ）をこのタスクの下に記録した。テスト用の JVM が途中で止まったときは、`clean` の前に CLAUDE.md の手順で証拠を残し、人に報告する（このタスクは完了にしない）
- [X] T125 [P] 決まりを `grep` などで確かめる：(1) `git diff main -- src/main/resources/db/migration/V1__init.sql src/main/resources/db/migration/V2__card_application.sql` が空、
  (2) テスト以外の `frontend/src` に `console.` と `window.confirm` がない、(3) 足した本番のコードに `log.` がなく、例外のメッセージ（`new …Exception(` の引数）に担当者名・理由を入れていない（R11-1）、
  (4) 足したテストの値が R11 と「テスト 担当C」「テスト 担当D」「テスト用の差し戻し理由」だけで、カード番号の形（13〜19桁の数字の並び）がない、
  (5) 本番のコードで `status-changes` の経路から `correct` を呼んでいない、`corrections` の経路から `changeStatus` を呼んでいない（FR-032）。
  **完了の条件**：(1)〜(5) の結果をこのタスクの下に記録した
**T124・T125 の記録（2026-12-02）**

- T124：起動しているアプリがないことを確かめてから `./mvnw verify` を行い、BUILD SUCCESS（03:03 UTC）。
  - テスト：バックエンド 1074件、フロント 338件。失敗は0件
  - カバレッジ：バックエンドは行 99.86%（721/722）、分岐 100%（217/217）。届いていない1行は、前から記録している `CardApplicationService.list`（「次のスプリントで検討」の Minor 7）だけ。
    フロントは行・分岐とも 100%（「No files with missing coverage」）
  - 1回目の verify では、フロントの `StatusChangeForm.tsx` の 156〜158 行（差し戻しが成功したときに、このフォームの知らせ「審査中に変更しました」を出す部分）にテストがなく、行が 99.15% だった。
    `ApplicationDetail.test.tsx` に「差し戻しが成功すると、審査中の詳細に置き換え、…選び直せる」を足し、`setChangedTo` を一時的に外すと失敗する（`role="status"` が見つからない）ことを確かめてから、元に戻した
  - `pom.xml`・vitest の設定に、新しい除外はない。Spotless・Prettier は通った
- T125：
  - (1) `git diff main` で V1・V2 の差分は空
  - (2) テスト以外の `frontend/src` に、`console.` と `confirm(` はない
  - (3) 足した本番のコードに `log.`・`Logger` はない。足した例外は、`StatusTransitionException`（理由と状態だけ）、`IllegalArgumentException("差し戻しには理由が要ります")`、
    `InputValidationException`（決まった文だけ）で、担当者名・理由を入れていない
  - (4) 足したテストの名前と理由の値は「テスト 担当A〜D」「テスト用の否決理由」「テスト用の差し戻し理由」。ほかに、同時の差し戻しのテストで2人の理由を見分けるための「テスト用の差し戻し理由A」「…B」と、
    空白を取り除くテストの前後に空白を付けた値がある。13〜19桁の数字の並びに当たるのは、`CorrectionInputValidatorTest` の version の誤りの値「123456789012345678901」（21桁）だけ。
    これは `StatusChangeInputValidatorTest` と同じ値で、カード番号の形ではない
  - (5) `CardApplicationController` で、`status-changes` の経路は `service.changeStatus` だけ、`corrections` の経路は `service.correct` だけを呼ぶ

- [X] T126 [quickstart.md](quickstart.md) の 9（DB・API・画面の #1〜#9）を、人が行う。
  **完了の条件**：人が確かめた結果をこのタスクの下に記録した。見た目（確認の枠・360px）で直すものが見つかったら、新しいタスクとして足し、直すかどうかは人が決める

**T126 の途中で見つかったものと直したもの（2026-12-02）**

- #7 の指摘（ユーザー）：あとから差し戻した方に「ほかの担当者が先に状態を変えました」が出るが、詳細を読み直して「審査中」になると、差し戻しの欄とともにメッセージがすぐ消える。
  何が起きたか見落とすおそれがある。逆の向き（審査中で承認して 409 → 読み直して差し戻しの欄に入れ替わる）は、画面では問題なかった
- 原因：差し戻しの 409 のメッセージを、差し戻しの欄（`CorrectionForm`）の中に出していたため、欄が入れ替わると一緒に消えていた。
  状態の変更の 409 は、入れ替わらない外側（`StatusChangeForm` の見出しの下）に出していたので、逆の向きは消えなかった
- 直し方（ユーザーが決定）：spec FR-029 に「409 のメッセージは、読み直して欄が入れ替わっても、次に操作するまで出したままにする（入れ替わらない場所に出す）」を、
  2026-12-02 の画面の確認での指摘として足した。`CorrectionForm` は 409 の `title`・`detail` を `onConflict(title, detail)` で外に渡し、自分では出さない。
  `StatusChangeForm` がそれを今の 409 と同じ場所に出し、次に操作する（差し戻しを確定する、は `onSubmit` で知らせる）まで残す
- テスト（TDD）：`ApplicationDetail.test.tsx` に3件を足した。
  (a) 差し戻しで 409 → 読み直して状態の変更の欄に入れ替わったあともメッセージが見え、次に「決定する」を送ると消える：直す前は red（`role="alert"` が見つからない）
  (b) 逆の向きでメッセージが見える：直す前から green（守るためのテスト）
  (c) (b) のあと、差し戻しの欄で次に差し戻しを送ると前の 409 のメッセージが消える：直す前は red（残ったまま）
  `CorrectionForm.test.tsx` の (6)「409 のとき title と detail を出す」は、この直し方に合わせて「外に渡し、この欄の中には出さない」に変えた（ユーザーの指示による変更）。
  あわせて「確定を押したら送る前に外に知らせる」を足した（直す前は red）。フロント 342件すべて green
- 画面の確認の結果（ユーザー、2026-12-02）：quickstart.md 9 の画面の #1〜#9 は、すべて期待どおりだった。
  #7 は、`aa61a32` の直しのあと、jar を作り直してアプリを起動し直したうえで、409 のメッセージが読み直しのあとも残ることを確かめた
  （最初は古い jar で見ていたため、直っていないように見えた）。見た目（確認の枠・360px）で直すものはなかった。T126 を完了にした
- [x] T127 PR を出す前に、スキル②（pre-pr-check）を使う（CLAUDE.md）。main に入ってデプロイしたあと、EC2 で Flyway の V3 が当たったこと（起動のログ）と、quickstart.md 9 の画面の #1・#2・#4 を確かめる。
  **完了の条件**：pre-pr-check の結果の一覧を PR の説明文に貼った。EC2 で確かめた結果をこのタスクの下に記録した。AI の出力を人が確かめた結果は、人が `docs/ai-review-log.md` に記録する

**T127 の1回目の pre-pr-check（2026-12-02）で見つけたものと直したもの**

- 1回目の結果：失敗0。要確認は、コミットしていない tasks.md の変更（ユーザーが頼んだ記録。`a88a047` でコミットした）と、レビューの Minor 5件。
  analyze は CRITICAL 0・HIGH 0・MEDIUM 1・LOW 2。直し方はユーザーが決めた
- 指摘1：`CorrectionForm` の「審査中に変更しました」の知らせとそこへのフォーカスは、画面では出ない（成功するとこの欄が外れ、外側の `StatusChangeForm` が知らせを出す）ので消した。
  `CorrectionForm.test.tsx` の (4) は、ユーザーの指示で期待を「詳細を外に渡し、この欄の中には知らせを出さない」に変えた（変える前は red）
- 指摘2：V3 の CHECK 制約に `status_history_correction_reason_check` の名前を付けた（main に入る前なので V3 を直した。ADR 0011）。
  `SchemaMigrationTest` に名前を確かめるテストを足した（直す前は red：制約が見つからない）。
  V3 を当てたことのある手元の DB は、Flyway の checksum が合わなくなる。そのときは手元の DB を作り直す
- 指摘3：差し戻しの API に、`version` を JSON の数値で送っても 200 になるテストを足した（守るためのテスト。足したときから green）
- 指摘4：409 のあと読み直して欄が入れ替わったら、409 のメッセージ（`tabIndex={-1}`）にフォーカスを移すようにした。状態の変更と差し戻しの両方で同じ。
  入れ替わらないときは、今までどおり押したボタンに戻す。`ApplicationDetail.test.tsx` に3件を足した（入れ替わる2件は直す前は red、入れ替わらない1件は守るためのテストで直す前から green）
- 指摘5：ADR 0013 と data-model.md の古い名前は書き換えず、「2026-12-02 から `isDecided`・`CORRECTION_REQUIRED`」の注記を足した
- analyze の MEDIUM（T121 の (4)・(6) の説明）と LOW（quickstart.md の「許されない変更」の例の文）を、今の動きに合わせて直した。
  LOW（T073・T101 の印）は、ユーザーがレビューログを書いたあとに印を付けるので触っていない
- 2回目の pre-pr-check（`25bfcaa`）：失敗0。analyze は CRITICAL 0・HIGH 0・MEDIUM 0・LOW 1（T073・T101）。コードレビューは Critical 0・Important 0・Minor 4。
  Minor 1（V3 を直す前の V3 を当てた手元の DB は起動できなくなる）は、quickstart.md の 9 に手元の DB を作り直す手順を書いた（人が手で行う。EC2 では使わない）。
  Minor 2〜4 は直さず、「次のスプリントで検討」の Minor 13〜15 に記録した（ユーザーが決定）
- EC2 の確認（ユーザー、2026-12-02）：main に入ってデプロイしたあと、EC2 で Flyway の履歴に V3 があること、
  CHECK 制約に名前（`status_history_correction_reason_check`）が付いていることを確かめ、差し戻しを試した（`docs/ai-review-log.md` の #130）。
  完了の条件を満たしたとユーザーが判断し、T127 を完了にした（2026-12-02）

**Checkpoint**: quickstart.md 9 がすべて通る。spec の US3-7・US3-9〜US3-16、FR-027〜FR-032、SC-004 を満たす。

---

## Dependencies & Execution Order

### フェーズの依存

- **まとまり A**
  - **Phase 1（DB と共通の部品）**：すぐ始められる。A・B・C のすべての前提（B は API の形だけに依存するので、厳密には Phase 1 を待たなくてもよい）
  - **US1（Phase 2）**：Phase 1 のあと
  - **US2（Phase 3）**：US1 のあと（`CardApplicationRepository`・`CardApplicationRepositoryTest`・`CardApplicationApiTest`・`CardApplicationController` に足すため。テストのデータも登録の API で作る）
  - **US3（Phase 4）**：US2 のあと（詳細の `history` を読むため。同じファイルに足すため）
- **まとまり B**
  - **Phase 5（タブと部品）**：A に依存しない（API は `vi.mock`）。sprint-plan どおり A のあとに進めるのを基本にする
  - **US1〜US3（Phase 6〜8）**：Phase 5 のあと、この順に（`ApplicationPage.tsx`・`ApplicationDetail.tsx` に足すため）
- **まとまり C（Phase 9）**：Phase 1〜8 がすべて終わってから。T072（quickstart）の Must の部分も終わってからが望ましい
- **Polish（Phase 10）**：Must（と、作ったときは Should）のあと
- **まとまり D（Phase 11、2026-11-30）**：Phase 1〜9 のあと（main に入っている）。中の順番：
  - FR-026（T087〜T089）と FR-025（T090〜T092）は、互いに依存しない。T087 は `ApplicationForm.test.tsx` だけに足すが、T089 と同じ `ApplicationForm.tsx` を対象にするので、tasks の順に進める
  - [P] を付けたもの（T088・T090・T093・T099）は、それぞれ別のファイルで、ほかの終わっていないタスクに依存せずに書ける。
    T096・T103 は登録の直後の画面（T092）を使うので、[P] を付けていない
  - FR-024（T093〜T095・T102）は T092 のあと（T094 の (3)・T102 の (1) が登録の直後の画面を使うため）。T094 と T102 は同じ `ApplicationPage.test.tsx` に足すので、順に進める。T095 は T093・T094・T102 の red を確かめてから
  - FR-023（T096・T103・T097）は T095 のあと（タブで戻ったとき、T095 で覚えた条件を使うため。R15-1）。T097 は T096・T103 の red を確かめてから
  - Polish（T098〜T101）は T097 のあと。T099 は T098 と並行できる
- **まとまり E（Phase 12、2026-12-01）**：Phase 1〜11 のあと（main に入っている）。中の順番：
  - **テストと実装を1組ずつ進める**（analyze の F1・F2。2026-12-02 に直した）。Java はテストのファイルが1つでもコンパイルできないとテスト全体が動かないので、
    まだない型・メソッドを使うテストを書いたまま、次の組のテストに進まない：
    1. DB：T104（red）→ T105
    2. ドメイン：T106・T107・T108（red）→ T109
    3. 入力チェック：T110（red）→ T111
    4. リポジトリ・サービス：T112・T113（red）→ T114
    5. API：T115・T116（red。どちらもコンパイルは通り、API がないことで失敗する）→ T117（red）→ T118
    6. 画面：T119・T120・T121（red）→ T122 → T123
    7. Polish：T124〜T127
  - ドメイン（T109）は、`StatusHistoryEntry` の引数を変えるので、リポジトリ・サービス・API より先に終える
  - 画面（T119〜T123）は API を `vi.mock` するので、厳密にはバックエンドを待たなくてもよい。ただし contracts 7 の形を確かめながら進めるため、T118 のあとを基本にする
  - [P] を付けたもの（T106・T108・T116・T119・T120・T125）は、それぞれ別のファイルで、同じ組のほかのタスクを待たずに書ける。
    T107 は T106 と並行できるが、`CardApplicationTest` の表を直すので、T109 の前に red を確かめる

### ストーリーの中の順番

- テスト（red を確かめる）→ 型（コンパイルの red を確かめてから）→ 実装（green）→ 整える（refactor）
- バックエンド：ドメイン → 入力チェック（web）→ リポジトリ → サービス → 例外の変換 → Controller
- フロント：部品 → 画面全体

### 並行して進められるもの

- Phase 1：T004（時刻）・T006（テストの時計）・T007（DB のエラー）・T009（状態）は、T002・T003 と並行できる
- US1（A）：テストの T011・T012・T013 は並行できる。T014・T015 は DB を使うので、T003 のあと
- US3（A）：テストの T028・T029・T030・T031 は並行できる（T028 と T009 は同じファイルだが、T009 は Phase 1 で終わっている）
- Phase 5：T042〜T045 は並行できる
- US1〜US3（B）：各フェーズのテスト（T049・T050、T053・T054、T057・T058）は並行できる
- Phase 9：T061・T062・T063 は並行できる
- Phase 10：T067〜T070 は並行できる

---

## Parallel Example: User Story 1（まとまり A）

```bash
# US1 のテストを並行して書く（それぞれ red を確かめる）：
Task: "登録の入力チェックのテストを {test}/cardapplication/web/CardApplicationInputValidatorTest.java に書く"
Task: "申込日がずれないことのテストを {test}/cardapplication/web/CardApplicationInputValidatorTimeZoneTest.java に書く"
Task: "toString のテストを {test}/cardapplication/PersonalDataToStringTest.java に書く"
```

## Parallel Example: User Story 3（まとまり A）

```bash
# 遷移のルール・入力チェック・サービスのテストを並行して書く（どれも DB を使わない）：
Task: "遷移の16通りのテストを {test}/cardapplication/domain/CardApplicationTest.java に書く"
Task: "状態の変更の入力チェックのテストを {test}/cardapplication/web/StatusChangeInputValidatorTest.java に書く"
Task: "保存の時点でぶつかった場合のテストを {test}/cardapplication/service/CardApplicationServiceTest.java に書く"
```

---

## Implementation Strategy

### MVP を先に（US1 だけ）

1. Phase 1：DB と共通の部品（`./mvnw verify` が通ることを確かめる）
2. Phase 2：US1 のバックエンド
3. **止めて確かめる**：curl で登録と入力エラーを確かめる（quickstart.md 4）
4. Phase 5・6：タブと US1 の画面

### 少しずつ届ける（sprint-plan の Day7）

1. 午前：まとまり A（Phase 1〜4）→ curl で quickstart.md 4 を確かめる
2. 午後：まとまり B（Phase 5〜8）→ 画面で quickstart.md 5 を確かめる
3. Polish（T067〜T073）→ PR → EC2 で確かめる → **判断③**
4. 時間があれば：まとまり C（Phase 9）を別の PR で

### 遅れたとき（sprint-plan「遅れたときに削る順番」）

1. まとまり C（Phase 9、Should）を外す。Must のコードは変えない
2. それでも足りなければ、画面を一覧と状態の変更だけにする：Phase 6（登録の画面）を後回しにし、登録は curl で行う。後回しにしたことを、このファイルに記録する

---

## Notes

- [P] のタスクは、別のファイルで、依存がない
- [Story] のラベルで、どのストーリーのタスクかを追える
- テストは、実装の前に失敗することを確かめる（原則I）。バグの修正も、再現するテストを先に書く
- hook や権限の設定で止められたときは、別の書き方で回避せず、作業を止めて人に報告する（CLAUDE.md）
- コミットと push は、git hooks（lefthook・Claude Code の hooks）の確認を通す（[ADR 0008](../../docs/adr/0008-品質の多層防御.md)）
- V2 のマイグレーションは、main に入ってデプロイされたら書き換えない（直すときは V3）
- Phase 12 で V3 を足す。V3 も、main に入ってデプロイされたら書き換えない（直すときは V4）
