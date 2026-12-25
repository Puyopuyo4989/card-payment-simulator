# 本番のログと ERROR の知らせの設定の手順（人が行う）

本番（EC2）のアプリのログを CloudWatch Logs に送り、ERROR が出たらメールで知らせるための、AWS の設定の手順。
決めたことと理由は [ADR 0021](adr/0021-ログと監視.md) と [specs/007-log-monitoring](../specs/007-log-monitoring/research.md) にある。
最後の節に、[本番のアプリが開けないとき](#本番のアプリが開けないとき)の確かめ方もある。

- AWS の設定は人が行う（constitution「権限が要る操作は人が行う」）。
- `<REGION>`・`<ACCOUNT_ID>`・`<EC2_ROLE_NAME>`・`<EMAIL>` は置きかえる値。**本物の値をリポジトリに書かない**（リポジトリは Public。constitution 原則IV・VII）。
- AWS の画面のメニューの名前は、2026-12-21 に書いたときには画面を見て確かめていなかった。2026-12-22 に人がこの手順書で設定し、アラームの作り方（ロググループの「メトリクスフィルター」のタブ）は画面で確かめた。ほかのメニューの名前が画面と合っているかは、記録がない（未確認）。名前が違っていたら、この手順書を直す。
- 2026-12-22 に、人がこの手順書で設定したときに足りなかったところを直した（アラームの作り方、`compose.prod.yaml` の置き場所、C9 のログの見方。`specs/007-log-monitoring/tasks.md` の T016）。

## 順番

| 順番 | 設定 | いつ |
|---|---|---|
| 1 | ロググループ | **マージの前** |
| 2 | EC2 のロールに、ログを送る権限を足す | **マージの前** |
| 3 | EC2 の `.env` に `AWS_LOGS_REGION` を足す | **マージの前** |
| 4 | SNS のトピックとメールの宛先 | マージの後でよい |
| 5 | メトリクスフィルターとアラーム | マージの後でよい |
| 6 | 確かめる | 4・5 の後 |

1〜3 を忘れてマージすると、デプロイが失敗する（3 がないと compose が止まる）。そのときも、前のアプリは動き続ける。
1〜3 を済ませてから、GitHub の Actions で deploy のジョブを流し直す。

1・2 の前にデプロイされても、アプリは起動する（ログを送る方式を `non-blocking` にしているため）。ただし、その間のログは送られない。
1・2 を済ませたら、次の「アプリのコンテナを作り直す」を行う。

## 1. ロググループを作る（マージの前）

CloudWatch の画面 → ロググループ → ロググループを作成。

| 項目 | 値 |
|---|---|
| 名前 | `/card-payment-simulator/app` |
| 保存期間 | 30日（1か月） |

保存期間を付けないと、ログが無期限に残り、料金がかさむ。

## 2. EC2 のロールに、ログを送る権限を足す（マージの前）

IAM の画面 → ロール → 今の EC2 に付いているロール（SSM のために作ったもの。ADR 0009）→ 許可を追加 → インラインポリシーを作成。
EC2 に付けられるロールは1つだけなので、新しいロールは作らない。

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": ["logs:CreateLogStream", "logs:PutLogEvents"],
      "Resource": "arn:aws:logs:<REGION>:<ACCOUNT_ID>:log-group:/card-payment-simulator/app:*"
    }
  ]
}
```

- この2つの操作と、このロググループだけを許す。ロググループを作る権限（`logs:CreateLogGroup`）は渡さない。
- ポリシーの名前は、たとえば `card-payment-simulator-app-logs`。

## 3. EC2 の `.env` に `AWS_LOGS_REGION` を足す（マージの前）

SSM のセッションマネージャーで EC2 に入り、`/opt/card-payment-simulator/.env` の最後に1行足す。

```bash
echo 'AWS_LOGS_REGION=<REGION>' | sudo tee -a /opt/card-payment-simulator/.env
grep '^AWS_LOGS_REGION=' /opt/card-payment-simulator/.env
```

`<REGION>` は、1 のロググループを作ったリージョン（例：東京なら `ap-northeast-1`）。

## アプリのコンテナを作り直す（1〜3 とデプロイの後）

Docker は、ログを送る権限を、コンテナを起動したときに読む。権限を足す前に起動したコンテナは、作り直すまで送らないことがある（未確認。作り直せば確実）。

EC2 の `compose.prod.yaml` は、CI の deploy のジョブが置く `/opt/card-payment-simulator/compose.prod.yaml` にある。
置き場所が分からないときは、EC2 で次を流すと、動いている compose のプロジェクトと、使っている設定ファイルの場所（`CONFIG FILES` の列）が出る。

```bash
sudo docker compose ls
```

```bash
cd /opt/card-payment-simulator
# 今動いているアプリのイメージのタグ（コミットのハッシュ）を、compose を通さずに取る。
# compose.prod.yaml は IMAGE_TAG がないと止まるので、compose の ps では取れない
export IMAGE_TAG=$(sudo docker ps \
  --filter label=com.docker.compose.project=card-payment-simulator \
  --filter label=com.docker.compose.service=app \
  --format '{{.Image}}' | cut -d: -f2)
echo "IMAGE_TAG=[$IMAGE_TAG]"
```

`IMAGE_TAG=[…]` の中が、コミットのハッシュ1つであることを目で確かめてから、次を流す。空のときや、2つ以上あるときは流さない
（compose のプロジェクトの名前は、置き場所のフォルダの名前 `card-payment-simulator` になる）。

```bash
sudo -E docker compose -f compose.prod.yaml up -d --force-recreate app
```

## 4. SNS のトピックとメールの宛先（マージの後でよい）

SNS の画面 → トピック → トピックの作成。

| 項目 | 値 |
|---|---|
| タイプ | スタンダード |
| 名前 | `card-payment-simulator-alerts` |

作ったトピック → サブスクリプションの作成 → プロトコル「Eメール」、エンドポイント `<EMAIL>`。
届いた確認のメールの **リンクを押す**。押すまで、知らせは届かない。

## 5. メトリクスフィルターとアラーム（マージの後でよい）

### メトリクスフィルター

CloudWatch の画面 → ロググループ → `/card-payment-simulator/app` → メトリクスフィルター → メトリクスフィルターを作成。

| 項目 | 値 |
|---|---|
| フィルターパターン | `{ $.level = "ERROR" }` |
| フィルター名 | `app-error` |
| メトリクス名前空間 | `CardPaymentSimulator` |
| メトリクス名 | `AppErrorCount` |
| メトリクス値 | `1` |
| デフォルト値 | **空のまま**（ERROR がないときは何も記録しない） |

本番のログは1行1件の JSON なので、`level` が `ERROR` のログだけを数える。文の中の「error」という言葉では数えない。

### アラーム

CloudWatch の画面 → ロググループ → `/card-payment-simulator/app` → 「メトリクスフィルター」のタブ → 上で作った `app-error` を選ぶ → アラームを作成。
メトリクス `CardPaymentSimulator` / `AppErrorCount` が選ばれた状態で、アラームの設定に進む。

CloudWatch の画面の「アラーム → アラームの作成」から始めると、メトリクスを選ぶ画面に、メトリクスフィルターで作ったメトリクスが出てこなかった（2026-12-22。出てこなかった理由は未確認）。ロググループの「メトリクスフィルター」のタブから作る。

| 項目 | 値 |
|---|---|
| 統計 | 合計（Sum） |
| 期間 | 5分 |
| 条件 | 1 以上（>=） |
| アラームを実行するデータポイント | 1 / 1 |
| 欠落データの処理 | **欠落データを良好（しきい値を超えていない）として処理** |
| 通知 | 「アラーム状態」のときだけ、4 のトピックに送る（OK・データ不足では送らない） |
| 名前 | `card-payment-simulator-app-error` |
| 説明 | `アプリのログに ERROR が出た。CloudWatch のロググループ /card-payment-simulator/app を見る` |

- **欠落データを「良好」にする**ので、EC2 を止めている間（ログが来ない間）はメールが来ない。何時間・何日止めても同じ。
- その裏返しで、アプリが落ちてログが出なくなったときも、メールは来ない（ADR 0021 の弱点）。
- ERROR が出続けても、アラームが ALARM のままならメールは増えない。ERROR のない5分のあと、また ERROR が出たら1通来る。
- メールには、アラームの名前・説明・時刻・数が入る。ログの中身は入らない。

## 6. 確かめる

[specs/007-log-monitoring/quickstart.md](../specs/007-log-monitoring/quickstart.md) の「C. EC2」の C1〜C10 を行う。結果は [tasks.md](../specs/007-log-monitoring/tasks.md) の T017 に書く。

### C5：ERROR を1件出す方法

アプリに ERROR をわざと出すための画面や API は作らない（constitution 原則VIII）。
代わりに、AWS の CLI（CloudShell）で、同じロググループに **確かめ用のストリーム** を作り、ERROR の形のログを1件書く。メトリクスフィルターから先（数える → アラーム → メール）を確かめられる。

```bash
REGION=<REGION>   # 1 のロググループを作ったリージョン
STREAM=manual-check-$(date +%Y%m%d%H%M%S)
aws logs create-log-stream --region "$REGION" --log-group-name /card-payment-simulator/app --log-stream-name "$STREAM"
aws logs put-log-events --region "$REGION" --log-group-name /card-payment-simulator/app --log-stream-name "$STREAM" \
  --log-events '[{"timestamp":'"$(date +%s000)"',"message":"{\"level\":\"ERROR\",\"message\":\"manual check\"}"}]'
date   # 書いた時刻。メールの届いた時刻と比べる（10分以内。spec SC-003）
```

- 人の AWS のログインの権限で行う（EC2 のロールではない）。
- アプリからログが届くこと（送るところ）は、C1 で確かめる。

### C9：EC2 でアプリのログを見る方法

人が EC2（SSM のセッションマネージャー）で見るときは、compose を通さずに Docker で見る。

```bash
sudo docker ps                              # アプリのコンテナの名前（NAMES の列）を調べる
sudo docker logs --tail 5 <コンテナの名前>
```

`docker compose -f compose.prod.yaml logs --tail 100 app` の形は、CI の deploy のジョブが使うもの（`IMAGE_TAG` を渡している）。
`compose.prod.yaml` は `IMAGE_TAG` がないと止まるので、人が EC2 でそのまま流しても動かない。

## やめるとき

5 → 4 → 3 → 2 → 1 の逆の順で外す。

1. アラームとメトリクスフィルターを消す。
2. SNS のサブスクリプションとトピックを消す。
3. `compose.prod.yaml` の `logging` と、足した環境変数2つを戻す PR を作り、マージしてデプロイする。そのあと、EC2 の `.env` から `AWS_LOGS_REGION` の行を消す。
4. EC2 のロールから、2 のインラインポリシーを消す。
5. ロググループを消す。

外したあと、CloudWatch のロググループ・アラーム・メトリクス（`CardPaymentSimulator`）と、SNS のトピックが残っていないことを画面で見る。
メトリクスは、新しいデータが来なくなってから、しばらく画面に残る（消えるまでの時間は未確認）。

## 料金の見積もり

2026-12-21 に、公式の料金のページ（[CloudWatch](https://aws.amazon.com/cloudwatch/pricing/)、[SNS](https://aws.amazon.com/sns/pricing/)）を読んだ。
ページに出ていたのは米国東部の値で、**東京リージョンの単価は未確認**。

| 項目 | 使う量（見込み） | 無料の枠 | 枠を超えたときの単価（米国東部） |
|---|---|---|---|
| ログの取り込み・保存・Logs Insights の読み取り | 月 10MB 未満（推測） | 3つ合わせて月 5GB | 取り込み 1GB あたり $0.50、保存 1GB あたり $0.03（料金の例から読んだ値） |
| メトリクスフィルターで作るメトリクス | 1つ | カスタムメトリクス 10個 | 1つあたり月 $0.30（カスタムメトリクスに数えられるかは未確認） |
| アラーム（標準の解像度） | 1つ | 10個 | 1つあたり月 $0.10 |
| SNS のメール | 月に数通 | 未確認 | 未確認 |

- 無料の枠に収まれば、月 0 円の見込み。このアカウントで、すでに使っているカスタムメトリクス・アラームの数は未確認。
- 枠をすべて超えても、メトリクスとアラームで月 $0.40 ほど（円の額は為替によるため未確認）。目安は月 100 円未満（spec SC-006）。
- 実際の額は、設定してから1か月後の請求で、CloudWatch と SNS の行を見て確かめる。
- ERROR が出続けるなどで、ログが急に増えると取り込みの料金が増える。すでに用意してある予算のアラート（金額は未確認）で気づく。

## 本番のアプリが開けないとき

ブラウザで本番のアプリの画面が出ないときは、次の順に確かめる。

- 2026-12-24 に、自分の IP アドレスが変わったために、セキュリティグループで止められて開けなくなったことがあった（2 で直る）。
- IP アドレス・アカウント ID・インスタンス ID などの本物の値は、この手順書にも、Issue・PR にも書かない（リポジトリは Public。constitution 原則VII）。
- AWS の画面のメニューの名前は、この節を書いたときに画面で確かめていない（未確認）。違っていたら直す。

1. **EC2 が動いているか**

   EC2 の画面 → インスタンス → このアプリのインスタンスの「インスタンスの状態」が「実行中」か。
   使わない時間は止める運用なので（ADR 0009）、「停止済み」なら起動する。起動したら、3 のパブリック IP を見直す。
   アプリと DB のコンテナは `restart: unless-stopped`（`compose.prod.yaml`）なので、EC2 を起動すると自動で動き出す。起動の直後は、立ち上がるまで少し待つ（待つ時間は未確認）。
2. **自分の IP アドレスが変わっていないか**

   家のネットワークなどの IP アドレスは、知らないうちに変わることがある。セキュリティグループは、8080 番を自分の IP アドレスだけに開けているので、変わると開けなくなる。
   EC2 の画面 → インスタンス → 「セキュリティ」のタブ → セキュリティグループ → インバウンドルールを編集 → 8080 番の行の「ソース」を「マイ IP」で選び直して保存する。
   - 前の IP アドレスの行は残さない（足すのではなく、選び直す）。使わなくなった IP アドレスに開けたままになるため。
   - 8080 番の行が2つ以上あるときは、自分の今の IP アドレス以外の行は、何のための行か確かめてから消す。
   - ソースを `0.0.0.0/0`（だれからでも）にはしない。認証の入っていない画面もあり、HTTPS も入れていないため（ADR 0015）。
3. **EC2 のパブリック IP アドレスが変わっていないか**

   EC2 を止めて起動すると、パブリック IP アドレスが変わることがある。EC2 の画面 → インスタンス → 「パブリック IPv4 アドレス」を見て、ブラウザで開いているアドレスと同じかを確かめる。
4. **アドレスの形が合っているか**

   `http://`（`https://` ではない。ADR 0015）で始まり、最後に `:8080` が付いているか。形は `http://<EC2 のパブリック IP アドレス>:8080`。
   ブラウザが勝手に `https://` に直すことがあるので、アドレス欄の中身を見て確かめる。

4 まで合っていても開けないときは、SSM のセッションマネージャーで EC2 に入り、アプリのコンテナが動いているかと、そのログを見る（上の「C9：EC2 でアプリのログを見る方法」）。
