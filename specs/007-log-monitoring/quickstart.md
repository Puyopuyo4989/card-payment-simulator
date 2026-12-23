# 確かめ方：本番のログを残し、ERROR をメールで知らせる（007）

**Date**: 2026-12-21 | **Spec**: [spec.md](spec.md) | **Research**: [research.md](research.md)

手元で確かめること（A・B）と、人が AWS を設定したあとに EC2 で確かめること（C）に分ける。
値（氏名など）はすべて架空のダミーを使う（原則IV）。

## A. 手元：ログに個人情報が出ない（US1、spec FR-001・SC-005）

1. 自動のテスト（research R6 の1）が通る：`./mvnw --batch-mode verify`
2. 人の目で1回確かめる（research R6 の2）：
   ```bash
   docker compose up -d db
   LOGGING_STRUCTURED_FORMAT_CONSOLE=logstash ./mvnw spring-boot:run 2>&1 | tee logs/007-pii-check.log
   ```
   - 画面で、目立つダミーの値（例：氏名「ログ確認 太郎」、電話番号「090-0000-1234」、勤務先「ログ確認商事」）を使い、spec FR-001 の操作をすべて行う
   - アプリを止めてから、入力した値を1つずつ探し、どれも0件であることを見る：
     ```bash
     grep -c -e 'ログ確認' -e '090-0000-1234' logs/007-pii-check.log
     ```
   - 結果（行った操作・探した値・件数）を tasks.md に書く（spec FR-002）
   - `logs/` は git の管理外。ログはコミットしない

## B. 手元：本番の設定で、アプリが止まらない（spec FR-008・Edge Cases）

research R3・R5 で 2026-12-21 に確かめた内容を、実装のあとにもう一度確かめる。AWS にはつながない。

| 確かめること | やり方 | 期待 |
|---|---|---|
| AWS に送れなくても起動する | `awslogs-endpoint=http://127.0.0.1:9` と `mode=non-blocking` でコンテナを起動（research R3） | 起動する |
| DB より先に起動しても ERROR が出ない | `SPRING_DATASOURCE_HIKARI_INITIALIZATIONFAILTIMEOUT=60000` でアプリを先に起動し、あとから DB を起動（research R5） | 起動し、WARN・ERROR が0件 |
| 同時に止めても ERROR が出ない | アプリに SIGTERM、同時に DB を止める（research R5） | WARN・ERROR が0件 |

## C. EC2：人が AWS を設定したあと（US2・US3）

手順書（`docs/log-monitoring-setup.md`）の順に設定してから行う。

| # | 確かめること | やり方 | 期待 |
|---|---|---|---|
| C1 | ログが読める（SC-001・FR-007） | CloudWatch のロググループ `/card-payment-simulator/app` を開く | アプリのログ（起動のログなど）が見える（アプリは、ふつうの操作ではログを書かない。2026-12-22 に「操作のログが見える」から直した）。時刻と文字（`ERROR`）で絞り込める。アプリのログが1件ずつ JSON で、`level` の項目がある（ERROR を数える決まりが頼っている） |
| C2 | デプロイしても残る（SC-001） | main にマージしてデプロイしたあと、もう一度見る | デプロイの前と後のストリームの両方が読める |
| C3 | 3分で ERROR を見つけられる（SC-002） | 画面を開いてから、直近1時間の ERROR を探す（Logs Insights で `filter level = "ERROR"`） | 3分以内 |
| C4 | 時刻の表示 | 画面の時刻の表示を UTC と日本時間で切りかえる | 日本時間で読めるかを記録する（T017 で、日本時間で読めることを確かめた） |
| C5 | ERROR でメールが届く（SC-003・FR-012a） | ERROR を1件出す（出し方は手順書で決める）。出した時刻とメールの届いた時刻を記録する | 10分以内に1通。中身にログと個人情報がない |
| C6 | 続けて出ても数通（FR-011） | ERROR を短い間に3件出す | 1通 |
| C7 | 起動のとき ERROR が出ない（research R5） | EC2 を止めて起動し、起動のあとの10分間の ERROR のログを数える | 0件。メールは来ない |
| C8 | 止めている間メールが来ない（SC-004） | ふだんどおり夜に EC2 を止め、次の朝までメールを見る | 0通 |
| C9 | AWS に送れなくても止まらない（FR-008）。CI の deploy が失敗のときに出すログも読める | EC2 の Docker の版を記録する（`docker version`）。手元の結果（research R3）と同じ動きかは、版を見て判断する。あわせて、EC2 で `sudo docker ps` でアプリのコンテナの名前を調べ、`sudo docker logs --tail 5 <コンテナの名前>` でログが出ることを見る（awslogs でも Docker の dual logging で読める）。`docker compose -f compose.prod.yaml logs --tail 100 app` の形は CI の deploy のジョブが使うもので、`IMAGE_TAG` を渡すため動く。人が EC2 で `IMAGE_TAG` なしに流すと、compose が止まって動かない（2026-12-22 に確かめた） | 版を記録した。ログが5行出た |
| C10 | 料金（SC-006） | 1か月後の請求で CloudWatch と SNS の額を見る | 月 100 円未満 |
