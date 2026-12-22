# 実装計画：本番のログを残し、ERROR をメールで知らせる

**Branch**: `feature/log-monitoring` | **Date**: 2026-12-21 | **Spec**: [spec.md](spec.md)

**Input**: `specs/007-log-monitoring/spec.md` の機能仕様

**この計画の位置づけ**: 技術の前提は `docs/adr/` の ADR、特に [ADR 0009（デプロイ構成）](../../docs/adr/0009-デプロイ構成.md) に従う。新しく決める必要があることだけを [research.md](research.md) に書いた。

- **【決定】**（2026-12-21 に人が決定）：spec に書かれていない本番の動きを変える次の3つは、AI の案のとおりとする。
  - R4：本番だけ、ログを JSON（`logstash` の形）にする
  - R5：本番だけ、EC2 の起動のときに DB を最大60秒待つ設定を足す
  - 新しい ADR（0021）に、ログの送り方と知らせ方を記録する。ADR には、弱点として次を書く：
    「ログが来ないときは良好として扱うので、アプリが落ちてログが出なくなったときは知らせが来ない。
    気づくには、外から動いているかを見に行く仕組み（今回は入れない）が必要」
- **【提案】**（R2・R3・R6〜R9）：AI の案。上の3つ以外は、個別には人の決定を受けていない。PR のレビューで人が確かめる。

## 概要

本番（EC2 の上の docker compose）のアプリのログを、Docker の `awslogs` ログドライバーで CloudWatch Logs に送り、30日残す。ERROR の水準のログを数えてアラームにし、SNS でメールを送る。EC2 を止めている間はログが来ないので、欠落データを「良好」として扱い、メールを送らない。

- アプリのコード（`src/main/java`・`frontend/src`）は変えない。変えるのは `compose.prod.yaml`・`.env.example`・テスト・文書（R2〜R5）。
- 送り方は `mode: non-blocking`。AWS に送れないときもアプリが起動することを、手元で確かめた（R3）。
- 本番だけ、ログを1行1件の JSON にして、`{ $.level = "ERROR" }` で数える。スタックトレースは1件の中に入る（R4）。
- EC2 の起動のときにアプリが DB より先に起動して ERROR が出ることを、手元で確かめた。DB を待つ設定（最大60秒）でなくなることも確かめた。止めるときは同時に止めても ERROR は出なかったので、止める順番は決めない（R5）。
- ログに個人情報が出ないことは、残し続ける自動のテストと、1回の人の目での確かめの2つで確かめる（R6）。
- AWS の設定（ロググループ・IAM・SNS・メトリクスフィルター・アラーム）は人が行う。手順書 `docs/log-monitoring-setup.md` を作る（R8）。
- 料金は無料の枠に収まれば月0円。東京リージョンの単価などは未確認（R9）。

## 技術の前提（Technical Context）

| 項目 | 内容 | 根拠 |
|---|---|---|
| 言語／バージョン | Java 25、Spring Boot 4.2.0（アプリは変えない） | ADR 0001 |
| 追加する依存ライブラリ | なし。送るのは Docker（`awslogs` ログドライバー） | R2 |
| 保存 | DB は変えない。ログは CloudWatch Logs（ロググループ1つ、30日） | R2、spec FR-006 |
| テスト | JUnit 5 ＋ AssertJ（`compose.prod.yaml` の設定を読んで確かめる）、`@SpringBootTest` ＋ MockMvc ＋ Testcontainers ＋ `OutputCaptureExtension`（ログに個人情報が出ない） | R6、contracts |
| カバレッジ | 行・分岐とも90%以上。本番のコードは変えないので、数字は変わらない見込み | 原則II、ADR 0006 |
| 動く場所 | 本番：EC2 の上の docker compose。EC2 の Docker の版は 25.0.18（2026-12-22 に人が確かめた。quickstart.md C9） | ADR 0009、R3 |
| 種類 | 本番の設定と、人の AWS の設定。画面と API は変えない | spec |
| 性能の目標 | ERROR から10分以内にメール | spec FR-009・SC-003 |
| 制約 | AWS に送れなくてもアプリが止まらない。EC2 を止めている間はメールを送らない。本番に固有の値をリポジトリに書かない。EC2 に渡す権限はログを送る分だけ | spec FR-008・FR-012・FR-015・FR-016 |
| 規模 | ロググループ1・メトリクスフィルター1・アラーム1・SNS トピック1・IAM のインラインポリシー1 | R7・R8 |

NEEDS CLARIFICATION はない。plan で確かめると spec に書かれていたこと（止める順番と ERROR、日本時間で読めるか、料金の枠）は、R5・R9 と quickstart.md C4 で扱った。確かめられなかったものは「未確認」と書いた。

## Constitution Check

*Phase 0 の前に確認し、Phase 1 の設計のあとに再確認した。*

| 原則 | 確認すること | 結果（設計前） | 結果（設計後） |
|---|---|---|---|
| I. TDD必須 | テストを先に書けるか | OK：設定とログの確かめは、テストで書ける | OK：`compose.prod.yaml` の設定（contracts）と、ログに個人情報が出ないこと（R6）を、テストを先に書いてから変える。個人情報が見つかったときの直しも、テストを先に書く（spec FR-003） |
| II. カバレッジ90% | 計測が変わらないか | OK | OK：本番のコードを変えないので、計測の対象は増えない。新しい除外はない |
| III. 金額は BigDecimal | 金額を扱うか | 該当しない | 該当しない |
| IV. ダミーだけ | 個人情報がログ・文書・テストに入らないか | OK：この機能の目的の1つ（spec US1） | OK：確かめに使う値は架空（quickstart.md A）。メールにログの中身を入れない（R7）。DB のログは送らない（spec FR-005） |
| V. API・1リポジトリ・1jar | 構成が変わらないか | OK | OK：アプリに部品を足さない（R2） |
| VI. 変更は PR | PR で入れるか | OK | OK：PR の前にスキル② |
| VII. 秘密情報をコミットしない | 秘密の値・環境に固有の値を書かないか | OK | OK：リージョンは `.env`、アカウント ID・メールの宛先は手順書で置きかえる値にする（R8、spec FR-015） |
| VIII. MVP の範囲外は作らない | 作りすぎていないか | OK：死活監視・性能の監視は対象外（spec） | OK：送る仕組みは Docker の機能だけ。個人情報を伏せる仕組みは作らない（R6）。EC2 に起動の仕組みを足さない（R5） |
| IX. 日本語 | 文書は日本語か | OK | OK |
| 権限が要る操作は人が行う | AWS の設定を AI がしないか | OK | OK：AWS の設定は人が手順書で行う（R8）。plan のあいだ、AWS には一切つないでいない |

違反はない。Complexity Tracking は空。

## プロジェクトの構成

### 文書（この機能）

```text
specs/007-log-monitoring/
├── spec.md
├── plan.md              # この文書
├── research.md          # R1〜R9
├── data-model.md        # ログの形、ロググループ、数える決まり、アラーム、宛先
├── quickstart.md        # 手元（A・B）と EC2（C）での確かめ方
├── contracts/
│   ├── prod-compose-app.md  # compose.prod.yaml の app に足す設定
│   └── error-alert.md       # ERROR の数え方と、メールが来る・来ない場面
└── tasks.md             # /speckit-tasks で作る
```

### 変えるもの・足すもの

```text
compose.prod.yaml                  app に logging（awslogs・non-blocking）と環境変数2つを足す（contracts/prod-compose-app.md）
.env.example                       AWS_LOGS_REGION を足す
src/test/java/…                    compose.prod.yaml の設定を確かめるテスト（今の PostgresImageTests と同じく、ファイルを読む）
                                   ログに個人情報が出ないことを確かめるテスト（R6）
docs/log-monitoring-setup.md       人の AWS の設定の手順書（新しく作る。R8・R9、spec FR-013・FR-014）
docs/adr/0021-ログと監視.md        ログの送り方と知らせ方の決定（新しく作る。2026-12-21 に人が決定）。弱点（アプリが落ちてログが出なくなると知らせが来ない）を書く
README.md                          手順書へのリンク
```

**Structure Decision**: アプリのパッケージは変えない。テストは今のテストのパッケージの分け方に合わせて置く（置き場所は tasks で決める）。

## 設計の要点

### AWS より先にデプロイしても止まらない（spec FR-008、Edge Cases）

`mode: non-blocking` のため、ロググループ・権限がなくてもアプリは起動する（R3、手元で確認）。ただし `AWS_LOGS_REGION` が `.env` にないと compose が止まり、デプロイが失敗する（前のアプリは動き続ける）。そのため、手順書では `.env` を先に直す（R8 の3）。AWS の設定のあとは、アプリのコンテナを作り直す（R3）。

### EC2 を止めている間は知らせない（spec FR-012・SC-004）

メトリクスフィルターの既定値を空にし、アラームの欠落データを「良好」にする（R7）。止めている時間の長さには関係しない。

その裏返しとして、アプリが落ちてログが出なくなったときも、知らせは来ない。気づくには、外から動いているかを見に行く仕組みが要る（spec の対象外。今回は入れない）。この弱点は ADR 0021 に書く。

### 今の動きを変えない

- 画面・API・DB・手元と CI のログの形は変えない。
- CI の deploy のジョブの `docker compose logs` は、dual logging でそのまま使える（R2）。

## 実装の順番（tasks.md への引き継ぎ）

1. US1：ログに個人情報が出ないことのテスト（R6）。わざと出す一時的な行でテストが落ちることを確かめてから消す。見つかったら直す（テストが先）。人の目での確かめ（quickstart.md A）と、結果を tasks.md に書く。
2. US2：`compose.prod.yaml` の設定のテスト → 設定（contracts）→ `.env.example`。手元での確かめ（quickstart.md B）。
3. 手順書 `docs/log-monitoring-setup.md`（R8・R9、やめるときの手順を含む）、ADR 0021、README のリンク。
4. PR の前にスキル②。マージの前に、人が手順書の「デプロイの前」の設定（R8 の1〜3）を行う。
5. マージ・デプロイのあと、人が残りの設定（R8 の4・5）を行い、quickstart.md C を確かめる。

## 人が決めたこと（2026-12-21）

| # | 内容 | 決定 | 採らなかった案 |
|---|---|---|---|
| 1 | R4 本番のログの形 | 本番だけ JSON（`logstash`）。ERROR を確実に数え、スタックトレースを1件にまとめる | 今の文の形のまま送り、複数行をまとめる正規表現を使う |
| 2 | R5 EC2 の起動のときの ERROR | 本番だけ、DB を最大60秒待つ設定を足し、毎朝の ERROR のメールを防ぐ | 何もしない（起動のたびにメールが来るおそれ） |
| 3 | ADR | ADR 0021 を足す（技術の選定は ADR に従うため）。弱点（アプリが落ちてログが出なくなると知らせが来ない。気づくには外からの死活監視が要るが、今回は入れない）も書く | spec と research だけに残す |

R8 の IAM（今の EC2 のロールにインラインポリシーを足す）は、ほかの案がない（EC2 に付けられるロールは1つ）ため、AI の案のまま進める。
