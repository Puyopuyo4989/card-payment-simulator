# 0019 Dependabot：版の更新とセキュリティの修正の PR

## 状態

Accepted（2026-12-15）

## 背景

- 部品・道具・イメージは、公開から7日以上たった版に固定している（[0008](0008-品質の多層防御.md)）。新しい版が出たかを人が見に行き、公開日とハッシュを調べて書き換えているので、手間がかかり、上げ忘れる。
- 危ない穴が見つかったときに、気づく仕組みがない（2026-12-15 の時点で、Dependabot alerts も security updates も無効だった）。
- GitHub の Dependabot は、版の更新（version updates）とセキュリティの修正（security updates）の PR を作る。

確かめた公式の説明（2026-12-15）：

- [Dependabot options reference](https://docs.github.com/en/code-security/dependabot/working-with-dependabot/dependabot-options-reference)
- [Optimizing the creation of pull requests for Dependabot version updates](https://docs.github.com/en/code-security/dependabot/dependabot-version-updates/optimizing-pr-creation-version-updates)
- [Configuring Dependabot security updates](https://docs.github.com/en/code-security/dependabot/dependabot-security-updates/configuring-dependabot-security-updates)
- [Supported ecosystems and repositories](https://docs.github.com/en/code-security/dependabot/ecosystems-supported-by-dependabot/supported-ecosystems-and-repositories)

## 決定

Dependabot の version updates と security updates を使う。設定は `.github/dependabot.yml`。**自動ではマージしない。**

- `.github/dependabot.yml` で有効になるのは version updates だけ。Dependabot alerts と security updates は、人が GitHub の画面（リポジトリの Settings → Advanced Security）で有効にする。
  有効にするまで、下の「見張らない対象も知らせは届く」と、セキュリティの PR の受け取り方は働かない。有効にした日を、この ADR に書き足す。
  - 【2026-12-15 に足した】2026-12-15 に、人が画面の設定で Dependabot alerts と Dependabot security updates を有効にした。
    `gh api repos/:owner/:repo/vulnerability-alerts -i` が `204 No Content`（有効）、`gh api repos/:owner/:repo/automated-security-fixes` が `{"enabled":true,"paused":false}` を返すことで確かめた。

### 見張る対象

| 対象 | 見張るか | 理由 |
|---|---|---|
| Maven（`pom.xml`） | 見張る | 公式で対応している |
| npm（`frontend/`・`e2e/`） | 見張る | `directories` で2つまとめて書ける。TypeScript の2つと、`@types/node`・ESLint の major は外す（下） |
| GitHub Actions（`.github/workflows/`） | 見張る | 版をハッシュで固定しているので、手で上げる手間がいちばん大きい |
| Docker（`Dockerfile`） | 見張る | アプリのイメージの土台。Java の major は外す（下） |
| Docker Compose（`compose.yaml`・`compose.prod.yaml`） | 見張る | DB（PostgreSQL）。major は外す（下） |
| pip（`tools/semgrep/requirements*.txt`） | 見張らない | `tools/semgrep/lock.py` が、日付で区切って間接の部品まで決め、全部の配布ファイルのハッシュを書くファイルで、手で書きかえない（[0018](0018-バックエンドの静的解析.md)）。Dependabot は部品を1つずつ上げ、`lock.py` を通らないので、ファイルの先頭の「どの日より前の版か」と中身がずれる。ハッシュの行を直せるかも、公式の説明に書いていない |
| 作業環境の箱（`.devcontainer/`） | 見張らない | 公式の説明で直すと書いてあるのは追加の部品（features）だけ。土台のイメージと、`post-create.sh` で入れる lefthook・gitleaks は対象外で、半分しか見張れない |

見張らない対象も、危ない穴の知らせ（Dependabot alerts）は届く。

### 設定

- 間隔：週1回（月曜 9:00、日本時間）。
- 同時に開く PR：対象ごとに3まで（`open-pull-requests-limit`。セキュリティの PR は別に数えられる）。
- まとめ方：minor と patch は、対象ごとにまとめる（`groups`。npm がフォルダごとに分かれるかは、最初の PR で確かめる）。major は1つずつ PR にする。
  2つの compose の PostgreSQL は、同じ PR で上げる。
- コミットメッセージ：Conventional Commits の形にする（[0008](0008-品質の多層防御.md) の commit-msg と同じ形）。Actions は `ci(deps): …`、ほかは `build(deps): …`（`commit-message` の `prefix` と `include: scope`）。
- YAML のアンカー（`&`・`*`）は使わない。Dependabot が読めるかが、公式の説明に書いていない。

### 7日の決まり（0008）との合わせ方

- `cooldown` の `default-days` を 7 にする（公式の説明：1〜90日。書かないときは3日）。
- 公式の説明に**書いていない**こと：日数を UTC で数えるか、間接の部品にも効くか。
  - npm は、上の部品を上げると、下の部品を npm がその場で選び直す。7日たっていない版が混ざりうる（2026-12-09 に ESLint を入れたとき、日付を決めずに入れると23個混ざった。0008）。
  - そのため、受け取るときに、今までどおり公開日を確かめる（下の「受け取り方」）。
- セキュリティの PR には cooldown が効かない（公式の説明）。0008 で、セキュリティの修正を含む版は7日を待たなくてよいことにした（すべての対象）。そのかわり、受け取るときに修正の説明と出した人を確かめる。

### TypeScript の2つは外す

- `typescript`（中身は `@typescript/typescript6`）と `@typescript/native`（中身は `typescript` 7 系）を npm の別名で並べて入れている（[0017](0017-画面のコードのlinter.md)）。
- 別名を Dependabot がどう扱うかは、公式の説明に書いていない。名前と中身が入れ違っているので、まちがった版に上げるおそれがある。
- `ignore` で、`typescript`・`@typescript/native`・`@typescript/typescript6` を外し、手で上げる。0017 のやめる条件（`typescript-eslint` が TypeScript 7 に対応）を満たしたら、外すのをやめる。

### ほかの部品と一緒に手で上げる major は外す

どれも `ignore` の `version-update:semver-major` で外す。minor・patch は Dependabot が上げる。

- `@types/node`：Node の型は、Node の版（`pom.xml` の `nodeVersion`、CI の `node-version`、作業環境の Node）と同じ major にそろえる（[0017](0017-画面のコードのlinter.md)）。Dependabot は `@types/node` だけを上げるので、新しい major の PR はそろえる決まりに反し、毎回断ることになる。断る PR が、対象ごとに3つまでの枠をふさぐ。Node の major を上げるときに、一緒に手で上げる。
- `eclipse-temurin`（アプリのイメージの土台の Java）：Java の版は、`pom.xml` の `java.version`、CI の `java-version`、作業環境の Java と同じにする。Dependabot は `Dockerfile` だけを上げるので、新しい major（LTS でない版を含む）の PR は、ビルドした Java と動かす Java がずれる。Java の major を上げるときに、一緒に手で上げる。
- `eslint`・`@eslint/js`（【2026-12-15 に足した】）：`eslint-plugin-react`・`eslint-plugin-jsx-a11y` が ESLint 10 に対応していない（[0017](0017-画面のコードのlinter.md)）。Dependabot は本体と `@eslint/js` を別々の PR で上げ（2026-12-15 の PR #73 は `@eslint/js` 10 だけ）、本体とずれる。2つの部品が ESLint 10 に対応したら、本体と `@eslint/js` を一緒に手で上げ、外すのをやめる。

### PostgreSQL

- 版を書くのは `compose.yaml` と `compose.prod.yaml` だけにする。テスト（`TestcontainersConfiguration`）と E2E（`e2e/scripts/run.sh`）は、`compose.yaml` から版を読む。Dependabot が compose を上げれば、テストと E2E も同じ版で動き、手で足す作業がない。
- 2つの compose が同じ版であることは、`PostgresImageTests` で確かめる（片方だけ上がったら CI の verify が落ちる）。
- major は Dependabot に出させない（`ignore` の `version-update:semver-major`）。データの保存の形が変わり、本番の DB の移し替え（`pg_dump`・`pg_upgrade` など）が要る。計画を立てて手で上げる。

### 受け取り方

だれが：Claude が確かめて結果を PR のコメントに書き、人がマージする。

1. CI（Ruleset の必須のチェック：`verify`・`e2e`）が通っていること。
2. 版の公開日（UTC）が、今日（UTC）から7日以上前であること（`date -u -d '7 days ago' +%F`）。
   - npm：`package-lock.json` で増えた部品・版が変わった部品を、`npm view <名前> time` で調べる。7日たっていない版が0件であること。
   - Maven：上がった部品と、それが新しく持ってくる部品の公開日を、Maven Central で調べる。
   - action・イメージ：リリースの日付（イメージは amd64 のイメージの公開日。0008）。
3. セキュリティの PR（7日を待たない）：
   - 修正の説明：PR が指す GitHub Advisory（GHSA）・CVE を読み、直した穴がこの版で直っていると書いてあること。
   - 出した人：いつもの公開元（npm の公開した人、GitHub のリリースを作った人、Docker Hub の公式イメージ）から出ていること。急に変わっていたら、マージせずに人に報告する。
   - pip（見張らない対象）の知らせが来たら、`lock.py` で作り直す。修正の版が7日たっていないときは、`--before` を修正の版の公開日の翌日にし、ほかに上がった部品の公開日を確かめる。
     - 【2026-12-15 に足した】Semgrep が持ちこむ部品の修正の版を、Semgrep の条件が許さないときは、作り直せない。2026-12-15 の mcp（GHSA-qx49-fqc8-xw99 ほか4件。1.30.0 で修正）と wcmatch（GHSA-53pm-wgxf-c6qf。11.2 で修正）がそうだった（Semgrep 1.188.0・1.189.0 は `mcp==1.29.0`・`wcmatch~=8.3` を必要とする）。Semgrep はこのリポジトリのコードを調べるだけで、穴のある機能（MCP の HTTP の通信・OAuth、外から渡された名前の照合）は使っていないため、セキュリティの PR（#65・#66）を閉じ、知らせを「使っていない」の理由で閉じた（人が決定）。
     - 見直すとき：Semgrep の新しい版が、mcp 1.30.0 以上と wcmatch 11.2 以上を許したら、`lock.py` で Semgrep ごと作り直す。閉じた知らせの穴が直っていることを、作り直した `requirements.txt` で確かめる。
4. major の PR：変更点の説明（リリースノート）を読み、壊れる変更がないかを確かめる。ADR に版を選ぶときの注意があれば、それに従う（例：0017 の ESLint 10）。
5. 問題があれば、マージせずに PR のコメントに書き、人に判断を仰ぐ。Dependabot の PR に手でコミットを足すと、そのあと Dependabot がその PR を自動で直さなくなるおそれがある（公式の説明では確かめていない）。

### 最初の PR で確かめること

公式の説明に書いていないので、最初の PR を見て確かめ、この ADR に結果を書き足す。

- `Dockerfile` の「タグ＋ダイジェスト」を、ダイジェストごと直すか。
- `compose.prod.yaml` も `compose.yaml` と一緒に上げるか（上げなければ `PostgresImageTests` が落ちて気づく）。
- `compose.prod.yaml` のアプリのイメージ（タグが変数 `${IMAGE_TAG}`）で、Dependabot がエラーにならないか。
- npm の minor・patch のまとめが、`frontend/` と `e2e/` で1つの PR になるか、フォルダごとに分かれるか。
- Maven の wrapper（`.mvn/wrapper/maven-wrapper.properties`）の Maven の版を上げるか。
- TypeScript の2つが、本当に PR に出てこないか。
- cooldown の7日が、UTC で7日たった版だけを選んでいるか。

## 検討した他の案

| 案 | 採らなかった理由 |
|---|---|
| 自動でマージする | 7日の決まりの間接の部品と、セキュリティの PR の出した人は、人か Claude が確かめないとわからない |
| Renovate | 待つ日数（`minimumReleaseAge`）や細かい設定がそろっているが、GitHub の外のアプリを入れる必要がある。Dependabot は GitHub に入っていて、セキュリティの知らせとつながっている |
| pip も見張る | 上の「見張る対象」の理由。`lock.py` を通らない |
| テストの PostgreSQL の版を、来た PR に手で足す | 毎回忘れずに足す必要がある。`compose.yaml` から読めば、足す作業そのものがなくなる |
| セキュリティの修正も7日待つ | 知られた穴を7日開けたままにする心配のほうが大きい。cooldown もセキュリティの PR には効かない |
| 毎日見る | PR が多くなり、受け取る手間が増える |

## 結果

### 良い影響

- 新しい版が出たことに、週1回、PR で気づける。公開日を調べる手間は残るが、ハッシュの書き換えはなくなる。
- 危ない穴の知らせと、直す PR が届く。
- PostgreSQL の版を書く場所が、2つの compose だけになった。

### 悪い影響

- 週に数本の PR を受け取る手間がかかる。
- cooldown だけでは、間接の部品の7日を守れない（公式の説明に書いていない）。受け取るときに確かめる。
- pip・作業環境の箱・TypeScript の2つは、今までどおり手で上げる。
- PostgreSQL・`@types/node`・Java・ESLint の major を外したので、新しい major が出ても PR が来ず、気づく仕組みがない。
- テストと E2E が `compose.yaml` を読むので、`compose.yaml` の書き方（`image: postgres:…` の行が1つだけ）を変えると、テストと E2E が止まる。
