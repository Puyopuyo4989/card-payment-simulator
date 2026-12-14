---
description: "申込の一覧の、状態ごとの件数と自分の担当の絞り込みのタスク一覧"
---

# タスク：申込の一覧の、状態ごとの件数と自分の担当の絞り込み

**Input**: `specs/005-application-list-overview/` の設計文書

**Prerequisites**: [plan.md](plan.md)、[spec.md](spec.md)、[research.md](research.md)、[data-model.md](data-model.md)、
[contracts/card-application-api-changes.md](contracts/card-application-api-changes.md)、[quickstart.md](quickstart.md)

**Tests**: constitution 原則I（TDD必須）により、すべての本番コードの前に、失敗するテストを書く。テストのタスクは、対応する実装のタスクより前に置いている。
テストを書いたら、**実装の前に失敗すること（red）を確かめる**（コンパイルの失敗も red とする）。進め方は Superpowers の test-driven-development に従う（ADR 0007）。

**完了の条件**: 各タスクの「**完了の条件**」をすべて満たしたら、印（`[x]`）を付ける。
満たせないとき・plan と違う事実が分かったときは、印を付けずに作業を止め、人に報告する。

**Organization**:

| フェーズ | 内容 |
|---|---|
| Phase 1 | 始める前の確かめ（ブランチと、今の verify が通ること） |
| Phase 2 | Foundational：なし（US1 と US2 が共通に使う土台はない。表も変えない） |
| Phase 3 | US1 状態ごとの件数を見る（P1）🎯 MVP。**先に作る** |
| Phase 4 | US2 自分の担当だけ見る（P2） |
| Phase 5 | 履歴1万行での速さを測る（research.md R4-1・R4-3） |
| Phase 6 | 仕上げ：003 の文書、手での確かめ、verify、PR の前の確認 |

## 書き方：`[ID] [P?] [Story] 内容`

- **[P]**：並行して進められる（別のファイルで、終わっていないタスクに依存しない）
- **[Story]**：どのユーザーストーリーのタスクか（US1・US2）

## パスの決まり

- `{main}` ＝ `src/main/java/com/example/cardpayment`、`{test}` ＝ `src/test/java/com/example/cardpayment`、`{ca}` ＝ `cardapplication`
- `{fe}` ＝ `frontend/src/features/application`。フロントのテストは対象のファイルの隣に `*.test.ts(x)` で置く

## 全タスクで守ること

- **作業を始める前と、コミットの前に、`git branch --show-current` が `feature/application-list-overview` であることを確かめる**（CLAUDE.md）。
- **今の一覧のテストの期待値を変えない**（spec FR-013・SC-005）。今のテスト（`CardApplicationApiTest`・`CardApplicationSearchApiTest`・`CardApplicationSearchRepositoryTest`・
  `CardApplicationServiceTest`・`{fe}/ApplicationList*.test.tsx`・`{fe}/ApplicationPage.test.tsx`・`frontend/src/App.test.tsx`）に手を入れてよいのは、
  (a) 呼び出しの引数を足す（`Optional.empty()` など、今と同じ意味の値）、(b) 件数の API のモックを足す、の2つだけ。期待値を変えたくなったら、作業を止めて人に報告する。
- **担当者の値をリクエストから受け取らない**（spec FR-012）。自分の担当の担当者 ID は、コントローラーが `@AuthenticationPrincipal LoggedInStaff` から取る。
- **データは架空のものだけ**（spec FR-015、原則IV）。2人目の担当者は、ログインID `test-staff-b`・担当者名「テスト 担当B」（004 tasks の決まりと同じ）。
  パスワードのハッシュも、テストの中だけの架空の値。
- **最初の担当者（`test-staff-a`）の行は消さない**（004 research.md R5）。**2人目（`test-staff-b`）は、テストの中で入れて、テストのあとで消す**
  （004 のテストと同じやり方。`StaffAuthentication.ensureTestStaffB` で入れ、`@AfterEach` で `StaffAuthentication.deleteTestStaffB` を呼ぶ。
  消す前に申込と変更履歴の表を空にする。2026-12-11 にユーザーが決定（案A）。
  もとは「なければ入れて、消さない」だったが、`test-staff-b` を入れて消す 004 のテストと、担当者がちょうど1人であることを確かめる 004 のテストとぶつかったため変えた。004 のテストは変えない）。
  DB を使うテストのクラスは、今までどおり `@BeforeEach` で `CardApplicationTables.clear(jdbcClient)` を呼ぶ。
- **文は contracts と spec の文を一字一句そのまま使う**（「担当は true か false を指定してください」、選択肢の「すべての担当」「担当分のみ」など）。テストの期待値も写す。
  「担当分のみ」は画面の選択肢の文、「自分の担当」はその意味（spec FR-007 の定め）を表す言葉（2026-12-11 にユーザーが決定）。
- **移行（`db/migration`）を足さない**（research.md R4 案A）。
- **範囲外は作らない**（原則VIII、spec の Assumptions）：担当の割り当て、ほかの担当者を選ぶ絞り込み、件数のグラフ、件数の自動の更新、条件の URL、E2E のテスト（research.md R10）。
- 色と部品は `tokens.css`・`index.css` の既存のものだけを使う。`styles/contrast.test.ts` を通す。
- `./mvnw verify` の前に、動かしているアプリ（`spring-boot:run`・`npm run dev`）を止める（CLAUDE.md）。

---

## Phase 1: 始める前の確かめ

- [X] T001 ブランチが `feature/application-list-overview` であること、`git status` に、コミットしていない変更がないことを確かめ、`./mvnw verify` を流す（場所：リポジトリの根）。
  **完了の条件**：verify が通った（テスト・カバレッジ・フォーマット・ESLint・Error Prone）。かかった時間を控えた（Phase 6 で比べる）。通らなければ、何もせずに止めて報告する。

---

## Phase 2: Foundational

US1 と US2 が共通に使う土台はない。表も変えない（data-model.md 1）。**このフェーズのタスクはない。**

---

## Phase 3: User Story 1 - 状態ごとの件数を見る (Priority: P1) 🎯 MVP

**Goal**: 一覧の上に、すべての申込の状態ごとの件数を、申込 → 審査中 → 承認 → 否決 の順で出す（spec FR-001〜FR-006）。

**Independent Test**: 状態の違う申込を用意して一覧を開き、件数が用意した数と一致すること（0件の状態を含む）、絞り込んでも変わらないこと、
状態の変更・差し戻し・新規登録のあとに一覧へ戻ると新しい件数になることで確かめる。US2 がなくても確かめられる。

### Tests for User Story 1（先に書き、red を確かめる）

- [X] T002 [P] [US1] `{test}/{ca}/repository/StatusCountRepositoryTest.java` を書く（`@SpringBootTest` ＋ Testcontainers。今の `CardApplicationRepositoryTest` と同じ準備）：
  (1) 「申込」3件・「審査中」5件・「承認」2件・「否決」1件 → `countByStatus()` が `APPLIED 3, UNDER_REVIEW 5, APPROVED 2, REJECTED 1` をこの順で返す、
  (2) 申込が0件 → 4つとも 0 を、同じ順で返す（spec US1-3・FR-004）、
  (3) 「否決」だけ0件 → `REJECTED 0` も入り、4つ返る（spec US1-4）、
  (4) 差し戻したあとの「審査中」の申込は、`UNDER_REVIEW` に数えられる（spec エッジケース）。
  **完了の条件**：(1)〜(4) のテストがあり、`countByStatus` がない状態で red（コンパイルの失敗）を確かめた。
- [X] T003 [P] [US1] `{test}/{ca}/web/StatusCountsApiTest.java` を書く（`@SpringBootTest` ＋ MockMvc ＋ Testcontainers。ログインは `StaffAuthentication.asTestStaff`。contracts 1）：
  (1) 申込を用意して `GET /api/card-applications/status-counts` → 200、本文が `{ "counts": [ { "status": "APPLIED", "count": … }, { "status": "UNDER_REVIEW", … }, { "status": "APPROVED", … }, { "status": "REJECTED", … } ] }` の形と順で、数が合う、
  (2) 0件の状態も `count: 0` で入る、
  (3) API で状態を変えた（`POST …/status-changes`、CSRF 付き）あとにもう一度呼ぶと、数が変わる（spec US1-2）、
  (4) ログインしていない → 401（004 の共通の 401）、
  (5) `GET /api/card-applications/A00000001`（詳細）が今までどおり動く（パスがぶつからない。research.md R6）、
  (6) 本文に、氏名など個人情報が含まれない（数と状態だけ）。
  **完了の条件**：(1)〜(6) のテストがあり、件数の API がない状態で (1)〜(3)・(6) が red（404 など）になることを確かめた。(4)・(5) は、今の作りでもすでに通ってよい。
- [X] T004 [P] [US1] `{fe}/api.test.ts` に足す（`fetch` をモック）：`statusCounts()` が `GET /api/card-applications/status-counts` を呼び、
  (1) 200 → `{ kind: 'success', result: [{ status, count }, …] }`（4つ、受け取った順）、(2) 401 → `{ kind: 'unauthorized' }`、(3) 500・ネットワークの誤り → 予期しないエラー（今の `list` と同じ形）。
  **完了の条件**：テストがあり、`statusCounts` がない状態で red を確かめた。今ある `api.test.ts` のテストは変えていない。
- [X] T005 [P] [US1] `{fe}/StatusCounts.test.tsx` を書く（新しい部品 `StatusCounts`。表示だけを受け持ち、読み込みは親が行う。props は「読み込み中」「成功（4つの件数）」「失敗」のどれか）：
  (1) 見出し「すべての申込の状態」があり、件数がすべての申込の数であることが分かる（spec FR-002・US1-5）、
  (2) 4つの項目が、リスト（`role="list"`）の中に「申込 3件」「審査中 5件」「承認 2件」「否決 1件」の順で並ぶ。1つの項目（`listitem`）の文に、状態の名前と件数がいっしょに入っている（spec FR-005・US1-6）、
  (3) 「否決 0件」のように 0件も出る（spec FR-004）、
  (4) 1234件は「1,234件」と出る（spec エッジケース）、
  (5) 読み込み中は「件数を読み込んでいます」、失敗は「件数を表示できませんでした」が出る（spec FR-006。research.md R7）、
  (6) ボタン・リンク・`tabindex` のある要素がない（Tab キーで止まらない。spec FR-003・US1-7）。
  **完了の条件**：(1)〜(6) のテストがあり、`StatusCounts.tsx` がない状態で red を確かめた。
- [X] T006 [US1] `{fe}/ApplicationList.test.tsx`（または新しい `{fe}/ApplicationListCounts.test.tsx`）に足す（`./api` の `list` と `statusCounts` をモック）：
  (1) 一覧を開くと `statusCounts` を1回呼び、件数が絞り込みの欄の上に出る、
  (2) 状態「申込」を選ぶ・キーワードで検索する・ページを送ると、そのたびに `statusCounts` をもう一度呼ぶ（spec FR-001）。件数は応答の数のまま（絞り込みの条件を `statusCounts` に渡さない。spec FR-002）、
  (3) `statusCounts` が失敗しても、一覧の行は出る。件数のところに「件数を表示できませんでした」が出る（spec FR-006）、
  (4) `statusCounts` が `unauthorized` → 今の一覧の `unauthorized` と同じく、期限切れの扱い（`useSessionExpired`）になる、
  (5) 申込が0件（`list` の `items` が空、`statusCounts` が4つとも 0件）→ 「申込 0件」〜「否決 0件」の4つと、今までどおりの「申込がない」ことが分かるメッセージ（003 FR-009）が、両方出る（spec US1-3）。
  **完了の条件**：(1)〜(5) のテストがあり、red を確かめた。
- [X] T007 [US1] `{fe}/ApplicationPage.test.tsx` に足す（`./api` の `list`・`statusCounts`・`getDetail`・状態の変更・差し戻し・登録をモック。research.md R2 の追加の指示）：
  一覧へ戻ったときに件数を取り直し、新しい件数が出ることを、次の4つの戻り方それぞれで確かめる。どれも、`statusCounts` のモックの2回目の応答を1回目と違う数にし、2回目の数が出ることを確かめる。
  (1) 詳細で状態を変更 →「一覧に戻る」、(2) 詳細で差し戻し（画面の中の確認で確定）→「一覧に戻る」、(3) 新規登録 → 登録の直後の画面の「一覧に戻る」、
  (4) 詳細を開いた状態で、選んでいる「申込管理」タブを押す（003 FR-023）。
  あわせて、今ある `ApplicationPage.test.tsx`・`ApplicationList*.test.tsx`・`App.test.tsx` の `./api` のモックに、`statusCounts` の既定の応答（4つとも 0件の成功）を足す。
  **完了の条件**：(1)〜(4) のテストがあり、red を確かめた。今あるテストは、モックを足しただけで、期待値を変えていない。

### Implementation for User Story 1

- [X] T008 [US1] `{main}/{ca}/domain/StatusCount.java`（record：`ApplicationStatus status`、`long count`）を作り、`{main}/{ca}/repository/CardApplicationRepository.java` に `countByStatus()` を足す
  （`SELECT status, count(*) FROM card_application GROUP BY status`。DB が返さない状態は 0 で足し、`ApplicationStatus` の並び（申込 → 審査中 → 承認 → 否決）で返す。data-model.md 2）。
  **完了の条件**：T002 のテストがすべて通る。今のリポジトリのテストが通ったまま。
- [X] T009 [US1] `{main}/{ca}/service/CardApplicationService.java` に `statusCounts()`（`@Transactional(readOnly = true)`）を、
  `{main}/{ca}/web/CardApplicationController.java` に `GET /api/card-applications/status-counts` を、`{main}/{ca}/web/StatusCountsResponse.java`（`counts` の配列。contracts 1 の形）を足す。
  ログを書かない（今のコントローラーと同じ）。
  **完了の条件**：T003 のテストがすべて通る。`CardApplicationApiTest`・`CardApplicationSearchApiTest`・`SecurityConfigTest` が通ったまま。
- [X] T010 [P] [US1] `{fe}/types.ts` に `StatusCount` を、`{fe}/api.ts` に `statusCounts()` を足す（今の `call` と `ApiOutcome` の形を使う）。
  **完了の条件**：T004 のテストがすべて通る。今ある `api.test.ts` のテストが通ったまま。
- [X] T011 [US1] `{fe}/StatusCounts.tsx` を作る（見出し・`<ul>`・数の3桁の区切りは `Intl.NumberFormat('ja-JP')`。読み込み中・失敗の文。色は既存の変数だけ）。必要なら `frontend/src/index.css` に、既存の変数を使うクラスを足す。
  **完了の条件**：T005 のテストがすべて通る。`styles/contrast.test.ts` が通る。
- [X] T012 [US1] `{fe}/ApplicationList.tsx` で、一覧を読むのと同じ effect の中で `statusCounts()` も並べて呼び、絞り込みの欄の上に `StatusCounts` を出す。
  件数の失敗は件数のところだけに出し、一覧の表示と分ける（spec FR-006）。古い応答で新しい表示を上書きしない（今の `current` の仕組みを件数にも使う）。
  **完了の条件**：T006・T007 のテストがすべて通る。`npm test` のテストがすべて通り、フロントの行・分岐カバレッジが90%以上。ESLint の指摘が0件。

**Checkpoint**: 件数が出る。US2 を作らなくても、ここで止めてリリースできる（MVP）。

---

## Phase 4: User Story 2 - 自分の担当だけ見る (Priority: P2)

**Goal**: 一覧に「担当」の選ぶ欄を足し、「担当分のみ」で、ログイン中の担当者が一度でも状態の変更・差し戻しをした申込だけを出す（spec FR-007〜FR-014）。

**Independent Test**: 架空の担当者2人がそれぞれ別の申込を操作したあと、それぞれでログインして「担当分のみ」を選ぶと、自分が操作した申込だけが出ることで確かめる。US1 がなくても確かめられる。

### Tests for User Story 2（先に書き、red を確かめる）

- [X] T013 [P] [US2] テストの補助を作る：`{test}/staff/TestStaff.java` に2人目の定数（ログインID `test-staff-b`、担当者名「テスト 担当B」）を足し、
  `{test}/staff/web/StaffAuthentication.java` に、2人目でログインした状態を付ける `asTestStaffB(StaffRepository, JdbcClient)` を足す。
  2人目の行は、`staff` の表に `ON CONFLICT (login_id) DO NOTHING` で入れ（パスワードのハッシュは、テストの中だけの架空の値）、
  テストのあとで `deleteTestStaffB`（申込と変更履歴の表を空にしてから、2人目の行を消す）で消す（上の「全タスクで守ること」）。
  あわせて、`staff_id` が NULL の古い変更履歴の行をテストの DB に直接入れる補助（例：`{test}/{ca}/repository/LegacyHistoryRows.java`）を作る（research.md R3・R9）。
  補助の確かめのテストは `{test}/staff/web/TestStaffBAuthenticationTest.java` に書く。
  **完了の条件**：`TestStaffBAuthenticationTest` で、2人目でログインした状態の `GET /api/auth/me` が「テスト 担当B」を返し、2回続けて呼んでも2人目の行が1行だけであることを確かめた。
  `./mvnw verify` が通る（004 の `StaffRepositoryTest`・`InitialStaffCreatorIntegrationTest` を含めて）。gitleaks に止められない。
- [X] T014 [US2] `{test}/{ca}/repository/MineSearchRepositoryTest.java` を書く（`search` に担当者 ID の条件を渡す。data-model.md 4）：
  (1) 担当者Aが X・Y を、担当者Bが Z を操作 → A の ID で X・Y だけ（申込日時の新しい順）、B の ID で Z だけ（spec US2-1・US2-2）、
  (2) 担当者Aが X を「申込→審査中」、そのあと担当者Bが X を「審査中→承認」→ A でも B でも X が出る（spec FR-007・US2-4）、
  (3) `staff_id` が NULL で、`staff_name` が「テスト 担当A」の古い行だけを持つ申込 → A の ID で出ない（spec FR-008・US2-5）。古い行と A の新しい行の両方を持つ申込は出る、
  (4) 登録しただけの申込 → 出ない（spec エッジケース）、
  (5) 同じ申込を A が3回操作（審査中 → 承認 → 差し戻し）→ 1回だけ出る、`totalItems` は1（spec エッジケース）、
  (6) 状態・キーワードと組み合わせると、すべての条件に合う申込だけ（spec FR-009）、
  (7) A の担当が25件 → 1ページ目20件・2ページ目5件、`totalItems` 25・`totalPages` 2（spec FR-010）、
  (8) 担当者 ID なし（`Optional.empty()`）→ 今と同じ結果。
  **完了の条件**：(1)〜(8) のテストがあり、担当者 ID の引数がない状態で red（コンパイルの失敗）を確かめた。
  **結果（2026-12-11）**：`search` の引数の数が合わず、コンパイルが通らないこと（red）を確かめた。
- [X] T015 [US2] `{test}/{ca}/web/MineFilterApiTest.java` を書く（MockMvc。contracts 2）：
  (1) A でログインして `GET /api/card-applications?mine=true` → A が操作した申込だけ、B でログインして → B の申込だけ（spec US2-1・US2-2）、
  (2) `mine=false`・`mine=`（空）・`mine` なし → すべての申込（今と同じ。spec US2-3）、
  (3) `mine=yes` → 400、`errors[]` に `mine`「担当は true か false を指定してください」（contracts 2）。
  `status=X&keyword=<51文字>&page=0&mine=yes` → 4件の誤りが `status` → `keyword` → `page` → `mine` の順（contracts 2）、
  (4) `mine=true&status=UNDER_REVIEW&keyword=タロウ` → 3つの条件すべてに合う申込だけ（spec FR-009・US2-9）、
  (5) A でログインして `mine=true&staffId=<B の ID>`・`staffName=テスト 担当B` を付けても、A の申込だけ（spec FR-012）、
  (6) A が一度も操作していない → `items` が空、200（spec US2-6）、
  (7) ログインしていない → 401。
  **完了の条件**：(1)〜(7) のテストがあり、`mine` がない状態で (1)・(3)〜(6) が red になることを確かめた。
  **結果（2026-12-11）**：T014 のテストがコンパイルできないので、T014 だけを外してテストのコードを `javac` でコンパイルし（ソースは変えず、`target/test-classes` にだけ書いた）、
  `./mvnw -o surefire:test -Dtest=MineFilterApiTest` で流した。10件のうち6件が落ちた：(1)、(3) の 400 と並び順の2件、(4)、(5)、(6)。
  通ったのは、今と同じ動きの (2)（`mine=false`・空・なしの3件）と (7)（401）。予想どおり。
- [X] T016 [P] [US2] `{fe}/api.test.ts` に足す：`list` に `mine: true` を渡すと URL に `mine=true` が付く。`mine: false` のときは `mine` を付けず、今と同じ URL になる。
  **完了の条件**：テストがあり、red を確かめた。今ある `api.test.ts` のテストの期待値（URL）は変えていない。
  **結果（2026-12-11）**：`mine=true` が付かずに red。`mine: false` の URL は今と同じで一致した。
- [X] T017 [US2] `{fe}/ApplicationListMine.test.tsx` を書く：
  (1) ラベル「担当」の選ぶ欄（`combobox`）があり、選択肢は「すべての担当」「担当分のみ」の2つ、最初は「すべての担当」（spec FR-007・FR-011・US2-8）、
  (2) 「担当分のみ」を選ぶと、`list` を `mine: true`・ページ1で呼ぶ。状態とキーワードは変えない（spec FR-009）。`onQueryChange` に `mine: true` が渡る、
  (3) 「すべての担当」に戻すと、`mine` を付けずに今と同じ形（`{ keyword, page }`）で `list` を呼ぶ。`onQueryChange` には `mine: false` が渡る（spec US2-3）、
  (4) 0件のとき、今と同じ「該当する申込がない」メッセージが出る（spec US2-6）、
  (5) Tab キーで「担当」の欄に移れ、欄の名前「担当」と今の値が、アクセシビリティの名前と値で取れる（今の「状態」の欄のテストと同じ確かめ方）、
  (6) 「担当分のみ」を選んでも、件数（US1 の `StatusCounts`）は `statusCounts` の応答の数のまま変わらない。`statusCounts` に `mine` を渡さない（spec FR-002）。
  US1 を作る前にこのタスクを行うときは、(6) は US1 のあとで足す。
  **完了の条件**：(1)〜(6) のテストがあり、red を確かめた。
  **結果（2026-12-11）**：6件とも red（「担当」の欄がない）。
- [X] T018 [US2] `{fe}/ApplicationPage.test.tsx` に足す（spec FR-013・US2-7、research.md R8）：
  (1) 「担当分のみ」を選んで2ページ目 → 詳細 →「一覧に戻る」→ `mine: true`・2ページ目で読み直し、「担当」の欄が「担当分のみ」、
  (2) 「担当分のみ」→「新規登録」→ 登録の直後の「一覧に戻る」→ `mine: true` を保つ、
  (3) 「担当分のみ」→ 詳細 → 選んでいる「申込管理」タブ → `mine: true` を保ち、1ページ目、
  (4) `frontend/src/App.test.tsx` に：「担当分のみ」→ 分割払いのタブ → 申込管理のタブ → 「すべての担当」に戻る（spec エッジケース）、
  (5) 「担当分のみ」を選んだあと、一覧の API が `unauthorized`（期限切れ）→ ログインの画面 → ログインし直す → 一覧を `mine` なし・状態「すべて」・キーワードなし・1ページ目で読み、「担当」の欄が「すべての担当」（spec エッジケース。
  今の作りでは、ログインの画面になると一覧の部品ごと作り直されるので、本体を作れば何もしなくても通る見込み。今は「担当」の欄がないので red になる）。
  **完了の条件**：(1)〜(5) のテストがあり、red になることを確かめた。今あるテストは、モックを足しただけで、期待値を変えていない。
  **結果（2026-12-11）**：(1)〜(5) の5件とも red（「担当」の欄がない）。今ある `ApplicationPage.test.tsx`・`App.test.tsx` の52件は通ったまま。

### Implementation for User Story 2

- [X] T019 [US2] `{main}/{ca}/repository/CardApplicationRepository.java` の `search` に `Optional<Long> staffId` を足し、あるときだけ
  `AND EXISTS (SELECT 1 FROM card_application_status_history h WHERE h.application_number = card_application.application_number AND h.staff_id = :staffId)` を `where` に足す
  （件数と行の両方にかかる。research.md R5）。`staff_name` は使わない（spec FR-008）。`{main}/{ca}/service/CardApplicationService.java` の `search` も同じ引数を足して渡す。
  今の呼び出し（今のテストを含む）には `Optional.empty()` を足す。
  **完了の条件**：T014 のテストがすべて通る。`CardApplicationSearchRepositoryTest`・`CardApplicationServiceTest` が、引数を足しただけで通ったまま。
- [X] T020 [US2] `{main}/{ca}/web/CardApplicationController.java` の一覧に `@RequestParam(required = false) String mine` と `@AuthenticationPrincipal LoggedInStaff staff` を足す。
  `true` なら `Optional.of(staff.id())`、省略・空・`false` なら `Optional.empty()`、それ以外は 400（項目 `mine`、「担当は true か false を指定してください」。
  今の `status`・`keyword`・`page` の誤りと同じ形で、`status` → `keyword` → `page` → `mine` の順に並べる。contracts 2）。
  **完了の条件**：T015 のテストがすべて通る。T013 の補助のテストと、`CardApplicationApiTest`・`CardApplicationSearchApiTest` が通ったまま。
- [X] T021 [P] [US2] `{fe}/types.ts` の `ListQuery` に、省略できる `mine?: boolean` を足す（ないときは「すべての担当」）。`{fe}/api.ts` の `ListSearch` にも `mine?: boolean` を足し、`true` のときだけ `mine=true` を付ける。
  `{fe}/ApplicationList.tsx` は、「担当分のみ」のときだけ `list` の引数に `mine: true` を入れ、「すべての担当」のときは今と同じ `{ keyword, page }` で呼ぶ。
  状態・キーワード・ページを変えるときは、今の条件を広げて（`{ ...query, … }`）`mine` を保つ。`ApplicationPage.tsx` の `listQuery` の最初の値と `FIRST_QUERY` は変えない
  （今の一覧の条件と、それを確かめる今のテストの期待値を変えないため。2026-12-11 に T017 を書いたときに決めた。data-model.md 3）。
  **完了の条件**：T016 のテストが通る。`npx tsc` の型の誤りが0件。
- [X] T022 [US2] `{fe}/ApplicationList.tsx` に「担当」の選ぶ欄を、今の「状態」の欄と同じ形（`<label htmlFor>`・`<select>`）で足す。選んだら1ページ目にして `changeQuery` を呼ぶ。
  **完了の条件**：T017・T018 のテストがすべて通る。`npm test` のテストがすべて通り、フロントの行・分岐カバレッジが90%以上。ESLint の指摘が0件。`styles/contrast.test.ts` が通る。

**Checkpoint**: 「担当分のみ」が使える。US1 の件数は、「担当分のみ」を選んでも変わらない（spec FR-002。T017 の (6) で確かめる）。

---

## Phase 5: 履歴1万行での速さを測る（research.md R4-1・R4-3）

- [X] T023 `{test}/{ca}/StaffFilterPerformanceTest.java` を作る（`@SpringBootTest` ＋ MockMvc ＋ Testcontainers。`@EnabledIfSystemProperty(named = "perf", matches = "true")`）：
  架空の申込 2,000 件と、変更履歴 1万行ほど（担当者A・B と、`staff_id` が NULL の古い行を混ぜる）を、バッチの INSERT で入れる。
  そのうえで、A でログインして `GET /api/card-applications/status-counts` と `GET /api/card-applications?mine=true` を、それぞれ（DB を温めるため）1回呼んでから3回呼んで時間を測る。
  3回とも1秒以内であることを確かめ、申込・履歴の数と、それぞれの時間をログに出す（個人情報は出さない）。終わったら `CardApplicationTables.clear` で消す。
  最初に、`./mvnw test -Dtest=StaffFilterPerformanceTest -Dperf=true` で `perf` がテストの JVM に渡ることを確かめる。渡らなければ、`pom.xml` の surefire の設定でこの値だけを渡す（`<systemPropertyVariables>`）。
  **完了の条件**：`./mvnw test -Dtest=StaffFilterPerformanceTest -Dperf=true` で動いて通る。`-Dperf=true` なしの `./mvnw verify` では、このテストが skip される（実行されない）ことを、テストの報告で確かめた。
- [X] T024 T023 の手順を流し、結果（測った日、PC、申込・履歴の数、件数の API と `mine=true` の一覧のそれぞれの時間、1秒以内か）を
  `specs/005-application-list-overview/research.md` の「R4-3 測った結果」に書く。1秒を超えたら、索引を足さずに作業を止めて人に報告する（R4-2 の条件に当たるため）。
  **完了の条件**：R4-3 に結果が書いてある。結果が1秒以内であること、または、超えたことを人に報告したこと。

---

## Phase 6: 仕上げ（003 の文書・手での確かめ・verify・PR の前の確認）

- [X] T025 [P] `specs/003-card-application/spec.md` に Updated の行（2026-12-xx、005 で一覧に件数と自分の担当を足した。[005 spec] への参照）を足し、
  `specs/003-card-application/contracts/card-application-api.md` の「2. 申込の一覧」に、005 の contracts（件数の API と `mine`）への参照を1行足す。003 の要件そのものは変えない。
  **完了の条件**：2つのファイルに参照があり、リンクが正しいファイルを指す。
- [X] T026 quickstart.md の 2・3 を、手元でアプリを起動して確かめる（**人が行う**。画面の読み上げとキーボードを含む）。結果を tasks.md のこのタスクの下に書く。
  **完了の条件**：quickstart.md 2 の 1〜7、3 の 1〜6 がすべて確かめられ、結果が書いてある。違いがあれば、直すタスクを足した。
  **US1（quickstart.md 2）の結果（2026-12-11、ユーザーが手元の画面で確かめた。コミット `884dd3d` の時点。サーバーは `spring-boot:run`、画面は `npm run dev`）**：
  すべて期待どおり。4つの状態の件数が出る、0件の状態も出る、絞り込んでも件数は変わらない、状態を変えて一覧に戻ると件数が動く。
  読み上げ（2 の 6）とキーボード（2 の 7）は、報告の中で個別には挙がっていない（US2 の確かめのときに、あわせて確かめるか決める）。
  US2（quickstart.md 3）は、本体を作ってから確かめる。
  **US2 と、US1 の読み上げ・キーボードの結果（2026-12-11、ユーザーが手元の画面で確かめた。コミット `d762f9a` の時点。`./mvnw spring-boot:run` の1つの起動）**：
  US2 の 1〜8、Tab キーの順番（件数に止まらない）、「担当」の欄の矢印キー、フォーカスの見え方、「担当」の欄の名前と値は、すべて期待どおり。
  **違い**：件数の各行が、アクセシビリティのツリーで「審査中」「 」「2」「件」の4つに分かれ、listitem の名前が空だった。読み上げソフトによっては区切って読まれるおそれがある
  （spec FR-005「状態の名前と件数が組で伝わる」に届かないおそれ）。→ T029 で直す。
  T029 で直したことを、2026-12-14 にユーザーが確かめたので、印を付けた。
- [X] T027 アプリを止めてから `./mvnw verify` を流す。
  **完了の条件**：verify が通る。バックエンド・フロントとも行・分岐カバレッジが90%以上。かかった時間を T001 と比べて控えた（`StaffFilterPerformanceTest` が skip されていることも確かめた）。
  **結果（2026-12-14、コミット `52d356a` の時点。起動中のアプリなし）**：BUILD SUCCESS、79秒（Maven の表示は 1分17秒）。
  バックエンド（JaCoCo）は行 99.77%・分岐 99.62%、フロント（Vitest）は行 99.79%・分岐 99.31%。テストは 1201 件、skip は `StaffFilterPerformanceTest` の1件だけ。
  T001 のかかった時間は文書に残っていなかったので比べられない。比べられる値として、T029 のときの verify は 73 秒。
- [X] T028 スキル②（pre-pr-check）を流し、結果の一覧を PR の説明文に貼れる形で残す（CLAUDE.md）。PR の作成と push は、人が決めてから行う。
  **完了の条件**：スキル②の結果で、Critical・Important が0件。0件でなければ、直すか、人が決めた扱いを記録した。
  **結果（2026-12-14、コミット `e34b1b1` の時点）**：6項目すべて通過。コードレビューは Critical 0・Important 0・Minor 5、analyze は CRITICAL 0・HIGH 0。
  結果の一覧は PR の説明文に貼った。「Critical・Important が0なら push して PR を作る（マージはしない）」は、2026-12-14 にユーザーが指示。
- [X] T029 [US1] T026 の違い（件数の各行が、アクセシビリティのツリーで4つに分かれる）を直す（2026-12-11 にユーザーが指示）。
  `{fe}/StatusCounts.test.tsx` に、各行（listitem）の中身が「審査中 2件」の1つの文字のまとまりであること（子が文字のまとまり1つだけ）のテストを先に足し、今の作りで落ちることを確かめる。
  そのあと `{fe}/StatusCounts.tsx` で、状態の名前と件数を1つの文字列にして出す。見た目は変えない。
  **完了の条件**：足したテストが、直す前に落ち、直したあとに通る。`./mvnw verify` が通る。ユーザーが開発者ツールで、各行が1つのまとまりになったことを確かめる。
  **結果（2026-12-11）**：直す前は、各行の子が4つ（「申込」「 」「3」「件」）でテストが落ちた。直したあとは通り、`./mvnw verify` も通った（73秒）。
  ユーザーの開発者ツールでの確かめはまだなので、印は付けない。
  **ユーザーの確かめ（2026-12-14）**：各行が1つのまとまりになったことを、ユーザーが開発者ツールで確かめた。印を付けた。
- [X] T030 PR #59 のコードレビューの Minor 1 と、quickstart.md 4 の EC2 のコマンドを直す（2026-12-14 にユーザーが指示。ほかの Minor 2〜5 は直さない）。
  (1) `{fe}/StatusCounts.tsx` の「件数を表示できませんでした」に `aria-live="polite"` を付け、読み上げソフトに自動で伝わるようにする。
  `role="status"` にしないのは、`{fe}/ApplicationList.test.tsx` の今のテストが、一覧を読み終えたあとに `status` の役割の要素がないことを確かめていて（件数の API のモックは失敗を返す）、その期待値を変えないため（全タスクで守ること）。
  (2) quickstart.md 4 の EC2 のコマンドに `-f compose.prod.yaml` を足す（004 quickstart.md 6 と同じ）。
  **完了の条件**：`{fe}/StatusCounts.test.tsx` に足したテストが、直す前に落ち、直したあとに通る。`./mvnw verify` が通る。
  **結果（2026-12-14）**：足したテストは、直す前は `aria-live` がなく落ち、直したあとは通った。フロントのテストは 428 件すべて通った。
- [X] T031 **人が行う**：PR #59 をマージしてデプロイしたあと、EC2 で PR #59 の説明文の「デプロイのあとに EC2 で確かめること」を行う
  （件数、「担当分のみ」、004 より前の古い履歴だけを持つ申込が「担当分のみ」に出ないこと。手元の DB には 004 より前の履歴がないため、EC2 で確かめる）。
  **完了の条件**：結果（期待どおりか、違ったら何が）を、このタスクの下に記録した。
  **結果（2026-12-14、ユーザーが EC2 で確かめた。PR #59 のマージのあとのデプロイ）**：すべて期待どおり。
  一覧の上に状態ごとの件数が出る。「担当分のみ」では、ログインした担当者が状態を変えた申込だけが出る。004 より前の古い履歴だけを持つ申込は、「担当分のみ」に出ない（spec FR-008）。

---

## Dependencies & Execution Order

- **Phase 1** → **Phase 3（US1）** → **Phase 4（US2）** → **Phase 5** → **Phase 6**。US1 を先に作る（ユーザーの指示）。
- US2 は US1 に依存しない（件数の API と、一覧の `mine` は別のもの）。US1 を作らずに US2 だけを作っても、テストは通る。
  ただし、同じファイル（`ApplicationList.tsx`・`ApplicationPage.test.tsx`・`api.ts`）を触るので、並べて進めず、US1 を終えてから US2 に入る。
- Phase 5 は、US1（件数の API）と US2（`mine`）の両方を使うので、両方のあと。
- 各ストーリーの中では、テスト（red）→ リポジトリ → サービス・コントローラー → 画面の順。

### 並行の例

- US1：T002・T003・T004・T005 は別のファイルなので並べて書ける。T010 は T008・T009 と並べて進められる。
- US2：T013 と T016 は並べて書ける。T014・T015 は T013 の補助を使うので、T013 のあとに書く（[P] を付けていない）。T021 は T019・T020 と並べて進められる。

## Implementation Strategy

1. **MVP**：Phase 1 → Phase 3（US1）。ここで件数が出て、Checkpoint で止めて確かめられる。
2. **足す**：Phase 4（US2）。Checkpoint で、2人の担当者での動きを確かめる。
3. **気づく仕組み**：Phase 5 で速さを測り、research.md に残す。索引は足さない（R4 案A）。
4. **仕上げ**：Phase 6。PR の説明文に、スキル②の結果の一覧を貼る。
