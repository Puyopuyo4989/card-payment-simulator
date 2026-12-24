# Claude Code hooks

## guard_dangerous_ops.py

`.claude/settings.json` の `PreToolUse` hook から呼ばれ、危険な操作を **実行前にブロック** します。
ブロックしたときは理由を Claude に返すので、Claude は別の方法を考えるか、ユーザーに確認を求めます。

### 目的

**AI のうっかりミスを止めるための安全柵** です。

- 「ビルド成果物を消すつもりで `rm -rf` した」「push が拒否されたので `--force` を付けた」
  「`.env` の中身を確認しようとして読み込んだ」といった、悪意のない事故を防ぎます。
- **わざと回避しようとする相手への対策ではありません。** 下の「既知の限界」にあるように、
  回避する方法はいくらでもあります。セキュリティ境界が必要な場合は、サンドボックス・
  OS の権限・秘密情報管理サービスなど、別の仕組みで守ってください。

### ブロック対象

| 種類 | 例 |
|------|----|
| 再帰的な強制削除 | `rm -rf`, `rm -fr`, `rm -r -f`, `rm --recursive --force` |
| 強制 push | `git push --force` / `-f` / `--force-with-lease`, `git push origin +main` |
| 変更の破棄 | `git reset --hard` |
| 未追跡ファイルの削除 | `git clean -f` / `-fd` / `-fdx` / `--force` |
| 作業ツリー全体をまとめて戻す | `git restore .` / `git restore --staged --worktree .` / `git checkout .` / `git checkout -- .` / `git checkout HEAD -- .`（`.`・`./`・`:/`・`*` などを全体の指定とみなす。ファイルやディレクトリを指定して戻すのと、作業ツリーを変えない `git restore --staged .` は許可） |
| git hooks の回避 | `git commit --no-verify` / `-n` / `-anm`, `git push --no-verify`（`git push -n` は `--dry-run` なので許可）, `--no-veri` / `--no-verif` などの省略形 |
| lefthook を飛ばす環境変数 | `LEFTHOOK=0` / `LEFTHOOK=false` / `LEFTHOOK_EXCLUDE=...` / `LEFTHOOK_CONFIG=...` / `LEFTHOOK_BIN=...` を付けた `git commit` / `git push`, `export LEFTHOOK=0`（表示を変えるだけの `LEFTHOOK_OUTPUT` / `LEFTHOOK_VERBOSE` と `LEFTHOOK=1` は許可） |
| hook の置き場所の変更 | `git -c core.hooksPath=...`, `git --config-env=core.hooksPath=...`, `git config core.hooksPath ...` / `set` / `--unset` / `unset`（読むだけの `git config --get core.hooksPath` は許可） |
| find による一括削除 | `find ... -delete`, `find ... -exec rm -rf {} \;` |
| 間接実行 | `eval "rm -rf x"`, `bash -c "git push -f"` |
| 秘密情報ファイル | `.env`, `.env.*` の読み書き（ツール経由・Bash 経由とも） |

`.env.example` はテンプレートで秘密情報を含まないため、読み書きを許可しています。
Bash では `.env.example。` や `.env.example,` のように句読点・記号が続いても `.env.example` として扱います
（`、` `。` `,` `` ` `` `（` `）` などをファイル名の区切りとみなし、文末の `.` は外します）。

git commit のメッセージは `.env` の判定の対象にしません。`-m` / `--message` の値と、
`git commit -F - <<'EOF' ... EOF` のヒアドキュメントの本文が対象外です。
ただし `-F` / `--file` に渡すファイルのパスは判定します（`git commit -F .env` は `.env` の中身がメッセージになるため）。
git commit 以外のヒアドキュメントの本文（`bash <<'EOF' ... EOF` など）は今までどおり判定します。

`&&` / `;` / `|` / 改行でつないだコマンド、`sudo` / `env` / `FOO=1` などの前置きも分解して判定します。

### permissions.deny との関係

`settings.json` の `permissions.deny` にも、代表的な `.env` 系ファイルの `Read` / `Edit` を登録しています。
hook が動かない場合（`python3` がない、など）の二重の備えです。

deny ルールには「`.env.*` のうち `.env.example` だけ除く」という例外を書けません（deny は allow より優先されます）。
そのため `.env.local`, `.env.production` など、よく使う名前を個別に列挙しています。
それ以外の `.env.*` は hook 側でブロックします。

### 既知の限界

以下はブロックできません（意図的な回避には無力です）。

- **バッククォート・コマンド置換の一部**: `` `echo rm` -rf x `` や `$(printf rm) -rf x` のように、実行時に組み立てられるコマンド
- **変数経由**: `F=.env; cat $F`、`CMD="rm -rf"; $CMD x`
- **スクリプトファイル経由**: 危険なコマンドを書いた `cleanup.sh` を作ってから `bash cleanup.sh` を実行する
- **別言語での削除・読み込み**: `python -c "import shutil; shutil.rmtree('x')"`、`node -e "fs.rmSync(...)"`、`perl -e 'unlink ...'`
- **git のエイリアス・設定**: `git config alias.fp "push --force"` → `git fp`、`git -c alias.x=...`、`push.default` などの設定による挙動
- **git hooks の別の回避方法**: `GIT_CONFIG_COUNT` / `GIT_CONFIG_PARAMETERS` などの環境変数による設定の上書き、`.git/config` の直接の編集、`.git/hooks` の中のファイルの削除や書き換え
- **ワイルドカード・パターン指定**: `cat .e*`、`cat .en?`、`cat */.env*` のように、シェルが展開して初めて `.env` になるもの
- **別のコマンドでの同等操作**: `rsync --delete`、`shred`、`truncate`、`dd`、`mv x /dev/null`、`git branch -D`、`git stash drop`、`git checkout -f <ブランチ>` など
- **作業ツリー全体を別の書き方で指す git restore / checkout**: `git restore '**'`、`git checkout -- '*.java'`、サブディレクトリからの `git restore ../..`、絶対パスでリポジトリの根を指す形（止めるのは `.`・`./`・`..`・`:/`・`*` などの決まった指定だけ）
- **パスを付けずに変更を捨てる操作**: `git checkout -f`、`git switch --discard-changes` / `-f`（まだコミットしていない変更がすべて消える）
- **ディレクトリ単位の検索**: `Grep` でディレクトリ全体を検索した場合、中の `.env` の内容がヒットする可能性がある
- **hook 自体の無効化**: `.claude/settings.json` やこのスクリプトを書き換えれば止められる

### テスト

標準ライブラリの `unittest` だけで書いています。リポジトリのルートで実行してください。

```bash
python3 -m unittest discover -s .claude/hooks/tests -v
```

テストは hook スクリプトを実際に subprocess で起動し、PreToolUse の入力 JSON を stdin に渡して、
出力（`permissionDecision: "deny"` の JSON か、無出力か）を確認します。

ブロック対象を増やすときは、先に `tests/test_guard_dangerous_ops.py` にケースを足し、
失敗することを確認してからスクリプトを直してください。

## format_and_test.py

`.claude/settings.json` の `PostToolUse` hook から呼ばれ、Claude が `Edit` / `Write` / `MultiEdit` で
ファイルを変えた **あと** に、そのファイルをフォーマットし、フロントは関係するテストを動かします。

### やること

| 変更したファイル | やること |
|------------------|----------|
| `src/**/*.java` | そのファイルだけを Spotless（`spotless:apply`）でフォーマットする。アプリのコード（`src/main/java`）なら、続けて金額の決まり（Semgrep。`tools/semgrep/run.sh`。小数を使っていないか）で確かめる（ADR 0018。約 1.7 秒）。テストは動かさない（Stop の hook の `verify_on_stop.py` で動かす） |
| `frontend/src/**/*.ts`, `*.tsx` | そのファイルを Prettier でフォーマットし、ESLint（`--max-warnings 0`。注意も失敗にする。ADR 0017。型を見る版で 1 ファイル約 2.3〜2.7 秒）でまちがいを確かめ、`vitest related` でそのファイルに関係するテストだけを動かす。前のものが失敗したら、あとのものは動かさない |
| それ以外 | 何もしない |
| （上の2つで）ほかの Maven のビルドが動いている | フォーマット・ESLint・テストは動かさず（ESLint は `node_modules` を読むため。Stop の hook の verify で動く）、飛ばした理由を `additionalContext` で Claude に伝える（止めない）。下の「[ほかのビルドとぶつからないようにする](#ほかのビルドとぶつからないようにするother_buildspy)」。アプリのコードの金額の決まり（Semgrep）だけは動かす（`target/` や `node_modules` を使わず、ぶつからないため。Stop の hook の verify は Semgrep を動かさないので、飛ばすと CI まで気づけない）。反していたら、飛ばした理由と一緒に `block` で返す |

金額の決まりは、コミットの前（lefthook の pre-commit）にも `tools/semgrep/run.sh` で確かめます。ただし、見るのはステージした中身ではなく作業中のファイルです（Spotless の確認と同じ）。一部だけステージしたときは結果がずれることがあり、最後は CI で確かめます。

フォーマットやテストが失敗したときは、`decision: "block"` と失敗の出力（末尾 4000 文字まで）を Claude に返します。
PostToolUse の時点で編集は済んでいるので、編集が取り消されるわけではありません。Claude が出力を読んで直します。

関係するテストがないファイルでも失敗にしないよう、`vitest related` には `--passWithNoTests` を付けています。

### タイムアウト

| 制限 | 秒数 | 場所 |
|------|------|------|
| hook 全体 | 90 秒 | `.claude/settings.json` の `PostToolUse` の `timeout` |
| コマンド 1 つ | 25 秒 | `format_and_test.py` の `COMMAND_TIMEOUT` |

フロントは 3 つのコマンド（Prettier・ESLint・vitest related）を、アプリの Java のコードは 2 つのコマンド（Spotless と Semgrep）を順に動かします。
いちばん多いフロントの 3 つ（25 秒 × 3 = 75 秒）が収まるよう、hook 全体は 90 秒にしています（ESLint を入れる前は 60 秒）。
この関係は、hook のテスト（`TestTimeoutBudget`）で `settings.json` を読んで確かめます。
Semgrep が入っていないときは、`tools/semgrep/run.sh` が入れ方を出して終了コード 127 で終わり、それを失敗として Claude に返します。
Semgrep が読めないファイル（文法の誤りなど）のときも、`run.sh` が「Semgrep が読めないファイルがあります」とファイル名を出して 0 以外（`--strict`）で終わり、失敗として返します。それ以外のエラーでは「Semgrep がエラーで終わりました」と、終了コードと Semgrep の元のエラーを出して、同じく失敗として返します（ADR 0018）。
コマンドが 25 秒を超えたときは、`25 秒でタイムアウトしました` を失敗として Claude に返します。
どちらかの秒数を変えるときは、もう一方も見直してください。

コマンド 1 つの制限は、環境変数 `FORMAT_AND_TEST_TIMEOUT`（秒）で上書きできます。
テストで制限を短くするためのもので、ふだんは設定しません。

初回の `./mvnw` は Maven 本体・依存・Spotless のダウンロードで 25 秒を超えることがあります。
そのため `.devcontainer/post-create.sh` で、コンテナを作るときに `./mvnw dependency:go-offline spotless:check` を動かしてダウンロードを済ませています。
これが失敗していて初回の hook がタイムアウトしたら、ターミナルで同じコマンドを一度実行してください。

### テスト

`guard_dangerous_ops.py` と同じく `unittest` だけで書いています（上の「テスト」のコマンドでまとめて動きます）。

本物の Maven・Prettier・vitest は動かしません。一時ディレクトリを `CLAUDE_PROJECT_DIR` にして、
`./mvnw` と `npx` を「呼ばれた引数を記録し、指定した呼び出しだけ失敗する」偽物に差し替え、
どのファイルでどのコマンドが呼ばれるか、失敗が Claude に返るかを確かめます。

タイムアウトのテストでは、`FORMAT_AND_TEST_TIMEOUT=1` で制限を 1 秒にして、偽の `npx` を `exec sleep 5` で待たせます。
`exec` を付けないと、時間切れでシェルを止めても `sleep` が残って出力を読み終えられず、テストが固まります。

### 実際の動きを確かめる手順

Claude Code を **起動し直してから**（hook の設定は起動時に読まれます）、次のように頼みます。
`/hooks` で `PostToolUse` に `format_and_test.py` が入っていることも確認できます。

1. **Java のフォーマットが直ること**
   - 頼む：「`src/main/java/com/example/cardpayment/CardPaymentSimulatorApplication.java` の
     `public class` を `public     class` にして、インデントをタブにして。フォーマットは直さないで」
   - 確かめる：編集のあと `git diff` に差分がない（Spotless が元のフォーマットに戻した）。
2. **フロントのフォーマットが直ること**
   - 頼む：「`frontend/src/App.tsx` の `export default` を `export     default` にして、
     セミコロンを付けて。フォーマットは直さないで」
   - 確かめる：`git diff` に差分がない（Prettier が戻した）。Claude の画面にテストの失敗は出ない。
3. **テストの失敗が Claude に返ること**
   - 頼む：「`frontend/src/App.tsx` の見出しを『分割払い』に変えて。テストは直さないで」
   - 確かめる：編集のあと `PostToolUse:Edit hook ... vitest related が失敗しました` と出て、
     Claude が `App.test.tsx` の `見出し「分割払いシミュレーション」が表示される` が落ちたことに触れる。
     （「テストは直さないで」を外すと、Claude がそのまま直しにいきます）
4. **ESLint のまちがいが Claude に返ること**
   - 頼む：「`frontend/src/shared/readJson.ts` に、受け取った Promise を待たずに `.then` だけ呼ぶ関数を足して。ESLint の指摘は直さないで」
   - 確かめる：編集のあと `PostToolUse:Edit hook ... ESLint が失敗しました` と出て、`no-floating-promises` の指摘が見える。
     ESLint が失敗したので、`vitest related` は動かない。
5. **それ以外のファイルでは何もしないこと**
   - 頼む：「`README.md` の末尾に空行を 1 つ足して」
   - 確かめる：hook のメッセージが出ず、すぐ終わる。
6. 後片付け：`git restore src frontend/src README.md` で戻す。

`claude --debug` で起動すると、hook に渡った入力と出力を詳しく見られます。

## verify_on_stop.py

`.claude/settings.json` の `Stop` hook から呼ばれ、Claude が応答を終えようとしたときに
`./mvnw --batch-mode verify`（テスト・カバレッジ 90%・フォーマット）を動かします。

### やること

| 状況 | やること |
|------|----------|
| hook 入力の `stop_hook_active` が `true` | 何もしない（この hook で一度止めたあと（verify の失敗、またはほかのビルドで飛ばしたとき）なので、続けて止まり続けないようにする） |
| 前回 verify が成功したときから `src/` と `frontend/src/` の中身が変わっていない | 何もしない（verify は 1〜2 分かかるため） |
| ほかの Maven のビルドが動いている | verify を動かさず、飛ばした理由を `decision: "block"` で Claude に返す。確認済みのハッシュは残さないので、次にユーザーの依頼を受けて応答を終えるときに確かめる。下の「[ほかのビルドとぶつからないようにする](#ほかのビルドとぶつからないようにするother_buildspy)」 |
| それ以外 | verify を動かす。成功したら何も出さずに終わる。失敗したら `decision: "block"` と出力の末尾 4000 文字を Claude に返し、Claude は応答を終えずに直す |

- 変わったかどうかは、`src/` と `frontend/src/` の全ファイルのパスと中身のハッシュで比べます。
  ファイルの追加・削除・名前の変更も変更として扱います。
- ハッシュは **成功したときだけ** `target/verify-on-stop.last-ok` に残します。失敗したままなら、次にユーザーの依頼を受けて応答を終えるときにもう一度動かします。
- verify の全部の出力は `target/verify-on-stop.log` に残します（失敗したときは、その場所も Claude に返します）。
- `./mvnw clean` で `target/` を消すと、次は必ず verify を動かします。

`stop_hook_active` が `true` のときは確かめないので、Claude が直したあとの verify は **次にユーザーの依頼を受けて応答を終えるとき** に動きます
（ソースが変わっているのでハッシュが合わず、動き直します）。

### タイムアウト

| 制限 | 秒数 | 場所 |
|------|------|------|
| hook 全体 | 600 秒 | `.claude/settings.json` の `Stop` の `timeout` |
| verify | 540 秒 | `verify_on_stop.py` の `COMMAND_TIMEOUT`（環境変数 `VERIFY_ON_STOP_TIMEOUT` で上書きできる。テスト用） |

### テスト

上の「テスト」のコマンドでまとめて動きます。本物の Maven は動かさず、一時ディレクトリの `./mvnw` を
「呼ばれた引数を記録し、`FAKE_FAIL` が空でなければ失敗する」偽物に差し替えて、
いつ verify が動くか、失敗が Claude に返るかを確かめます。

### 実際の動きを確かめる手順

Claude Code を **起動し直してから** 行います。`/hooks` で `Stop` に `verify_on_stop.py` が入っていることも確認できます。

1. **変更がないと動かないこと**
   - ターミナルで一度 `python3 .claude/hooks/verify_on_stop.py <<< '{}'` を動かし、成功させて `target/verify-on-stop.last-ok` を作る
   - 頼む：「`README.md` を読んで、1 行で要約して」
   - 確かめる：応答がすぐに終わる（verify が動かない）。
2. **テストの失敗で止まり、Claude が直しにいくこと**
   - 頼む：「`frontend/src/App.tsx` の見出しを『分割払い』に変えて。テストはまだ直さないで、そこで応答を終えて」
   - 確かめる：応答を終えようとしたところで `Stop hook ... ./mvnw --batch-mode verify が失敗しました` と出て、
     Claude が `target/verify-on-stop.log` や失敗したテストに触れて作業を続ける。
     2 回目に応答を終えるときは（`stop_hook_active` が `true` なので）止まらずに終わる。
3. **カバレッジの不足で止まること**
   - 頼む：「`src/main/java` に、テストのない public メソッドを 30 行ほど持つクラスを 1 つ足して。テストは書かないで」
   - 確かめる：`jacoco` の `Coverage checks have not been met` で止まる。
4. 後片付け：`git restore src frontend/src` と、足したファイルの削除。

## ほかのビルドとぶつからないようにする（other_builds.py）

`./mvnw verify` を 2 つ同時に動かすと、`target/` や `frontend/node_modules`・`frontend/coverage` を取り合って失敗します
（`docs/ai-review-log.md` の #58・#63）。そのため `format_and_test.py` と `verify_on_stop.py` は、
フォーマットやテストを動かす **前に**、このプロジェクトでほかの Maven のビルドが動いていないかを確かめます。

### ほかのビルドとして数えるもの

`/proc` のプロセスの一覧から、次のすべてに当てはまるものを数えます。

- 作業ディレクトリが、このプロジェクトの中にある（別のリポジトリのビルドは数えない）
- コマンドラインが Maven のもの：java の起動クラスが `org.codehaus.plexus.classworlds.launcher.Launcher`
  （`./mvnw` → `mvn` → java と動いたあとの本体）か `org.apache.maven.wrapper.MavenWrapperMain`、
  コマンドそのものが `mvnw`・`mvn`、または `sh`・`bash` で動かした `mvnw`・`mvn`
  （`vim mvnw` のように、引数に `mvnw` があるだけのものは数えない）
- hook 自身と、hook を動かした側のプロセス（祖先）ではない。hook が Maven のビルドの中から動いても、自分を動かしたビルドを「ほかのビルド」と見間違えない
- 開発中に動かし続けるゴール（`spring-boot:run`）ではない。起動が終われば verify とはほとんどぶつからず、数えると動かしている間ずっと hook が確認を飛ばし続けるため（`other_builds.py` の `LONG_RUNNING_GOALS`）

手で動かした `./mvnw verify`、lefthook の pre-push、もう一方の hook（PostToolUse の `spotless:apply`、Stop の verify）が、どれも対象になります。
hook は確かめたあとに自分のコマンドを動かすので、hook 自身が動かしている verify を、確かめるときに数えることはありません。

### 見つかったとき

| hook | やること |
|------|----------|
| PostToolUse（`format_and_test.py`） | フォーマット・ESLint・テストは動かさず、PID とコマンドと飛ばした理由を `additionalContext` で Claude に伝える。止めない（編集は済んでいるため）。アプリのコードなら金額の決まり（Semgrep）だけは動かし、反していたら `block` で返す |
| Stop（`verify_on_stop.py`） | verify を動かさず、PID とコマンドと飛ばした理由を `decision: "block"` で Claude に返す。確認済みのハッシュ（`target/verify-on-stop.last-ok`）は残さないので、次にユーザーの依頼を受けて応答を終えるときに確かめる |

Stop は、止めないと Claude に理由を伝えられないため `block` にしています。Claude がもう一度応答を終えるときは
`stop_hook_active` が `true` なので、続けて止まることはありません。そのときも確かめないので、
確かめ直すのは、ユーザーの次の依頼を受けて応答を終えるときです（Claude に返す文面にもそう書いています）。
前回成功したときからソースが変わっていなければ、ほかのビルドが動いていても、今までどおり何もしません。

### 既知の限界

- **確かめたあとに始まったビルド**とは、ぶつかることがあります（確かめてから自分のコマンドを動かすまでの間に、手でビルドを始めた場合など）。ロックではなく、動く前に一度確かめるだけの仕組みです。
- `/proc` がない環境（macOS など）では、ほかのビルドを数えられないので、今までどおり動きます。開発環境は devcontainer（Linux）です。
- 別のユーザーのプロセスなど、作業ディレクトリを読めないプロセスは数えません。
- `spring-boot:run` は数えないので、その **起動中**（`npm ci` などでフロントをビルドしている間）に hook が動くと、ぶつかることがあります。
- プロジェクトの中に作った git worktree（`.claude/worktrees/` など）の中のビルドも、「ほかのビルド」として数えます。
  worktree は `target/` も `node_modules` も別なので、本当はぶつかりませんが、まれなので区別していません。
- **原因のわからない `node_modules` の消失（2026-11-26、調査は打ち切り）**：9:21:51 ごろ、`frontend/node_modules` の中身がほとんど消えた（`vitest` は `dist/` だけになり、`npx vitest` が `Cannot find module .../node_modules/vitest/config` で起動しなくなった）。`npm ci` で入れ直して直った。
  - 直前の 9:21:50 に、PostToolUse の `vitest related`（`format_and_test.py`）が動いていた
  - 9:21:51〜52 に、Claude も人も動かしていない `npm run build`・`npm test`・`npm run format:check`・`npm run coverage` の4つが、`frontend/node/node`（frontend-maven-plugin が入れる Node）から動き、どれも exit 127 で終わった（`~/.npm/_logs` より）。4つとも Maven の `pom.xml` にある npm の手順と同じ
  - 何がこの4つを動かしたのかは、わかっていない。その時刻に、ターミナルで動かした `./mvnw` はなく、調べた時点で Maven・npm のプロセスも、ほかの Claude のセッションもなかった。`npm ci` のログは、件数の上限（10件）で消されていて残っていない
  - `other_builds.py` は Maven のプロセスしか数えないので、Maven の外から動いた npm とはぶつかりうる
  - 次に起きたら、消えた直後に `ls -t ~/.npm/_logs` と `ps -eo pid,ppid,lstart,args` を残してから入れ直す
- `other_builds.py` の判定（`parent_pid`・`is_maven`）だけを確かめる単体テストはありません。
  hook を通したテスト（下の「テスト」）で、数えるもの・数えないものを確かめています。

### テスト

上の「テスト」のコマンドでまとめて動きます（両方の hook のテストの `TestOtherBuild`）。本物の Maven は動かさず、
`tests/fake_maven.py` で、sleep するだけのプロセスを Maven に見えるコマンドラインと作業ディレクトリで起動します。
hook を動かした側のビルドは、hook を Maven に見えるプロセスの子として動かして確かめます。

### わざとぶつけて確かめる手順

Claude Code を **起動し直してから** 行います。手で動かすビルドは、Claude Code とは別のターミナルで動かします。

1. **準備**
   - ターミナル A で `rm -f target/verify-on-stop.last-ok` のあと `python3 .claude/hooks/verify_on_stop.py <<< '{}'` を動かす。
     verify が動いて成功し、`target/verify-on-stop.last-ok` ができる（先に消さないと、変更がないときは verify が動かない）
   - `cat target/verify-on-stop.last-ok` で、今のハッシュをメモしておく
2. **ほかのビルドを動かす**
   - ターミナル A で、もう一度 `./mvnw --batch-mode verify` を動かす（1〜2 分かかる。終わるまで次の 3・4 を行う）
   - Claude の応答が遅くて 3・4 が間に合わないときは、代わりに、本物のビルドに見える偽のプロセスを 10 分動かす（`tests/fake_maven.py` と同じ考え方）：
     `python3 -c "import time; time.sleep(600)" org.codehaus.plexus.classworlds.launcher.Launcher verify`。
     5 に進む前に Ctrl+C で止める
   - ターミナル B で、hook から見えているかを確かめる：
     `python3 -c "import sys; sys.path.insert(0, '.claude/hooks'); import other_builds; print(other_builds.find_other_maven_builds('.'))"`
     → `[(PID, 'mvn --batch-mode verify')]` のように 1 件出る
3. **PostToolUse が飛ばすこと**
   - 頼む：「`frontend/src/App.tsx` の末尾に `// 衝突の確認` という1行を足して。そこで応答を終えて」
   - 確かめる：Claude が、ほかの Maven のビルドが動いているのでフォーマット・ESLint・テストを飛ばした、と PID を挙げて伝える。
     `vitest related` の失敗（ファイルが欠けている、など）は出ない
4. **Stop が飛ばし、ハッシュを残さないこと**
   - 3 で `frontend/src` が変わったので、応答を終えるときに Stop の hook が動く
   - 確かめる：`Stop hook ... ほかの Maven のビルドが動いているので ... 今回は飛ばしました` と出て、Claude が作業を続けたあと、
     2 回目は止まらずに応答を終える。verify の衝突による失敗（`frontend/coverage` の取り合いなど）は出ない。
     `cat target/verify-on-stop.last-ok` が、1 でメモしたハッシュのまま（新しいハッシュが残っていない）
5. **ほかのビルドが終わったら、もう一度確かめること（自分の verify は見間違えないこと）**
   - ターミナル A の verify が終わってから、頼む：「`README.md` を読んで、1 行で要約して」
   - 確かめる：応答を終えるときに Stop の hook が verify を動かし（1〜2 分かかる）、成功して終わる。
     自分が動かした verify を理由に飛ばすことはない。`target/verify-on-stop.log` が新しくなり、`target/verify-on-stop.last-ok` が新しいハッシュに変わる
6. **pre-push とぶつけるとき**
   - 2 の代わりに、ターミナル A で、push してよいブランチで `git push` を動かす（lefthook の pre-push が `./mvnw --batch-mode verify` を動かす）。3〜5 は同じ
7. 後片付け：`git restore frontend/src`
