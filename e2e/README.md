# E2E テスト

本物のブラウザ（Chromium）で、アプリを動かして確かめる。決めたことと理由は [ADR 0016](../docs/adr/0016-E2Eテスト.md)。

## テスト（6ファイル・9本）

画面・サーバー・DB をつながないと確かめられない動きに絞っている。テストの準備と「ほかの担当者の操作」は API（`tests/api.ts`）で行い、確かめたい操作だけを画面（`tests/ui.ts`）で行う。

| ファイル                                 | 確かめること                                                                                             |
| ---------------------------------------- | -------------------------------------------------------------------------------------------------------- |
| `tests/correction-conflict.spec.ts`      | 差し戻しで 409 になったとき、詳細が審査中に読み直されても 409 のメッセージが残る（003 FR-029）           |
| `tests/error-page.spec.ts`               | ログインしていないときに `/login` を開くと、アプリの「ページが見つかりません」の画面が出る（004 FR-023） |
| `tests/logout-relogin.spec.ts`           | ログアウトして、すぐもう一度ログインしても 403 にならずにログインできる（004 US3-1・FR-007）             |
| `tests/session-expired.spec.ts`          | 期限が切れたあとに状態を変えると、変更されずに期限切れのログインの画面になる（004 US3-4・US3-5・FR-009） |
| `tests/simulation-without-login.spec.ts` | ログインせずに分割払いを計算すると、結果が出る（004 FR-002・SC-004）                                     |
| `tests/text-zoom-overflow.spec.ts`       | 幅 320px・文字 200% で、分割払いとリボ払いの結果・申込の一覧・申込の詳細が横にはみ出さない（001 FR-023） |

## 準備（ふだんは自動）

作業環境の箱（devcontainer）を作るときに、`.devcontainer/post-create.sh` が、依存とブラウザ（Chromium）と OS の部品を入れる。
ブラウザは `~/.cache/ms-playwright` に入る（約 700MB）。

箱を作ったときに入れられなかった（post-create.sh が `!! Playwright のブラウザを入れられなかった` と表示した）ときは、手で入れる。

```bash
cd e2e
npm ci
npx playwright install --with-deps chromium
```

## 流し方

1. 起動しているアプリ（`spring-boot:run`・`npm run dev`・`java -jar`）を止める。
2. リポジトリの直下で `./mvnw verify` を流し、`target/*.jar` を作る（E2E はこの jar を使う）。
3. verify が終わってから、E2E を流す。**verify と同時に流さない**（メモリ不足のおそれ。CLAUDE.md）。

```bash
cd e2e
npm test
```

`npm test`（`scripts/run.sh`）は、E2E 専用の DB（ポート 5433）を作り、アプリをポート 8081 で起動してテストを流し、終わったらアプリと DB を片づける。
失敗すると、`test-results/` にトレースが残る（`npx playwright show-trace <trace.zip のパス>` で見られる）。

## 終わったあとの確かめ（verify を流す前に）

アプリと DB が残っていないことを確かめる。どちらも何も出なければよい。

```bash
docker ps -a --filter name=card-payment-e2e-db --format '{{.Names}}'
pgrep -af 'java -jar' | grep -v pgrep
```

途中で止めて DB が残ったときは、`docker rm -f card-payment-e2e-db` で消す。

## CI

PR と main への push で、`verify` のあとに、別のジョブ `e2e` が流れる（`.github/workflows/ci.yml`）。`verify` で作った jar を使う。

- **必須のチェック**（2026-12-15 に Ruleset に足した。ADR 0016）：落ちると PR をマージできない。
  main では、`deploy` が `e2e` の通過を待つので、落ちると本番に出ない。
- 落ちたときは、トレースが成果物 `e2e-test-results` に7日残る。ダウンロードして `npx playwright show-trace <trace.zip のパス>` で見る。
- テストの中身と関係ない理由（ブラウザの取得の失敗など）で落ちたときは、まずジョブをやり直す。落ち続けてマージできないときの逃げ道は、ADR 0016 の「落ち続けたとき」。

## 整形

`e2e/` は、ファイルを変えたときの自動の整形の対象外。変えたら確かめる。

```bash
cd e2e
npm run format:check
```
