# ADR（アーキテクチャ決定記録）

技術の選定と、その理由を記録する。constitution の「技術とデプロイの制約」により、技術の選定はADRに従う。

## 書き方

- 1つの決定につき1ファイル：`NNNN-タイトル.md`
- 見出し：状態（Accepted／Proposed／Superseded）、背景、決定、検討した他の案、結果（良い影響・悪い影響）
- 状態の意味
  - Accepted：決めて、今も従っている
  - Proposed：案として出していて、まだ決めていない
  - Superseded：あとの ADR で置き換えた。今は従わない。どの ADR で置き換えたかを、状態の欄と一覧に書く。
    置き換えた ADR は消さず、決めた当時の記録として残す（置き換えた側の ADR には「NNNN を置き換える」と書く）
- 読んでもわからない理由は推測で書かず、「TODO：理由を追記」とする
- constitution と矛盾する場合は、constitution を正とし、ADRを直す

## 一覧

| 番号 | タイトル | 状態 |
|---|---|---|
| [0001](0001-技術スタック.md) | 技術スタック：Spring Boot＋React（TypeScript） | Accepted |
| [0002](0002-ビルドツール.md) | ビルドツール：Maven | Accepted |
| [0003](0003-リポジトリと成果物.md) | リポジトリと成果物：リポジトリ1つ、フロントを同梱した1つのjar | Accepted |
| [0004](0004-開発環境.md) | 開発環境：GitHub Codespaces | Accepted |
| [0005](0005-金額計算と端数処理.md) | 金額計算と端数処理：BigDecimal、1円未満切り捨て | Accepted |
| [0006](0006-カバレッジ基準.md) | カバレッジ基準：行・分岐とも90% | Accepted |
| [0007](0007-ツールの使い分け.md) | ツールの使い分け：SpecKitとSuperpowers | Accepted |
| [0008](0008-品質の多層防御.md) | 品質の多層防御：Claude Code hooks、git hooks、CI＋Ruleset | Accepted |
| [0009](0009-デプロイ構成.md) | デプロイ構成：EC2上のdocker compose、GHCR、OIDC＋SSM | Accepted |
| [0010](0010-認証を作らない.md) | 認証を作らない | Superseded（[0014](0014-認証の方式.md)） |
| [0011](0011-DB.md) | DB：PostgreSQL＋Flyway | Accepted |
| [0012](0012-フロントのビルドとテスト.md) | フロントのビルドとテスト：Vite＋Vitest | Accepted |
| [0013](0013-承認・否決のあとの差し戻し.md) | 承認・否決のあとの差し戻しを認める | Accepted |
| [0014](0014-認証の方式.md) | 認証の方式：セッションと CSRF の対策 | Accepted |
| [0015](0015-HTTPSを入れない.md) | HTTPS を入れない | Accepted |
| [0016](0016-E2Eテスト.md) | E2E テスト：Playwright | Accepted |
| [0017](0017-画面のコードのlinter.md) | 画面のコードの linter：ESLint | Accepted |
| [0018](0018-バックエンドの静的解析.md) | バックエンドの静的解析：Error Prone と Semgrep | Accepted |
| [0019](0019-Dependabot.md) | Dependabot：版の更新とセキュリティの修正の PR | Accepted |
| [0020](0020-エラーの返事にinstanceを付けない.md) | エラーの返事（Problem Details）に instance を付けない | Accepted |
| [0021](0021-ログと監視.md) | ログと監視：CloudWatch Logs に送り、ERROR をメールで知らせる | Accepted |

## TODO が残っているもの

なし。
