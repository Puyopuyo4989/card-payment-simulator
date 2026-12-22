# 調べたこと・決めたこと：本番のログを残し、ERROR をメールで知らせる（007）

**Date**: 2026-12-21 | **Spec**: [spec.md](spec.md) | **Plan**: [plan.md](plan.md)

各項目は「決めたこと・理由・ほかの案」の順に書く。
確かめ方は次の3つに分けて書く。

- **公式**：公式の文書で確かめた（URL を書く）
- **手元で確認**：2026-12-21 に、作業環境（devcontainer、Docker 29.10.1）で動かして確かめた。AWS には一切つないでいない
- **推測**：確かめていない。理由を書き、quickstart.md で確かめる

## R1 技術の前提

ADR 0001〜0020 と、これまでの機能の計画に従う。新しく決めることは、R2〜R9 だけとする。
アプリのコード（`src/main/java`・`frontend/src`）は、個人情報の確かめ（R6）で出るところが見つかったときだけ変える。

## R2 アプリのログを CloudWatch Logs に送る方法

### 決めたこと

Docker の `awslogs` ログドライバーを使う。`compose.prod.yaml` の `app` だけに、次のように設定する（`db` には付けない。spec FR-005）。

| 設定 | 値 | 理由 |
|---|---|---|
| `driver` | `awslogs` | — |
| `awslogs-group` | `/card-payment-simulator/app` | ロググループは人が作る（R8）。秘密ではないのでリポジトリに書く |
| `awslogs-region` | `.env` の `AWS_LOGS_REGION` から読む。ないときは compose が止まる（`:?`） | 本番の環境に固有の値はリポジトリに書かない（spec FR-015） |
| `mode` | `non-blocking` | AWS に送れないときも、アプリが起動でき、止まらないようにする（R3、spec FR-008） |
| `max-buffer-size` | `4m` | 既定の 1MB より少し大きくし、AWS が一時的に遅いときに捨てるログを減らす。超えた分は捨てる（spec FR-008 で許している） |
| `awslogs-create-group` | 付けない（既定の `false`） | ロググループは人が30日の保存期間を付けて作る。EC2 にロググループを作る権限を渡さない（spec FR-016） |
| ログストリームの名前 | 付けない（既定：コンテナの ID） | デプロイのたびに新しいストリームになる。同じストリームを2つのコンテナが使わない（公式の注意） |

- 送る役は Docker（dockerd）で、AWS の権限は EC2 のロール（インスタンスプロファイル）から取る。アプリには AWS の権限も部品も足さない（公式）。
- `docker logs`・`docker compose logs` は、awslogs にしても使える（dual logging。既定で有効。公式）。CI の deploy のジョブが失敗のときに出す `docker compose logs --tail 100 app` もそのまま使える。
- **公式**：https://docs.docker.com/engine/logging/drivers/awslogs/ 、https://docs.docker.com/engine/logging/configure/ 、https://docs.docker.com/engine/logging/dual-logging/

### ほかの案

| 案 | 採らなかった理由 |
|---|---|
| CloudWatch エージェントを EC2 に入れ、Docker のログのファイルを読ませる | EC2 に入れて設定する作業（人の作業）が増える。設定がリポジトリの外に残り、デプロイで管理できない |
| アプリの中から送る（Logback の CloudWatch 用の部品） | アプリに AWS の部品と権限の扱いが入り、手元・CI でも設定が要る。原則VIII（作りすぎない）に合わない |
| ロググループを Docker に作らせる（`awslogs-create-group=true`） | 保存期間を付けられず、無期限で残る（料金がかさむ）。EC2 にロググループを作る権限が要る |

## R3 AWS に送れないときもアプリが止まらないこと（spec FR-008）

### 決めたこと

`mode: non-blocking` にする（R2）。

### 確かめたこと（手元で確認）

送り先を手元のつながらない住所（`awslogs-endpoint=http://127.0.0.1:9`）にし、AWS の権限もない状態で、`alpine` のコンテナを起動した。

| `mode` | 結果 |
|---|---|
| `blocking`（既定） | **コンテナが起動しなかった**（`failed to initialize logging driver: failed to create Cloudwatch log stream ... no EC2 IMDS role found`、終了コード 125） |
| `non-blocking` | コンテナは起動し、最後まで動いた（終了コード 0） |

- つまり、既定の `blocking` のままだと、人の AWS の設定（権限・ロググループ）より先にデプロイしたとき、アプリが起動しない。`non-blocking` は必須とする。
- 公式の文書には、起動のときに送れなかったときの動きは書かれていない（configure・awslogs の両方を読んで確かめた）。そのため、この手元の結果を根拠とする。
- EC2 の Docker の版は 25.0.18（2026-12-22 に人が確かめた。quickstart.md C9）。この版で確かめたのは、ログが AWS に届くことと、EC2 の中でも `docker logs` で読めることの2つ。AWS に送れないときもアプリが起動すること（上の表）は手元だけで確かめていて、EC2 の版では**未確認**。
- 起動のときにストリームを作れなかったあと、Docker が後から作り直して送り始めるかは**未確認**。手順書では、AWS の設定のあとにアプリのコンテナを作り直す（`docker compose ... up -d --force-recreate app`）ことにする。公式に「Docker は AWS の権限をコンテナの起動のときに読む」とあるため、権限を足したあとも作り直しが要る。
- バッファがいっぱいになったら、新しいログは捨てられる（公式）。アプリは止まらない。

## R4 ログの形と、ERROR の数え方（spec FR-009・FR-010）

### 決めたこと

本番だけ、ログを1行1件の JSON（Spring Boot の構造化ログ、`logstash` の形）にする。`compose.prod.yaml` の `app` の環境変数で `LOGGING_STRUCTURED_FORMAT_CONSOLE: logstash` を渡す。手元と CI のログは今の文のまま。

- 水準は `"level":"ERROR"` の項目に入る。ERROR の数は、CloudWatch のメトリクスフィルター `{ $.level = "ERROR" }` で数える。文の中に「error」という言葉があっても数えない（spec Assumptions）。
- エラーの詳しい記録（スタックトレース）は `"stack_trace"` の項目に入り、1件の中に収まる。何行にもわたらないので、1回の ERROR を何件にも数えない（spec FR-010）。
- **手元で確認**：DB のない状態で jar を `LOGGING_STRUCTURED_FORMAT_CONSOLE=logstash` で起動した。出たログ 11 行はすべて JSON で、ERROR は1件（`"message":"Application run failed"`、`"level":"ERROR"`）。スタックトレースは、その1件の `stack_trace` の中に入っていた。

### ほかの案

| 案 | 採らなかった理由 |
|---|---|
| 今の文の形のまま送り、`awslogs-multiline-pattern` でスタックトレースをまとめる | 正規表現が外れると、スタックトレースの1行ずつが別のログになる。文の形のまま「ERROR」を数えると、文の中の言葉にも当たるおそれがある |
| `ecs` の形の JSON | 水準の項目の入れ方（`log.level` の入れ子か、点の付いた名前か）を、この版で確かめていない。`logstash` は手元で `level` の項目を確かめた |
| 手元でも JSON にする | 人が手元で読みにくくなる。本番だけで足りる |

## R5 EC2 を止めるとき・起動するときの順番と ERROR（spec Edge Cases・FR-012）

### 今の動き

- EC2 は、使わない時間に人が止めている（ADR 0009）。止めると OS が止まり、Docker が動いているコンテナを止める。起動すると、`restart: unless-stopped` のコンテナを Docker が起動し直す。
- **推測**：Docker が起動し直すときは、compose の `depends_on`（DB の準備ができてからアプリを起動する）は効かない。`depends_on` は `docker compose up` のときに compose が見るもので、Docker が自分で起動し直すときは compose を通らないため。そのため、EC2 の起動のときに、アプリが DB より先に起動することがある。
- 止めるときも、Docker はアプリと DB をほぼ同時に止めると推測している（同じ理由。compose の順番は通らない）。

### 確かめたこと（手元で確認）

| 試したこと | 結果 |
|---|---|
| DB がない状態でアプリを起動（今の設定） | **ERROR が1件出て、アプリが止まった**（`Application run failed`）。`restart: unless-stopped` なので、EC2 では DB の準備ができるまで起動し直しを繰り返し、そのたびに ERROR が出ると推測する |
| アプリを先に起動し、12 秒後に DB を起動（`SPRING_DATASOURCE_HIKARI_INITIALIZATIONFAILTIMEOUT=90000`） | アプリは DB を待って起動した（14 秒）。**WARN・ERROR は0件** |
| 動いているアプリと DB を同時に止めた（アプリに SIGTERM、同時に `docker compose stop db`。止める最中に画面の操作はない） | **WARN・ERROR は0件**。アプリは `Graceful shutdown complete` のあと、DB へのつなぎを閉じて止まった |

### 決めたこと

- **止める順番は決めない**（今のまま、EC2 を止める）。同時に止めても ERROR は出なかった。アプリを先に止める手順（SSM で `docker compose stop app`）にすると、`unless-stopped` のため、次に EC2 を起動したときにアプリが起動しなくなる。手間と危険のほうが大きい。
- **起動のときの ERROR は、DB を待つ設定でなくす**。本番だけ、`compose.prod.yaml` の `app` の環境変数で `SPRING_DATASOURCE_HIKARI_INITIALIZATIONFAILTIMEOUT: 60000`（60秒）を渡す。アプリは最初につなぐときに、DB の準備ができるまで最大 60 秒待つ。60 秒たっても DB につながらないときは、今と同じく ERROR を出して止まる（本当の障害は知らせる）。
- 止める最中に画面を使っていたときの ERROR は、確かめていない（**未確認**）。spec のとおり、出たら知らせる（FR-012）。
- EC2 での実際の動きは、quickstart.md の手順（EC2 を止めて起動し、ERROR のログが0件か見る）で確かめる。

### ほかの案

| 案 | 採らなかった理由 |
|---|---|
| 起動のときの ERROR を、そのまま知らせる | 毎朝 EC2 を起動するたびにメールが来るおそれがあり、本当の ERROR の知らせに気づきにくくなる |
| EC2 の起動のときに `docker compose up -d` を動かす仕組み（systemd など）を EC2 に足す | EC2 に人の作業が増え、設定がリポジトリの外に残る。DB を待つ設定1つで足りる |
| DB を待つ設定を `application.properties` に書く | 手元と CI の動きまで変わる。本番だけの困りごとなので、本番の compose に置く |

## R6 ログに個人情報が出ていないことの確かめ方（spec US1・FR-001〜FR-003）

### 決めたこと

2つの方法で確かめる。

1. **自動のテスト（残し続ける）**：`@SpringBootTest` と MockMvc（DB は Testcontainers）で、spec FR-001 の操作をすべて行い、そのあいだにアプリが出したログ（Spring Boot の `OutputCaptureExtension` で受け取る）に、入力した目立つダミーの値（氏名・生年月日・電話番号・勤務先・年収・担当者名・パスワード）が1つも入っていないことを確かめる。ログの形は文の形で確かめる。
   - 【2026-12-21 に変更（ユーザーが決定）】最初は「本番と同じ `logstash` の形でも確かめる」としていた。Spring のテストの文脈で JSON の形にする作りは、Logback が JVM で最初に起動した文脈の設定しか使わず、流れる順で結果が変わるのでやめた。
     JSON の形は、文の形と同じ文とスタックトレースを項目に入れるだけなので、個人情報の確かめは文の形で足りるとした。
     JSON の形そのもの（1行1件、一番外側の `level`）は `LogstashFormatTest` で Spring Boot の部品を直接動かして確かめる（ADR 0021）。
     JSON の形で出る MDC などの項目に、アプリが個人情報を入れていないことは、コードで確かめた（tasks.md T002）。
   - 先に、わざとダミーの値をログに出す一時的な行を足して、テストが落ちることを確かめる（テストが本当に見ていることの確認。確かめたら消す）。
   - 予期しないエラーは、DB の制約の違反（今は `logServerErrorDetail=false` で行の中身を消している。003 research R11-1）など、実際に起こりうる形で起こす。
2. **人の目での確かめ（1回）**：手元でアプリを本番と同じ JSON の形（`LOGGING_STRUCTURED_FORMAT_CONSOLE=logstash`）で動かし、quickstart.md の操作をダミーの値で行い、出たログを `grep` で探して0件であることを見る。

- 結果は tasks.md に残す（spec FR-002）。
- 見つかったときは、送り始める前に、テストを先に書いてから直す（spec FR-003、原則I）。
- 今のアプリのコードで、自分で書いているログは `InitialStaffCreator` の INFO 1か所だけで、個人情報は入れていない（2026-12-21 に `src/main/java` を読んで確かめた）。残りは Spring・Hikari・Flyway などの部品のログ。
- **推測**：Spring Security は、ログインの失敗を INFO 以上では書かない（DEBUG のみ）。テストで確かめる。

### ほかの案

| 案 | 採らなかった理由 |
|---|---|
| 人の目だけで1回確かめる | これからのコードの変更で個人情報が出るようになっても気づけない |
| ログに出る前に、個人情報らしい文字を伏せる仕組みを入れる | 今、出ているところがない。作りすぎ（原則VIII）。見つかったときに考える |

## R7 EC2 を止めている間にメールが来ないアラーム（spec FR-009〜FR-012a）

### 決めたこと

| 部品 | 設定 |
|---|---|
| メトリクスフィルター | ロググループ `/card-payment-simulator/app`、パターン `{ $.level = "ERROR" }`、名前空間 `CardPaymentSimulator`、メトリクス名 `AppErrorCount`、値 `1`、**既定値は空のまま**（ERROR がないときは何も記録しない） |
| アラーム | 統計 `合計（Sum）`、期間 5分、`1以上`、1回中1回で ALARM。**欠落データの扱いは「良好（notBreaching）」**。ALARM になったときだけ SNS に送る（OK・INSUFFICIENT_DATA のときは送らない） |
| SNS | トピック1つ、メールの宛先1つ（人が確認のリンクを押す） |

- **EC2 を止めている間**：ログが来ないので、メトリクスにデータがない。欠落データを「良好」として扱うので、アラームは ALARM にならず、メールは来ない。止めている時間の長さに関係しない（spec FR-012・SC-004）。ログが来ないことそのものでは知らせない。
- **まとめて知らせる（FR-011）**：アラームは、OK から ALARM に変わったときに1回だけ送る。ERROR が出続けても、ALARM のままならメールは増えない。ERROR のない5分があると OK に戻り、次の ERROR でまた1通来る。
- **10分以内（FR-009・SC-003）**：期間5分のため、通常は数分で届くと推測する（**推測**。quickstart.md で測る）。
- **メールの中身（FR-012a）**：SNS が送るアラームの決まった形のメール（アラームの名前・説明・状態が変わった理由と数・時刻・アラームの画面へのリンク）。ログの中身は入らない。アラームの説明に「アプリのログに ERROR が出た。ロググループ /card-payment-simulator/app を見る」と書く。
- **推測**：メトリクスフィルターの既定値を `0` にすると、ログが来ている間は0が記録される。ERROR だけを数えるので、空のままでよい。

### ほかの案

| 案 | 採らなかった理由 |
|---|---|
| 欠落データを「不足（missing）」のままにして、INSUFFICIENT_DATA でも知らせる | EC2 を止めるたびにメールが来る（spec FR-012 に反する） |
| 期間を1時間にしてメールの数をもっと減らす | ERROR から10分以内に届かない（spec FR-009） |
| EC2 の起動・停止に合わせて、アラームのアクションを止める・戻す | 人の作業か、そのための仕組みが増える。欠落データの扱いだけで足りる |

## R8 人がやる AWS の設定（spec FR-013・FR-016）

手順書（`docs/log-monitoring-setup.md`。実装のときに作る）に書く。値の `<REGION>`・`<ACCOUNT_ID>`・`<EMAIL>` などは置きかえる値として書く（spec FR-015）。

| 順番 | 設定 | 中身 | デプロイの前か |
|---|---|---|---|
| 1 | ロググループ | `/card-payment-simulator/app`、保存期間 30日（spec FR-006） | 前 |
| 2 | IAM | 今の EC2 のロール（SSM 用。ADR 0009）に、インラインポリシーを1つ足す。`logs:CreateLogStream`・`logs:PutLogEvents` だけを、`arn:aws:logs:<REGION>:<ACCOUNT_ID>:log-group:/card-payment-simulator/app:*` にだけ許す | 前 |
| 3 | EC2 の `.env` | `AWS_LOGS_REGION=<REGION>` を足す（SSM のセッションで） | 前（ないと compose が止まり、デプロイが失敗する。そのときは前のアプリが動き続ける） |
| 4 | SNS | トピックを作り、メールの宛先を足し、届いた確認のメールのリンクを押す | 後でよい |
| 5 | メトリクスフィルター・アラーム | R7 のとおり | 後でよい |
| 6 | 確かめる | quickstart.md の「EC2 で確かめる」 | 後 |

- 新しいロールは作らない。EC2 に付けられるロールは1つだけなので、今のロールに足す。
- ロググループを作る権限（`logs:CreateLogGroup`）は渡さない（R2）。
- 公式の文書が求める権限は `logs:CreateLogStream` と `logs:PutLogEvents` の2つ（公式）。
- やめるときは、5 → 4 → 3 → 2 → 1 の逆の順で外し、`compose.prod.yaml` の logging を戻してデプロイする。外したあとに、CloudWatch のロググループ・アラーム・カスタムメトリクスと、SNS のトピックが残っていないことを画面で見る。

## R9 料金の見積もり（spec FR-014・SC-006）

**公式**：https://aws.amazon.com/cloudwatch/pricing/ 、https://aws.amazon.com/sns/pricing/ （2026-12-21 に読んだ）。
ページに出ていたのは米国東部の値で、**東京リージョンの単価は読めなかった（未確認）**。使っているリージョン自体もリポジトリにない（**未確認**）。

| 項目 | 使う量（見込み） | 無料の枠 | 枠を超えたときの単価（米国東部） |
|---|---|---|---|
| ログの取り込み・保存・Logs Insights の読み取り | 月 10MB 未満（**推測**：ふだんのログは起動のときの数十行と操作ごとの少しだけ） | 3つ合わせて月 5GB | 取り込み 1GB あたり $0.50、保存 1GB あたり $0.03（料金の例から読んだ値。表では確かめていない） |
| メトリクスフィルターで作るメトリクス | 1つ | カスタムメトリクス 10個 | 1つあたり月 $0.30。フィルターで作るメトリクスがカスタムメトリクスに数えられるかは**未確認** |
| アラーム（標準の解像度） | 1つ | 10個 | 1つあたり月 $0.10 |
| SNS のメール | 月に数通 | **未確認**（ページから読めなかった） | **未確認** |

- 見込み：無料の枠に収まれば月 0 円。今のアカウントで、すでに使っているカスタムメトリクス・アラームの数は**未確認**（枠を使い切っていれば、上の単価がかかる）。
- 枠をすべて超えた場合でも、メトリクスとアラームで月 $0.40 ほど（円での額は為替によるため**未確認**）。spec SC-006 の目安（月 100 円未満）に収まる見込みだが、確かめるのは1か月後の請求（SC-006）。
- ログが急に増えたとき（ERROR が出続けるなど）は、取り込みの量が増える。予算のアラート（すでにある。金額は**未確認**）で気づく。
