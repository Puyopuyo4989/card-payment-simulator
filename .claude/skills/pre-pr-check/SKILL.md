---
name: pre-pr-check
description: "PR を出す前の確認（自作スキル②）。ブランチと未コミットの変更、./mvnw verify、金額に double・float を使っていないこと（金額の計算に関わるファイルが変わっていたらスキル①も使う）、/speckit-analyze、コードレビューと完了前の確認を順に行い、結果を一覧で報告する。PR の作成と push はしない。PR を出す前、または「PR 前の確認」を頼まれたときに使う。"
user-invocable: true
disable-model-invocation: false
---

# PR 前の確認（自作スキル②）

PR を出す前に、次の 1〜6 を**この順に、すべて**行う（constitution 原則VI、[ADR 0008](../../../docs/adr/0008-品質の多層防御.md)）。
途中で失敗しても止めずに残りを行い、最後に結果を一覧で報告する。ただし 1 が失敗したときは、2 以降を行う前に人に報告して判断を仰ぐ。

## 守ること

- **PR の作成と push はしない。** 結果を報告して、人の判断を待つ。
- 確認の途中で見つけた問題を、その場で直さない。直すかどうかは、報告を見て人が決める。
- hook や権限の設定で操作が止められたら、別の書き方で回避しない。止められた理由と、やりたかったことを報告する（CLAUDE.md）。
- 結果は、実際に実行したコマンドの出力にもとづいて書く。実行していない確認を「通過」と書かない。
- チャットでの報告は、使う人の個人の CLAUDE.md に話し方の決まりがあれば、それに従う。PR に貼る一覧は、今の形のまま。
- PR の説明文に貼るのは、6 の確認の表だけにする（スキル①を使ったときは、3a のために載せたスキル①の2つの表も貼る）。表のあとの説明やまとめ（人が判断すべきことの箇条書きなど）は、チャットだけに書き、PR には貼らない。

## 1. ブランチと未コミットの変更

```bash
git branch --show-current
git status --porcelain
git fetch origin main
```

- 今のブランチが `main` でなければ通過。
- `git status --porcelain` が何も出さなければ通過。出したときは、そのファイルの一覧を報告に載せる。
- `git fetch origin main` は、3・4・5 で `origin/main` と比べるために、`origin/main` を最新にする（手元の `main` は古いことがあるので、比べる先にしない）。
  失敗したとき（終了コードが 0 以外）は、黙って進めない。1 を「要確認」にし、失敗の出力を載せて、2 以降を行う前に人に報告して判断を仰ぐ。

## 2. `./mvnw verify`（テスト・カバレッジ・フォーマット）

```bash
./mvnw --batch-mode verify
```

- `BUILD SUCCESS` なら通過。
- 報告に載せるもの：
  - バックエンドとフロントのテストの件数と失敗の数
  - カバレッジ（行・分岐。バックエンド・フロントとも 90% 以上か、[ADR 0006](../../../docs/adr/0006-カバレッジ基準.md)）
  - フォーマットの確認（Spotless・Prettier）の結果
- 失敗したときは、失敗したテストの名前か、失敗したプラグインと理由を載せる。

バックエンドのカバレッジは `target/site/jacoco/jacoco.csv` から、フロントのカバレッジは出力の `Coverage summary` から読む。

## 3. 金額に `double`・`float` を使っていない

```bash
grep -rnE '\b(double|float|Double|Float)\b|Math\.pow' src/main/java
```

- 何も出さなければ通過（constitution 原則III、[ADR 0005](../../../docs/adr/0005-金額計算と端数処理.md)）。
- 出したときは、該当する行をすべて報告に載せる。金額でない使い方に見えても、通過とは書かず、人の判断を仰ぐ。

### Semgrep の金額の決まりでも確かめ、grep と比べる

grep と Semgrep の両方を動かして結果を比べる。grep はやめない（2026-12-24 に決定。Semgrep が見逃して grep が見つける書き方があるため。[ADR 0018](../../../docs/adr/0018-バックエンドの静的解析.md) の「分かっている見逃し」）。

```bash
bash tools/semgrep/run.sh
```

- 何も出さず、終了コードが 0 なら通過。
- 出したときは、場所（ファイル名と行番号）をすべて報告に載せる。
- 「Semgrep が読めないファイルがあります」と出たときは失敗。読めなかったファイルを報告に載せる（そのファイルの中は Semgrep で確かめられていない）。
  判定はこの文が出たかで行い、終了コードでは決めない（読めないファイルだけなら終了コードは 0・1 以外だが、見つけたものもあるときは 1 になる）。
- 「Semgrep がエラーで終わりました」と出たとき（ないファイルを渡した、決まりのファイルが壊れたなど）も失敗。終了コードと、Semgrep の元のエラーを報告に載せる。
- grep と Semgrep の結果が合わないとき（片方だけが出した行がある）は、その行をすべて報告に載せ、「要確認」にする。
  コメントや文字列の中の `double` など、grep だけが出すはずの行もそのまま載せる（比べた記録として残す）。

### 金額の計算に関わるファイルが変わっていたら、スキル①も使う

```bash
git diff --name-only origin/main...HEAD -- src/main/java frontend/src
git status --porcelain -- src/main/java frontend/src
```

- どちらかが、テスト（`*Test.java`・`*.test.ts(x)`・`setupTests.ts`）以外のファイルを1つでも出したら、自作スキル①（**money-calc-review**）を使う。
- スキル①の「確認ごとの結果」の表と「見つけたもの」の一覧を、そのまま報告に載せる。スキル①の「違反」が0件なら通過、「要確認」があれば要確認、「違反」があれば失敗。
- 該当するファイルがなければ、スキル①は使わず、報告に「金額の計算に関わるファイルの変更なし」と書く。

## 4. `/speckit-analyze`

対象は、この PR で `spec.md`・`plan.md`・`tasks.md` のどれかを変えた機能だけ。`.specify/feature.json` の値では決めない（git の管理外で、前の機能を指したまま残るため）。

1. 対象の機能を、`origin/main` との差分から決める（1 の `git fetch` のあと）。

   ```bash
   git diff --name-only origin/main...HEAD -- 'specs/*/spec.md' 'specs/*/plan.md' 'specs/*/tasks.md' | cut -d/ -f2 | sort -u
   ```

   - 何も出さなければ、analyze は行わず、結果を「対象外」、内容を「spec.md・plan.md・tasks.md の変更なし」にする。
   - 出した機能（`specs/` の下のフォルダ名）が複数あれば、すべてを対象にする。
2. 対象の機能ごとに、speckit-analyze のスキルを実行する。speckit-analyze は読むだけで、ファイルを書き換えない。
   - speckit-analyze の前提の確認（`check-prerequisites.sh`）は、`.specify/feature.json` の代わりに、次の2つの環境変数をつけて動かす。
     `SPECIFY_FEATURE_DIRECTORY=specs/<機能のフォルダ名> SPECIFY_FEATURE_NO_PERSIST=1`
     （1つ目で対象の機能を決め、2つ目で `.specify/feature.json` を書きかえないようにする）
   - `tasks.md` がないなどで実行できなかった機能は、その理由を書き、「要確認」にする。
3. 報告に載せるもの：機能ごとに、CRITICAL・HIGH・MEDIUM・LOW の件数と、CRITICAL・HIGH の内容。
4. すべての機能で CRITICAL・HIGH が0件なら通過。

## 5. コードレビューと完了前の確認

1. Superpowers の **requesting-code-review** で、`origin/main` との差分（`git diff origin/main...HEAD`）をレビューする。
2. Superpowers の **verification-before-completion** に従い、1〜4 とレビューの結果を、コマンドの出力と照らして確かめる。
3. 報告に載せるもの：レビューの指摘の件数（重要度ごと）と内容。重要度が高い指摘がなければ通過。

## 6. 結果を一覧で報告する

次の形で報告する。「結果」は「通過」「失敗」「要確認」のどれかにする（4 だけは「対象外」もある）。

| # | 確認 | 結果 | 内容 |
|---|---|---|---|
| 1 | ブランチ・未コミットの変更 | | ブランチ名、未コミットの変更の有無 |
| 2 | `./mvnw verify` | | テストの件数、カバレッジ、フォーマット |
| 3 | `double`・`float` の grep と Semgrep | | grep と Semgrep それぞれの出た行の数、結果が合ったか |
| 3a | 金額計算のレビュー（スキル①） | | 使ったかどうか、違反・要確認の件数 |
| 4 | `/speckit-analyze` | | 対象の機能と、機能ごとの重要度ごとの件数（対象外なら「spec.md・plan.md・tasks.md の変更なし」） |
| 5 | コードレビュー・完了前の確認 | | 指摘の件数 |

一覧のあとに、失敗と要確認の項目について、人が判断すべきことを箇条書きで書く（チャットだけ。PR には貼らない）。
最後に、次の一文を書いて終える。毎回この文のまま書き、言いかえない。

- 使う人の個人の CLAUDE.md に話し方の決まりがあるとき：「<呼び名>、PR の作成と push はしてないよ。どうする？」（<呼び名> は、個人の CLAUDE.md で決めた呼び方。リポジトリのファイルには、実際の呼び名を書かない）
- 決まりがないとき：「PR の作成と push はしていません。判断をお願いします。」
