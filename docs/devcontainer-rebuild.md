# 作業環境（devcontainer）の作り直しの手順

コンテナを作り直したときに、手で行うことと、確かめることをまとめる。
2026-12-10 に作り直したときの実績をもとにしている（環境：Windows 11・WSL2・Docker Desktop・Dev Containers）。

リポジトリ（`/workspaces/card-payment-simulator`）は作り直しても残る。消えるのは、ホームディレクトリ（`~/.claude`、`~/.config/gh`、`~/.cache` など）の中身。

## 自動で入るもの

`.devcontainer/post-create.sh` が、コンテナを作ったあとに1回だけ次を入れる。手で入れる必要はない。

- Claude Code と Superpowers プラグイン
- lefthook（`lefthook install` まで行う）と gitleaks
- Semgrep（`tools/semgrep/install.sh`、ADR 0018）
- フロントと E2E の依存（`npm ci`）
- Playwright のブラウザ（Chromium）と、Chromium が使う OS の部品（`--with-deps`、ADR 0016）
- Maven の依存と Spotless（先にダウンロードしておく）

2026-12-10 の実績では、コンテナができてから `post-create.sh` が終わるまで約4分（06:43〜06:47）。

## 時間帯（日本時間）

`.devcontainer/devcontainer.json` の `remoteEnv` で `TZ=Asia/Tokyo` にしている。ターミナルや、そこから動かすもの（Claude Code、`./mvnw`、`npm` など）の時刻が日本時間になる。

- `remoteEnv` は、作り直しをしなくても、VS Code のウィンドウの再読み込み（コマンドパレットの「Developer: Reload Window」）で効く。開いていたターミナルは古いままなので、開き直す
- `containerEnv` と違い、コンテナ全体（`docker exec` で入ったシェルなど）には効かない。コンテナの中の `/etc/localtime` は UTC のまま
- 時間帯の情報（`tzdata`）は、元のイメージ（`mcr.microsoft.com/devcontainers/base`）に入っている。別に入れる必要はない
- アプリは時間帯を `Asia/Tokyo` と明示していて、この設定には頼らない（`BusinessTime`・`ClockConfig`・`frontend/src/shared/formatDateTime.ts`）。CI は UTC のまま
- 手元は日本時間、CI は UTC なので、時間帯に頼ったテスト（たとえば、時間帯を指定せずに今の日付や時刻を作って比べるテスト）は、手元では通り、CI だけで落ちることがある。
  テストでは時間帯を明示する。手元で CI と同じ条件にするときは、`TZ=UTC` を付けて流す（例：`TZ=UTC ./mvnw --batch-mode verify`）

## 作り直す前に、手で残すもの

`~/.claude` の中身は消えるので、リポジトリの `logs/`（git の管理外）に写しておく。

```bash
mkdir -p logs/claude-memory
cp ~/.claude/CLAUDE.md logs/personal-CLAUDE.md.bak
cp ~/.claude/settings.json logs/claude-settings.json.bak
cp ~/.claude/projects/-workspaces-card-payment-simulator/memory/*.md logs/claude-memory/
```

| 残すもの | 中身 |
|---|---|
| `~/.claude/CLAUDE.md` | 個人の CLAUDE.md（リポジトリには入れない） |
| `~/.claude/settings.json` | 見た目（`theme`）、更新の設定（`autoUpdatesChannel`）、Superpowers の有効化 |
| `~/.claude/projects/-workspaces-card-payment-simulator/memory/` | Claude Code のメモリ |

`logs/` は `.gitignore` で git の管理外にしてある。中身はコミットしない。

## 作り直したあとに、手で行うこと

`post-create.sh` が終わってから、次の順に行う。

```bash
# 1. 個人の CLAUDE.md と設定を戻す
cp logs/personal-CLAUDE.md.bak ~/.claude/CLAUDE.md
cp logs/claude-settings.json.bak ~/.claude/settings.json

# 2. GitHub にログインする（ブラウザでの確認がいる）
gh auth login

# 3. Claude Code にログインする（claude を起動して、案内に従う）
claude

# 4. メモリを戻す
cp logs/claude-memory/*.md ~/.claude/projects/-workspaces-card-payment-simulator/memory/
```

- メモリの置き場所（`~/.claude/projects/-workspaces-card-payment-simulator/memory/`）は、Claude Code を一度起動すると作られる。なければ起動してから戻す。
- 2026-12-10 の実績では、1〜3 に約7分かかった（`post-create.sh` が終わった 06:47 から、Claude Code を起動した 06:54 まで。時刻はファイルの更新時刻から読み取った）。
  - 個人の CLAUDE.md を戻した：06:50
  - `gh auth login`：06:53
  - `settings.json` を戻した：06:53
  - Claude Code にログイン：06:53
- 作り直す前の写し（06:37〜06:40）から、Claude Code を起動するまでの全体は約14分。

## 戻ったことを確かめる

| 確かめること | 方法 | 2026-12-10 の結果 |
|---|---|---|
| Superpowers が使える | `claude plugin list` で `superpowers@claude-plugins-official` が `enabled` | 7.0.2、enabled |
| 見た目と更新の設定 | `diff logs/claude-settings.json.bak ~/.claude/settings.json` で差がない | 差なし（`theme: dark`、`autoUpdatesChannel: stable`） |
| 個人の CLAUDE.md | `diff logs/personal-CLAUDE.md.bak ~/.claude/CLAUDE.md` で差がない | 差なし |
| メモリ | `diff -r logs/claude-memory ~/.claude/projects/-workspaces-card-payment-simulator/memory/` で差がない | 差なし（4ファイル） |
| GitHub のログイン | `gh auth status` | ログイン済み |
| 時間帯 | 新しく開いたターミナルで `echo $TZ` が `Asia/Tokyo`、`date` が `JST` | （この設定は 2026-12-21 に追加。2026-12-10 の時点ではなかった） |
| Playwright のブラウザと OS の部品 | `cd e2e && npx --no-install playwright install --with-deps --dry-run chromium` で `All system dependencies are installed.` | 入っていた（Chromium v1255、Playwright 1.65.1） |
| Semgrep | `semgrep --version` | 1.188.0 |
| lefthook | `lefthook validate` と、`.git/hooks/` に `pre-commit`・`commit-msg`・`pre-push` がある | 有効（2.2.2） |
| verify | `./mvnw --batch-mode verify`（起動しているアプリを止めてから） | 通った。68 秒（バックエンド 1171 件、フロント 394 件） |
| E2E | `cd e2e && npm test`（verify と同時に流さない） | 4本流れて4本通った。全体 12 秒（テストそのものは 9.2 秒） |
| Semgrep の金額の決まり | `bash tools/semgrep/test.sh` と `bash tools/semgrep/run.sh` | テストは通り、わな5個をすべて見つけた。アプリのコードは違反なし（約2秒） |

決まりが違反を見つけることは、`bash tools/semgrep/run.sh tools/semgrep/money.java` で確かめられる（見つけると終了コード 1 で終わる）。
