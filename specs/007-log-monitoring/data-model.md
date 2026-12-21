# データの形：本番のログを残し、ERROR をメールで知らせる（007）

**Date**: 2026-12-21 | **Spec**: [spec.md](spec.md) | **Research**: [research.md](research.md)

この機能は、DB の表も API も変えない。ここでは、spec の Key Entities を、実際の設定とログの形に当てはめる。

## アプリのログ（1件）

本番だけ、1行1件の JSON（Spring Boot の構造化ログ、`logstash` の形。research R4）。主な項目：

| 項目 | 例 | 使い道 |
|---|---|---|
| `@timestamp` | `2026-12-21T05:14:48.720Z`（UTC） | 時刻で絞り込む |
| `level` | `ERROR`・`WARN`・`INFO` | ERROR を数える（メトリクスフィルター） |
| `logger_name` | `org.springframework.boot.SpringApplication` | どこで出たか |
| `message` | `Application run failed` | 文 |
| `stack_trace` | （エラーの詳しい記録。ERROR などのときだけ） | 1件の中に収まる（spec FR-010） |

- 個人情報を含んではならない（spec FR-001、research R6 のテストで確かめる）。
- 手元と CI のログは、今の文の形のまま。

## ログの置き場（ロググループ）

| 項目 | 値 |
|---|---|
| 名前 | `/card-payment-simulator/app` |
| 保存期間 | 30日（spec FR-006） |
| 作る人 | 人（research R8 の1） |
| ログストリーム | コンテナごとに1つ（名前はコンテナの ID）。デプロイのたびに増える |

## ERROR を数える決まり（メトリクスフィルター）

| 項目 | 値 |
|---|---|
| パターン | `{ $.level = "ERROR" }` |
| メトリクス | 名前空間 `CardPaymentSimulator`、名前 `AppErrorCount`、値 `1` |
| 既定値 | 空（ERROR がないときは何も記録しない） |

## 知らせの決まり（アラーム）

| 項目 | 値 |
|---|---|
| 統計・期間 | 合計（Sum）、5分 |
| 条件 | 1以上が、1回中1回 |
| 欠落データ | 良好（notBreaching）。EC2 を止めている間は ALARM にならない |
| アクション | ALARM になったときだけ、SNS のトピックに送る |

### 状態の移り変わり

```text
INSUFFICIENT_DATA（作った直後）──データなし──▶ OK
OK ──5分の合計が1以上──▶ ALARM（メールを1通）
ALARM ──ERROR のない5分、またはデータなし──▶ OK（メールは送らない）
```

## メールの宛先（SNS）

- トピック1つ、メールの宛先1つ。アドレスはリポジトリに書かない（spec FR-015）。
- 宛先は、確認のメールのリンクを押すまで受け取れない。

## 手順書

`docs/log-monitoring-setup.md`（実装のときに作る）。中身は research R8・R9 と spec FR-013・FR-014。
