# 約束：ERROR の知らせ（007）

人が AWS に設定するもの。理由は [research.md](../research.md) の R7・R8、形は [data-model.md](../data-model.md)。

## 入ってくるもの

ロググループ `/card-payment-simulator/app` に届いた、1行1件の JSON のログ（`"level"` の項目を持つ）。

## 数える決まり

- `"level"` が `"ERROR"` のログ1件で、`AppErrorCount` に1を足す。
- `WARN`・`INFO` などは数えない。文（`message`）の中の「ERROR」という言葉では数えない。
- スタックトレースは1件の中にあるので、1回の ERROR は1と数える。

## 知らせ

| 場面 | メール |
|---|---|
| 5分のうちに ERROR が1件以上（直前が OK） | 1通 |
| ERROR が出続けている（ALARM のまま） | 来ない |
| ERROR のない5分のあと、また ERROR | 1通 |
| ERROR がない（WARN・INFO だけ） | 来ない |
| EC2 を止めている（ログが来ない） | 何時間・何日でも来ない |

## メールに入るもの・入らないもの

- 入る：アラームの名前と説明、ALARM になった時刻、状態が変わった理由（数）、アラームの画面へのリンク。説明に、見るロググループの名前を書く。
- 入らない：ログの中身、個人情報（spec FR-012a）。
