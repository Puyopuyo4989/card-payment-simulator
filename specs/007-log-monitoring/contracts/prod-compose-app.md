# 約束：本番の compose のアプリの設定（007）

`compose.prod.yaml` の `app` に足す設定。テスト（`compose.prod.yaml` を読んで確かめるもの）で守る。
理由は [research.md](../research.md) の R2〜R5。

## logging

| 設定 | 値 | 守ること |
|---|---|---|
| `driver` | `awslogs` | — |
| `options.awslogs-group` | `/card-payment-simulator/app` | — |
| `options.awslogs-region` | `${AWS_LOGS_REGION:?…}` | リージョンを直接書かない（spec FR-015） |
| `options.mode` | `non-blocking` | **必須**。`blocking` だと AWS に送れないときにアプリが起動しない（R3） |
| `options.max-buffer-size` | `4m` | — |
| `options.awslogs-create-group` | 書かない | ロググループを Docker に作らせない（R2・R8） |

- `db` には `logging` を書かない（spec FR-005。DB のログは送らない）。

## environment（足すもの）

| 名前 | 値 | 理由 |
|---|---|---|
| `LOGGING_STRUCTURED_FORMAT_CONSOLE` | `logstash` | ログを1行1件の JSON にする（R4） |
| `SPRING_DATASOURCE_HIKARI_INITIALIZATIONFAILTIMEOUT` | `60000` | EC2 の起動のとき、DB を最大60秒待ち、ERROR を出さない（R5） |

## .env.example（足すもの）

| 名前 | 中身 |
|---|---|
| `AWS_LOGS_REGION` | ロググループのあるリージョン（例の値だけを書く） |
