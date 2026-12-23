# スプリント計画（2026/11/16〜11/27）

## スプリントゴール
クレジットカードの支払シミュレーション（分割払い・リボ払い）とカード申込管理のMVPを、
品質基準（カバレッジ90%・TDD・hooks）を守った状態でAWS EC2にデプロイし、
11/26（木）16:00までにレポート（pptx）を提出する（11/24に変更。元は11/27（金）17:00に上司へ説明）。

## 前提
- 稼働：1日8時間（11/16は午後のみ）
- **11/23（月・勤労感謝の日）は作業しない（11/17に決定）**。遅れは残業と翌日の巻き取りで取り戻し、それでも足りなければ機能を減らす
- 開発環境：GitHub Codespaces
- 技術スタック：Spring Boot＋React（TypeScript）、ビルドはMaven、リポジトリは1つ、ビルド成果物も1つ（jar）
- デプロイ先：AWS EC2（前回の課題のAWSアカウントを使用）。アプリとPostgreSQLをdocker composeで動かす
- デプロイ方法：GitHub Actionsでイメージを作成 → GHCRに保存 → OIDCとSSMでEC2に反映（SSHのポートを開けない、AWSの鍵をGitHubに保存しない）
- 提出物：**11/26（木）16:00までにpptxのレポートを提出**（11/27 17:00の説明の代わり。11/24に変更）

## デイリー計画

| 日付 | 午前 | 午後 | 完了の条件 |
|---|---|---|---|
| 11/16（月）Day1 | — | この計画を確定する。リポジトリ・Codespaces・Claude Code・Superpowers・SpecKitを準備する。**mainブランチの保護設定**と**PreToolUseのhook**を入れる | PreToolUseのhookが、わざと頼んだ危険なコマンドを止める。mainへの直接pushが拒否される |
| 11/17（火）Day2 | constitution（v1.0.0）。3機能の仕様（specify・clarify） | ADR（0001〜0012）。分割払いのplan・tasks・analyze | constitution・3機能の仕様・ADR・分割払いの設計とタスクがmainに入っている |
| 11/18（水）Day3 | constitutionの改定（v1.1.0：個人情報もダミーだけ）。`.gitignore`に一時ファイル（`memo-*.md`・`*-questions.md`）を追加。devcontainer.json（Java 25・Node.js 24の固定、Claude CodeとSuperpowersの自動インストール）。分割払いのtasksのPhase 1（Mavenの土台、フロントを同梱した1つのjarで見出しを表示） | **ADR 0006**（カバレッジの計測ツールと除外対象。別のPR）→ カバレッジの閾値。CI（GitHub Actions）とRulesetのCI必須。**lefthook**（pre-commit・commit-msg）。**PostToolUseのhook** | 1つのjarで画面が開く。CIが通る。わざとカバレッジを下げるとCIが落ちる。各hookがわざとした違反を止める |
| 11/19（木）Day4 | PostgreSQL（compose）＋Flyway、Dockerfile | **EC2の用意とCD**（OIDC＋SSM、セキュリティグループでIP制限、予算アラート）。見出しの画面を自動デプロイする | mainにマージするとEC2に自動でデプロイされ、ブラウザから画面が見える |
| 11/20（金）Day5 | **Stopのhook**、**pre-push**、**自作スキル①（金額計算のレビュー）・②（PR前の確認）**。分割払い：tasksのPhase 2〜3（US1） | 分割払い：tasksのPhase 4〜6（US2・US3・仕上げ）。PRを出してレビューする | 分割払いがEC2上の画面から使える。カバレッジ90%以上 |
| 11/23（月・祝） | **作業しない** | **作業しない** | — |
| 11/24（火）Day6 | リボ払い：`/speckit-plan`→`tasks`→`analyze`。計算ロジックとAPI（TDD） | リボ払い：画面。PRを出してレビューする | リボ払いがEC2上の画面から使える |
| 11/25（水）Day7 | Minor 7の修正（朝）→ 申込管理（003）：`/speckit-plan`→`tasks`→`analyze` → バックエンド・DB（TDD） | 申込管理：フロント → PR・デプロイ → **判断③** → レポートの骨組み（30分）→ 時間があればカンマのShould | 全機能（Mustだけ）がEC2上の画面から使える。レポートの骨組みがある |
| 11/26（木）Day8 | **EC2での最終確認**・`/security-review`・カード情報と個人情報が入っていないかの目視 → 振り返り（KPT） | pptxのレポート（ドラフトはレビュー役が作り、はるさんが直す）→ 最終確認 → **16:00までに提出** | 品質基準をすべて満たしている。16:00までにレポートを提出した |
| 11/27（金）Day9 | 予備（上司からの質問・カンマのShould・ログの整理） | 同左 | — |

※ Day7〜Day9は11/24に変更した（レポートの締切が11/26（木）16:00・pptxの提出に変わったため）。画面のスクショ（分割払い・リボ払い・入力エラー・フォーカス・狭い画面）は11/24に撮影済み。

※ Day8（11/26）の時間割は、11/25に次のとおり決めた。

- 9:00〜10:00 EC2で全機能の最終確認（3つのタブ）、/security-review、カード情報と個人情報が入っていないかの目視
- 10:00〜10:30 スクショの整理と撮り直し、KPTを2〜3個ずつ選ぶ
- 10:30〜14:00 pptxのドラフト（レビュー役が作る）→ はるさんが直す
- 14:00〜15:30 最終確認（数字・誤字・スクショ）
- **15:30 提出（締切は16:00）**
- レポートの章立て（10枚）とデザイン（紺・黒をベースに、強調は明るい青1色）は11/25に決めた

### 見積もりと余裕（11/17時点）
- 使える時間：7日（Day3〜Day9）× 8時間 ＝ 56時間
- 見積もりの合計：54時間（Day5とDay7は、見積もりの時点で8時間を超えている）
- 余裕は2時間。これまでの実績では1日あたり1〜1.5時間遅れているため、残業と翌日の巻き取りで吸収する

### 判断のタイミング
遅れの判断を先延ばしにしないため、次の時点で確認し、遅れていれば下の「削る順番」を発動するかを決める。
- **Day3（11/18）の終わり**：土台（1つのjarで画面、CI、カバレッジの閾値、lefthook）が終わっているか
- **Day5（11/20）の終わり**：分割払いが画面まで終わっているか
- **Day7（11/25）の終わり**：申込管理の画面が終わっているか

## Skills・Hooksの導入計画
考え方：
- AIに作業させる前に、ミスを止める仕組みを置く
- 自動チェックは、チェックする対象（コードやビルド）ができてから足す
- 1つ入れるたびに、わざと違反して止まるかを確かめる
- 止めすぎていないか（ふだんの開発操作まで止めていないか）も確かめる

| 日 | Claude Code hooks | git hooks・GitHub設定 | スキル |
|---|---|---|---|
| Day1 | PreToolUse：危険なコマンド（`rm -rf`、`git push --force`など）と`.env`の読み取りをブロック | mainブランチの保護設定（Day2以降はPRで進める） | Superpowers・SpecKitを導入（既製品） |
| Day3 | PostToolUse：編集後に自動でフォーマットと関連テスト。PreToolUseの許可リスト見直し（`rm -rf target`などが邪魔になった場合） | lefthook：pre-commit（フォーマット・lint・シークレット検知）、commit-msg（メッセージの形式チェック）。RulesetにCI必須を追加 | devcontainer.jsonでClaude CodeとSuperpowersを自動で入れる（環境の再現性） |
| Day5 | Stop：作業を終える前にテストとカバレッジを確認 | pre-push：テスト全件とカバレッジ90% | 自作①：金額計算のレビュー（ADR 0005が照合先）。自作②：PR前の確認（テスト・カバレッジ・`/speckit-analyze`・レビューをまとめて実行）。時間が足りなければ①はDay6へ |
| Day6〜 | 運用で困ったら追加・調整 | 同左 | 同左 |

※ 自作スキル③（カード情報のチェック）は、デプロイ作業を追加したため見送り。Day8に手動で確認する。

## ツールの使い分け
- **SpecKit：何を作るかを決める**（constitution → specify → clarify → plan → tasks → analyze）
- **Superpowers：どう作るかを守らせる**（test-driven-development・systematic-debugging・requesting-code-review・verification-before-completion）
- 実装では、tasks.mdのタスクを**Phase（ストーリー）単位**でSuperpowersのTDDで進め、人は各PhaseのCheckpointで確認する
- Superpowersのbrainstormingとwriting-plansは使わない（SpecKitと成果物が二重にならないようにするため）
- SpecKitは`.specify/feature.json`（gitの管理外）で作業中の機能を決める。機能を切り替えるとき、Codespaceを作り直したときは、自分で向け直す

## 人とAIの分担
- **判断は人**：要件・基準・選定理由は、説明責任を持つ人が決める
- **生成はAI**：文書やコードの下書きはClaude Codeに任せる
- **権限が要る操作・元に戻せない操作は人**：GitHubの設定、mainの保護、ログイン、AWSの設定（IAM・EC2・予算アラート）など
- **検証は人が行う**：一言 → レビュー。確かめた結果は、PRの説明文と各機能の`tasks.md`に残す（constitution 1.2.0。レビューログへの記録は12/10でやめた）
- Claude Codeが自分自身を縛るhookは、中身の確認と止まるかのテストを必ず人が行う
- Claude Codeは権限確認のモードをデフォルトのまま使い、全部自動で許可する設定は使わない
- git hooksが入るまで（Day3まで）は、コミットとpushを人が行う。仕組みでミスを止められるようになった分だけ、AIに任せる範囲を広げる
- **AIの「確かめました」は、同じAIによる自己確認として扱う**。大事な値は、別の方法（レビュー役の別計算、Excel、テスト）で確かめる
- **AIが頼んでいない作業を足したとき**は、次の3つで受け入れるかを判断する：頼んだことの目的に沿っているか／頼んだ作業の範囲の中か／報告されているか

## 毎日の決まりごと
- 始め：その日の完了条件を確認する
- 作業中：AIの回答を受け取る → 自分で一言「気になるところ」を書く → レビュー
- 選定理由は、その場でADRに書く（資料の材料になる）
- 作業の区切り（PRのマージなど）で、Claude Codeの会話を`/clear`する
- 終わり：Codespaceを停止する。EC2を使った日は、使わない時間にインスタンスを停止する

## 実績
| 日付 | できたこと | 持ち越し・計画変更 |
|---|---|---|
| 11/16（月）Day1 | 計画確定。Codespaces・Claude Code・Superpowers・SpecKitを導入。リポジトリをPublic化し、Rulesetでmainを保護（直接pushの拒否を確認）。PreToolUseのhookをTDDで作成（すり抜け対策を追加、ユニットテストgreen、本物のClaude Codeでブロックを確認） | constitutionと3機能の仕様はDay2午前へ。SpecKitのplan／tasksは機能ごとに実装日の直前に行う方式に変更。EC2へのデプロイが必要と判明し、Day4午後にCDを追加 |
| 11/17（火）Day2 | constitution v1.0.0（ビルドツールはMavenに決定、技術選定はADRへ）。3機能の仕様（分割払い：初回寄せ、リボ払い：元利定額、申込管理：履歴＋否決理由＋担当者名、状態での絞り込み）。認証は作らないと決定。ADR 0001〜0012（0006のみProposed）。分割払いのplan・tasks・analyze（CRITICALを解消）。残業で完了 | 朝にCodespaceを二重に作成して約1.5時間の遅れ。スキル①はDay5へ、ADR 0006はDay3へ。constitution v1.1.0（個人情報）をDay3朝に追加。**11/23は作業しないと決定**し、判断のタイミングを設定 |
| 11/18（水）Day3 | constitution v1.1.0（個人情報もダミーのみ）。devcontainer（Java 25 Temurin・Node.js 24・Docker、Claude Code・Superpowers・lefthook・gitleaksの自動インストール）。Mavenの土台（1つのjarで画面を表示）。ADR 0006（JaCoCo・@vitest/coverage-v8、除外は最小限）と90%の閾値。CI（GitHub Actions、actionはハッシュで固定し7日ルール）＋RulesetのCI必須。lefthook（mainへの直接コミット禁止・gitleaks・Spotless（AOSP）・Prettier・commit-msg）。PostToolUseのhook（フォーマットと関連テスト）。PreToolUseで--no-verifyなどgit hooksの回避をブロック。Secret scanningとPush protectionを有効化。**判断①：土台は予定どおり完了。削るものなし** | 子プロセスが残るとPostToolUseのタイムアウトが効かない問題（既知の限界としてREADMEに記載）。post-create.shのMavenの準備は、次にコンテナを作り直したときに確認。`.gitignore`に`MEMO-*.md`を追加 |
| 11/19（木）Day4 | アプリをPostgreSQLにつないだ（compose・Flyway V1・actuatorはhealthのみ公開、テストはTestcontainersでコンテナを1つだけ共有）。本番用のDockerfile（Build once：CIのjarをコピーするだけ、root以外で実行、Temurin 25.0.5をダイジェストで固定）とcompose.prod.yaml（DBは外に公開しない、.envはEC2にだけ置く）。PreToolUseのhookの止めすぎを修正し、CLAUDE.mdに「止められたら回避しない」「ファイルの編集はEdit/Writeで」を追加。AWS：EC2（SSMのみ、SSHなし、8080は自分のIPのみ）、GitHub用のOIDCとIAMロール（このEC2へのSSMコマンドだけを許可）。CD（main→GHCR→OIDC→SSM→EC2）で自動デプロイに成功し、動いているイメージのタグがマージしたコミットと一致することを確認（deployは1分3秒） | SSMの待ち時間（600秒）は、2回目のデプロイ時間を見て縮める。開発環境とCIのJavaのパッチの版の固定は次のスプリントで検討。EC2を停止して起動し直すとパブリックIPが変わる（アクセスするURLが変わる） |
| 11/20（金）Day5 | Stopのhook（応答を終える前に./mvnw verify、変更がなければ飛ばす、stop_hook_activeで止め続けない）とpre-push（push前に./mvnw verify）。自作スキル②（pre-pr-check）を作り、CLAUDE.mdに「PRの前に必ずスキル②を使い、結果をPRの説明文に貼る」を追加。分割払いのUS1〜US3（計算・返済表・入力エラー）を完成（テスト：バックエンド548件・フロント44件、行・分岐カバレッジ100%）し、EC2に自動デプロイして画面で確認。画面の確認で出た要望（入力欄のカンマ・年率の.0、緑を基調としたデザイン）を、Should（FR-015〜FR-022）として仕様に追加（未実装）。**判断②：分割払いは画面まで完了。削るものなし** | 予定外の対応で約3時間中断し、残業で完了。Stopのhookと手動のverifyが同時に動くとぶつかる（2回発生）→ Day6朝に修正。スキル①・共通の例外のcommonへの移動はDay6。Should（FR-015〜FR-022）をいつやるかはDay6朝に決める |
| 11/24（火）Day6 | 朝：hookの同時実行の対策（other_builds.pyで、ほかのMavenのビルドが動いているときはhookを飛ばす。spring-boot:runは対象外）。リボ払い（002）を、バックエンド・共通の例外のcommonへの移動・フロント（タブで切り替え）まで完成させ、マージしてEC2に自動デプロイ。自作スキル①（money-calc-review）を作り、わざと入れた違反8件をすべて見つけ、誤検知0件を確認。夜（残業）：Shouldのデザイン（FR-019〜FR-022）を実装。配色はCSSの変数1か所にまとめ、コントラスト比をテストで確認。画面を目で見て確かめ、マージしてデプロイ（テスト：バックエンド733件・フロント107件、行・分岐カバレッジ100%）。**レポートの締切が11/26（木）16:00（pptx）に変わった** | 原因不明のverifyの失敗（pre-pushでnpmのテスト1件、JVMのクラッシュ）。JVMのクラッシュは、アプリを動かしたままだったことによるメモリ不足が有力（確定ではない）。CLAUDE.mdに手順（verifyの前にアプリを止める、クラッシュしたらcleanの前にdumpとfree -mを残す）を追加。Minor 7（CLAUDE.mdのgit restore/checkoutの例外が広すぎる）はDay7の朝に直す。Shouldのカンマ・.0（FR-015〜FR-018）は未着手 |
| 11/25（水）Day7 | 朝：Day6の締めの反映、Minor 7（CLAUDE.mdのgit restore/checkoutの例外を「ファイルを指定したときだけ」に絞り、まとめて戻す操作をPreToolUseのhookでも止める）。申込管理（003）：plan・tasks・analyze → バックエンド（登録・一覧・詳細・状態の変更・楽観ロック）→ 画面 → Mustをマージ・デプロイし、EC2で1件登録して確認。Should（キーワード検索・20件ずつのページ分け、承認・否決を「選んでから決定する」2段階に、画面の直し）もマージ・デプロイ。**判断③：申込管理のMustは完了。Shouldにも進む**。残業：入力欄のカンマ・.0（分割払いFR-015〜018、リボ払いにもspecを足してから同じ動き）をマージ・デプロイ。**Shouldはすべて完了**。レポートの章立て（10枚）を決めた（テスト：バックエンド1003件・フロント約270件、カバレッジはフロント100%・バックエンド行99.83%・分岐100%） | Codespacesの無料枠が21時ごろに尽きる計算だったため、支払い方法と予算の上限を設定。バックエンドの行カバレッジ1行（`CardApplicationService.list`）は、Shouldを外すときの戻り先として残し、次のスプリントで扱う。Minor（003・入力欄）とT082（例外の依存の向き）は次のスプリントで検討 |
| 11/26（木）Day8 | 朝：前日にCIで1回だけ落ちたフォーカスのテストを調べ、描画を遅らせて再現してから待ち方を直した（PR #40）。リポジトリ全体のセキュリティの確認（gitleaksで履歴全体、SQLインジェクション・個人情報・秘密の値・Actionsの権限）は高・中・低とも0件。EC2のセキュリティグループ（8080だけ、自分のIPだけ、SSHなし）を目で確認。EC2で3つのタブとカンマ・.0を確認。最終の数字を集め、スクショを撮り、pptxのレポート（10枚）を作って**11:50ごろに提出**（締切16:00）。最終の数字：テスト1,282件（バックエンド1,003・フロント279）、hookのテスト77件、カバレッジはバックエンド行99.85%・分岐100%、フロント行・分岐100%、FR 63件（Must 49・Should 14）をすべて実装、マージしたPR 40件、自動デプロイ15回成功 | 調べている途中で`frontend/node_modules`の中身が消えた。原因は特定できず、hookのREADMEの既知の課題に記録して`npm ci`で入れ直した。バックエンドの行カバレッジの1行（使われなくなった`list`）は次のスプリントで扱う |
| 12/03（木） | 004（担当者のログイン）：spec・ADR 0014/0015・plan → tasks（57件）→ analyzeの10件を直す → Phase 1〜4とT041aまで完了。16:00の共有でログインの画面を見せた（フィードバックは特になし） | 朝は約40分遅れたが、予定より先まで進んだ。Phase 5（ログアウトとセッションの期限）は12/04へ。Phase 1の使い捨てのブランチ（spike/staff-auth-checks）は手元だけに残し、T058で消す |
| 12/04（金） | 004：Phase 5（ログアウト・セッションの期限・画面）とT046a・T048a・T048bのミューテーション、Phase 6のT049〜T053、T054の主な流れをブラウザで確認。最後のverify：バックエンド1,171件・フロント389件すべて通過、フロントの行100%・分岐99.62%。終わりにT059（ログイン中・ログアウトを右端に寄せる）を実装 | 会議が重なり、予定どおり〜少し遅れ。スキル②とPRは翌週へ。T054の残り（起動が止まること・パスワードを変える手順・APIでの確かめなど）とT059のブラウザでの確認も翌週へ |
| 12/07（月） | 004：T059は12/04に実装済みと分かった。T054の残り（A〜G）をすべて手で確認し、quickstartのログインの例とパスワードを変える手順を直した。狭い画面の直しT060を足し、1280px・375px・320pxで確認。001のspecにFR-023（狭い幅での折り返し）を追加 | 手で確かめる作業で見つかったことが多く、スキル②・PR・デプロイは12/08へ。T054の#7（004より前の履歴）はT057（デプロイのあとEC2）へ移した。残り：T055 → T056（EC2の.env）→ マージ・デプロイ → T057 → T058 |
| 12/08（火） | 004を本番に反映してEC2で確かめた（T055〜T058完了、PR #47）。EC2の.envからパスワードの行を消し、アプリのコンテナを作り直して、ログインできることを確かめた。Claude Codeの答え方を、やさしいタメ口に変えた（個人のCLAUDE.md、スキル①②に1行。PR #49）。E2E（Playwright）のお試しをして（1回17〜27秒、メモリ0.7GB、ブラウザ700MB、わざと壊すと落ちる）、本格的に入れると決めた（ADR 0016はProposed） | 予定どおり。004は完了。次の候補：自分の担当だけ見る（機能の改善①）、ESLint・dependabot・CodeQL、Minor 3〜5、Whitelabel |
| 12/09（水） | 開発環境をCodespacesから新しいPC（Windows 11・WSL2・Docker Desktop・Dev Containers）に移し、Java・Node・Python・Docker・DBの箱・lefthook・hook・メモリが動くことを確かめた。VS CodeのJavaの拡張機能を止めると、verifyのときの使用メモリが6.4GBから4.4GBに減った。E2Eを本格的に入れた：テスト4本（4本とも通過、12秒）、CIに別のジョブ（最初は必須にしない）、作業環境を作るときにブラウザを入れる、ADR 0016をAccepted。コードレビューのImportant 1件（CIでアプリの起動の失敗の理由が見えない）とMinor 2件を直し、わざと壊して確かめた。devcontainerのロックファイルをコミットした。午後：画面のコードにESLintを入れた（ADR 0017、型を見ない版でverifyに入れる。verifyは58秒・メモリ最大4.2GB）。ESLintの指摘1件（一覧のeffectの依存）はuseEffectEventで直し、003のMinor 10の「今は変えない」を変更した（テストを先に書いて落ちることを確認）。typescript-eslintがTypeScript 7に対応していないため、TypeScript 6と7を並べて入れた。7日の決まりを間接の部品にも当てはめ、npm install --beforeで入れることをADR 0008に足した。PR #50（E2E）・#51（ESLintの1回目）をマージし、Codespacesを消した。何もしていないときの使用メモリは約4.1GBから2.3GBに減った（JavaとPythonの拡張機能を止めた） | CIのe2eのジョブがGitHubで安定するかを見て、必須のチェックにする時期を決める（安定の条件はまだ決めていない）。mainのe2eは、PR #50・#51のマージのあと2回続けて通った（12/10に確認）。必須にするときは、deployがe2eの通過を待つようにも変える（ADR 0016、バックログ）。コードレビューのMinor 6件はバックログへ。箱を作り直したときに、ブラウザが自動で入るかを確かめる。ESLintの2回目（型を見る版・76件・hook）、Semgrep・SonarQubeの検討はバックログへ |
| 12/10（木） | バックエンドの静的解析を決めた：Error Prone・SpotBugs・PMD・Semgrep を今のコードに試し（Java 25 で4つとも動く。アプリのコードへの指摘は Error Prone 0・SpotBugs 22・PMD 1〜19・Semgrep 0）、Error Prone と Semgrep を選んだ（ADR 0018）。1つ目の PR：Error Prone 2.53.0 をコンパイルに入れ、注意も失敗にした。テストのコードだけ日本語のテスト名への指摘（UnicodeInCode）を止め、ほかの3件（StringCaseLocaleUsage）は直した。Java 25 のために .mvn/jvm.config を足した。わざとバグを入れて verify が落ちることを確かめた。verify は main 52.6〜56.6 秒 → 55.6〜65.1 秒、使用メモリの最大は main とのちがいがばらつきの中（5.0〜5.2GB。動かす前が約3.0GBで、12/09 より多い）。Maven の部品の7日の決まりの確かめ方を ADR 0008 に足した。コードレビュー（2回）：1回目の Important 1件（-Werror は Java のコンパイラ自身の注意、たとえば いずれ消す機能を使っている、でも verify を落とす。そのことが書かれていない）は、厳しいままにして ADR 0018 と pom に書いた（ユーザーが決定）。2回目は Critical・Important とも 0。.mvn/jvm.config を足したあとも、lefthook の Spotless の確認が形のくずれを止めることを確かめた。PR #53 を出した（マージ済み。マージのあとの main の CI が Maven Central の HTTP 429 で1回落ち、やり直して通った）。2つ目の PR：Semgrep 1.188.0 で金額の決まりを書いた（`List<Double>`・`double[]`・record の項目も見つける。テスト tools/semgrep/money.java）。pip 26.3 と Semgrep・間接の部品 66 個の版とハッシュを tools/semgrep/lock.py で固定し、作業環境を作るときと CI で入れる。ファイルを変えたあとの hook（約 1.7 秒）、lefthook の pre-commit、CI の verify のジョブで動かす。わざと反したファイルを書いて、3か所とも止まることを確かめた。スキル①②の grep は残し、Semgrep と両方動かして比べる。2つ目の PR のコードレビュー（Important 3件・Minor 5件）を受けて直した：.semgrepignore がないと CI で build・test などの名前のパッケージを丸ごと見ないので、空の .semgrepignore を置き、わなで確かめるテストを足した。インターフェースのメソッドの宣言、型の引数を持つ配列、? extends・? super、instanceof・switch の型、型を書いたラムダの引数を決まりに足した（先にテストを足して 19 行の見逃しを確かめた）。足せない形は ADR 0018 の「分かっている見逃し」に書き、grep をやめる条件に足した（ユーザーが決定）。CI の verify のジョブを ubuntu-24.04 に固定し、install.sh で Python 3.12 であることと pip check を確かめる。ほかの Maven のビルドが動いていても、hook で金額の決まりだけは動かす。ADR 0008 に、7日は UTC で数えることを足した。2回目のレビュー（Important 2件・Minor 3件）を受けて、引数の数を決めない書き方・コンストラクタの引数・小数用の型（DoubleStream・OptionalDouble など。grep でも見逃していた）を決まりに足し（先にテストで 19 行の見逃しを確かめた）、フルネームの型とアノテーションの要素を見逃しの表に書いた。わなのファイルがなくなったらテストが落ちるようにした。grep と両方動かしている間は、grep で見つかる Semgrep の見逃しは Minor、両方で見逃すものだけ Important とすることを ADR 0018 に書いた（ユーザーが決定）。PR #54 をマージした。次の PR：3回目のレビューの Minor（Collectors の小数を返す集計。grep でも見逃す）を決まりに足し（先にテストで 6 行の見逃しを確かめた）、見逃しの表から消した。両方で見逃す形でも、表にある形の仲間なら Minor、新しい種類なら Important とすることを ADR 0018 に書いた（ユーザーが決定）。PR #55 をマージした。午後：ESLint の2回目（ADR 0017）：型を見る版（recommendedTypeChecked）に上げ、指摘 76 件（アプリ 34・テスト 42）と設定ファイル自身の 2 件を、決まりの種類ごとにすべて直した（どの決まりも止めていない）。非同期の処理の直しの前に、登録とログインのフォームが標準の送信をしないテストを足した。設定を defineConfig にし、React の版を detect にした（効いている決まりが変わらないことを比べて確かめた）。設定ファイルの型のために @types/node・@types/eslint-plugin-jsx-a11y を --before=2026-12-03 で入れた。ファイルを変えたあとの hook に ESLint を入れ（1ファイル約 2.3〜2.7 秒）、hook 全体の制限を 60 秒から 90 秒にした（ユーザーが決定）。verify は 54.3〜60.0 秒 → 66〜73 秒（ESLint 単体の増えは約 4 秒。残りは手元の作業の影響の可能性が高い）、使用メモリの最大 5.4GB。PR #56 をマージした。作業環境の箱の作り直しを練習した：自動で入るもの（Claude Code・Playwright のブラウザ・Semgrep など）はすべて入り、手で戻すもの（個人の CLAUDE.md・メモリ・設定ファイル・gh・Claude Code のログイン）は約 7 分で戻せた。verify・E2E・Semgrep も通過。手順書（docs/devcontainer-rebuild.md）を作り、README から辿れるようにした（PR #57、マージ済み）。main の e2e は 2 回続けて通過 | verify の時間の測り直し（ESLint の2回目のあと）はバックログへ。grep をやめる条件と、CI のキャッシュ（HTTP 429）の見直しはバックログへ。SpotBugs・PMD は入れない（理由とあとで入れるときの進め方はバックログ）。コードレビューの Minor 3件（Error Prone はコンパイルしなおすときだけ動く、など）はバックログへ |

12/10 で記録をやめた（人の判断）

## 遅れたときに削る順番
1. 申込管理のShould（キーワード検索・ページ分け）
2. 申込管理の画面を簡単にする（一覧と状態の変更だけ）

品質基準（カバレッジ・TDD・hooks）とデプロイ、レポートの時間は削らない。

※ 11/24に変更：リボ払いは画面まで完成したので、「リボ払いの画面」「リボ払いの機能そのもの」を外した。

## 説明資料の構成（案）
1. 課題とスプリントゴール
2. 要件とMVPの範囲
3. アーキテクチャと技術選定の理由（ADRから）
   - デプロイ構成（GitHub Actions → GHCR → OIDC＋SSM → EC2上のdocker compose）と、選んだ理由（RDSと比べた費用と手間、SSHと比べた安全性）
4. 品質を守る仕組み（TDD・カバレッジ・Claude Code hooks・git hooks・自作スキル）
   - 3層の防御を図1枚で示す：①Claude Code hooks（AIが操作した瞬間に止める）→ ②git hooks（コミット・push前に手元で止める。速いが`--no-verify`で飛ばせる）→ ③CI＋GitHub Ruleset（サーバー側で最後に止める。飛ばせない）
   - git hooksとRulesetの違い（動く場所・タイミング・すり抜けられるか）と、両方を置いて弱いところを補い合う理由（多層防御）を説明する
5. 人とAIの分担、AIの出力をどう検証したか（AIレビューログから）
6. デモ（EC2上で）
7. 結果（テスト件数・カバレッジ・計画と実績の差）
8. 振り返りと次のスプリントでやること（認証の導入など）

## スプリントの結果
- 提出：11/26（木）11:50ごろ（締切16:00）。祝日（11/23）は使わなかった
- 判断①・②は「削るものなし」、判断③は「申込管理のMustは完了。Shouldにも進む」。どの判断でも削ったものはなく、Mustに加えて、Shouldもすべて実装した
- 次のスプリントでやること：認証の導入（ADR 0010）、画面のE2Eテスト、hookの同時実行のぶつかりを防ぐ仕組み、Minorと使われていないコード（`list`・`findAll`）の整理、例外の依存の向き（T082）
- 004（担当者のログイン）のコードレビューの Minor で、次のスプリントでやること（PR #47。2026-12-08 にユーザーが決定）：
  - Minor 3：ログアウトに失敗しても画面に何も出ない（`ApplicationPage.tsx` の `handleLogout`）。失敗の知らせを出し、送っている間はボタンを押せなくする
  - Minor 4：長い担当者名（最大50文字）だと、狭い幅で画面がはみ出す（`index.css` の `.toolbar-end > *` の `white-space: nowrap`）。今の名前では起きない
  - Minor 5：Spring Security が `/assets/**` にも `Cache-Control: no-cache, no-store` を付け、画面のファイルがブラウザにキャッシュされない。1人で使う規模なら実害はほぼない
  - Minor 1（`GET /login` で既定のログイン画面が出るか）：12/08 に T057 で EC2 で確かめ、既定のログイン画面は出なかった（ログインの入り口は増えていない）。
    ただし Whitelabel Error Page が出る。Whitelabel を出さず、アプリのエラーの画面にする
- E2E（ADR 0016）のコードレビューの Minor で、あとに回すもの（2026-12-09 にユーザーが決定。Important 1・Minor 2 件は同じ日に直した）：
  - E2E 用の DB のポートが、すべての接続先に開いている（`e2e/scripts/run.sh` の `-p "${E2E_DB_PORT}:5432"`）。`127.0.0.1:` を付けて、自分の PC の中だけにする
  - `target/` に jar が2つ以上あると、どれを使うかが決まらない（`e2e/scripts/run.sh` の `find ... | head -n 1`）。2つ以上なら止めるか、使う jar の名前を表示する。CI では1つだけなので、手元だけの話
  - ADR 0016 の「`verify` のジョブと手元の verify の時間は変わらない」は少し不正確。PR のときも jar を次のジョブに渡すようになり、その分（数秒と、1日だけ残す成果物）が増えた
  - E2E 用の DB のイメージ（`postgres:18.6`）を、タグではなくハッシュ（ダイジェスト）で固定するか。compose.yaml・Testcontainers と同じ形なので、ADR 0008 の範囲に入れるかから決める
  - `e2e/tests/simulation-without-login.spec.ts` だけ、CSS のクラス（`dl.summary`）で画面の部品を探している。見た目の直しで壊れやすいので、役割や名前で探す形にする
  - `e2e/` の整形（Prettier）を、lefthook と CI のどちらも確かめていない。CI の e2e のジョブに `npm run format:check` を足す（約1秒）
- ESLint の2回目（ADR 0017）のあとの verify の時間を、手元で別の作業をしていない落ち着いた状態で、main と交互に測り直す（2026-12-10 は 54.3〜60.0 秒 → 66〜73 秒。ESLint 単体の増え約 4 秒は確かめた。残り約 8 秒は、測っている間の手元の作業の影響の可能性が高いが、確かめていない）
- 作業環境（devcontainer の `base:…-noble`）・CI の `verify`・`e2e` の OS を、いずれまとめて Ubuntu 26.04 に上げる（ADR 0016・0018。2026-12-14 にユーザーが決定）。
  今は3つとも 24.04 にそろえている。GitHub の `ubuntu-latest` はすでに 26.04 で、`e2e` は 2026-12-14 まで 26.04 で29回通っていた。
  `verify` は Semgrep を入れる Python の版（3.12）のために 24.04 に固定している（ADR 0018）ので、上げるときは Python の版と Semgrep の入れ方も確かめる
- スキル①②の金額の grep をやめる（ADR 0018。2026-12-10 に Semgrep を入れた。grep はすぐには消さず、両方動かして比べている）：
  - やめる条件：アプリのコード（`src/main/java`）を変えた PR を 5 つ以上流す間、次をすべて満たすこと（スキル②で grep と Semgrep の両方を流して比べる）
    - grep が見つけて Semgrep が見逃したものが 0 件（コメントと文字列の中の行は数えない）
    - わなのテスト（`tools/semgrep/test.sh`。決まりのテストと、`.semgrepignore` の確かめ）が、毎回 CI で通っている
    - ADR 0018 の「分かっている見逃し」の一覧を、1つずつ直すか、残すと決めてある（残すと決めたものは、理由を ADR に書く）
  - 満たしたら、人が決めてから、スキル①の確認 1 とスキル②の確認 3 から grep を消し、Semgrep だけにする。ADR 0018 も直す
  - 合わない行が出たら（Semgrep が見逃した）、`tools/semgrep/money.java` にテストを足してから決まりを直し、数え直す
- Semgrep を CI で毎回入れている（`tools/semgrep/install.sh`。この PC では約 13 秒）。キャッシュは使っていない。CI での時間を見て、キャッシュを使うかを決める
- CI が Maven Central から HTTP 429（アクセスが多すぎる）で断られて落ちた（2026-12-10、PR #53 のマージのあとの main の CI。時間をおいてやり直したら通った）。
  原因の推測：pom.xml を変えると、CI の部品のキャッシュ（`setup-java` の `cache: maven`、鍵は pom.xml）が使えなくなり、一度にたくさんの部品を取りに行くため（確かめていない）。
  キャッシュの持ち方（鍵の決め方、前のキャッシュを使う `restore-keys` など）を見直すかを、あとで決める
  - 【2026-12-22】見直した（ユーザーが決定）。2026-12-16 の PR #70 の CI は、Maven 本体の zip を mvnw が取れずに2回落ちていた（ログで確認。HTTP の番号はログに出ないので、429 かは分からない）。
    `ci.yml` で、Maven の部品のキャッシュを actions/cache に替え、同じ月の近い鍵から戻せるようにした（鍵に年と月を入れ、月に1回作り直す）。Maven 本体のキャッシュは setup-java と同じ鍵で持ち続ける。
    Maven の部品のダウンロードのやり直しを 6 回に増やし、Maven 本体を取る手順だけを間を空けて最大 4 回やり直すようにした。
    次の Dependabot の Maven の PR で、近い鍵から戻り、足りない部品だけを取ることを確かめる（まだ確かめていない）
  - 月初め、main でその月の CI がまだ流れていないうちは、PR は部品を全部取り直す。最悪でも前と同じで、やり直しも増やしたので受け入れる（2026-12-22 にユーザーが決定）。
    月初めの失敗が続いたら、月初めに main でキャッシュを作っておく仕組み（schedule など。e2e・deploy は動かさない）を考える
  - Playwright のブラウザ・postgres のイメージ・Semgrep・フロントの npm のキャッシュは、今はしない（2026-12-22 にユーザーが決定）
- SpotBugs・PMD（ADR 0018。2026-12-10 にユーザーが決定）：今は入れない。
  - 理由：今のアプリのコードへの指摘が、わざとの書き方か、まちがいの指摘ばかりで、直す価値のあるバグがなかった（SpotBugs 22 件：リストを持つ record・Spring から受け取った部品を「外から書きかえられる」とするもの 21、実際には null にならない値 1。PMD：例外の言いかえ、Spring に渡す関数の引数、書き方の好み）
  - あとで入れるときは、少しずつ強くする：最初は大事な種類だけを失敗にし、気にしなくてよい種類は理由を書いて止める。PMD は、Maven のプラグイン（3.28.0）の中の PMD が 7.17.0（試したのは 7.30.0 に差しかえた形。7.17.0 のままで Java 25 を読めるかは試していない）。テストのコードでは、日本語のテスト名への指摘（PMD 374 件）を止める
- Error Prone（ADR 0018）のコードレビューの Minor（2026-12-10 にユーザーが決定。Important 1件は同じ日に直した）：
  - Error Prone は、Maven がコンパイルしなおすときだけ動く。前に作ったファイルが `target/` に残っていると、何かを変えるまで動かない（CI は毎回まっさらな状態から作るので問題にならない）。ADR 0018 に「手元で全体を確かめるときは `./mvnw clean verify`」と書く
  - コンパイルの手順だけを直接たたく使い方（`./mvnw compiler:compile`）では Error Prone が動かない（`-Xplugin` を `default-compile`・`default-testCompile` の設定に書いているため）。今はその使い方をしていない。使うようになったら設定の場所を見直す
  - verify の中身の説明が「テスト・カバレッジ・フォーマット」のままのところがある（`lefthook.yml` の pre-push のジョブ名、`.claude/hooks/verify_on_stop.py` の説明）。ESLint（ADR 0017）・Error Prone が足されたことに合わせて直す
- SonarQube（プロジェクト全体の健康診断：重複・複雑さ・セキュリティなど。サーバーが要る。ADR 0017 の「ほかの案」）：全体を定期的に見る道具として、入れるかを検討する
- Dependabot（部品の版を自動で上げる道具）を入れるときは、TypeScript の別名（`typescript` に 6.0 の互換パッケージ、`@typescript/native` に 7.0 を入れている。ADR 0017）を、おかしく上げたり戻したりしないかを確かめる（ESLint の1回目のコードレビューの Minor）
- ESLint 9 はサポートが終わった（今は 9.39.5。ADR 0017）。React とアクセシビリティの部品（`eslint-plugin-react`・`eslint-plugin-react-hooks`・`eslint-plugin-jsx-a11y`）が ESLint 10 に対応したら上げる
- 申込管理の「自分の担当だけ」（005）の索引：変更履歴（`card_application_status_history`）が1万行を超えたとき、または 005 の速さを測る手順（`./mvnw test -Dtest=StaffFilterPerformanceTest -Dperf=true`）で件数か一覧が1秒を超えたときに、担当者の番号と申込番号を組にした索引を足す。SQL の下書きと条件は `specs/005-application-list-overview/research.md` の R4-2（2026-12-11 にユーザーが決定）
- `node_modules` の消失（11/26・11/30・12/02）と誰も流していない verify の原因の調査：VS Code の Java の拡張機能の自動ビルド（`java.autobuild.enabled`）が、pom.xml の変更をきっかけに npm の手順を動かしたことが**有力（確定ではない）**。12/03 に 004 の verify が `node_modules` のファイルが見つからずに落ちたとき、同じ時刻に拡張機能（redhat.java）の子として `npm test` が動いていた。`java.configuration.updateBuildConfiguration` はもともと interactive なので、それではないと考えた。12/03 に人が `java.autobuild.enabled` を false にした。false にしたあと、pom.xml を変えても（004 の T014〜T018）、verify は `node_modules` の件で落ちなかった。また起きたら確定ではないとわかるので、直さずに止めて報告する
- 審査の目安（006）：状態を変えたとき（承認・否決・差し戻しなど）に、そのとき担当者が見た目安（段階と理由）を変更履歴に残す。
  006 では作らない（2026-12-16 にユーザーが決定）。006 の目安は詳細を開くたびに今の決まりで計算し、保存しないので、あとで区切りの数字を変えると過去の申込の目安も新しい決まりで出て、「審査のときに担当者が見た目安」は残らない（`specs/006-screening-guide/spec.md` の Assumptions）
- 文字だけを大きくしたとき（ブラウザの文字の大きさ 200%）、狭い画面（375px・320px）で、申込の詳細の値（日時など）が横にはみ出す。
  余白が rem で決まっていて、文字といっしょに2倍になるため。画面全体の問題なので、006 では直さない（2026-12-17 にユーザーが決定。`specs/006-screening-guide/tasks.md` の T036）。
  項目名のはみ出しは、006 の T038 で直した（`overflow-wrap: anywhere`）。値のはみ出しは残る
  - **済（2026-12-21、`fix/text-zoom-overflow`）**：狭い画面の左右の余白を px にし、見出し・詳細の値・件数・金額は入りきらないときだけ途中で折り返すようにして直した
    （001 spec FR-023 の追記）。E2E の `e2e/tests/text-zoom-overflow.spec.ts` で、幅 320px・文字 200% のとき4つの画面が横にはみ出さないことを確かめる
- 文字 200% のはみ出しの直し（PR #82）のコードレビューの指摘で、あとに回すもの：
  - 狭い画面の余白の値を二重に持っている。`frontend/src/styles/tokens.css` の `--space-narrow-3`・`--space-narrow-4`・`--space-narrow-6`（px）は、`--space-3`・`--space-4`・`--space-6`（rem）と文字の大きさ 100% のとき同じ値で、片方を変えると見た目がずれる
    - **済（2026-12-23、`chore/text-zoom-followup`）**：1か所にまとめると、倍率の変数を足して rem と px の両方を計算する形になり、
      CSS が複雑になる割に「1rem = 16px」の前提は残るため、まとめずに、ずれたら落ちるテスト（`frontend/src/styles/spacing.test.ts`）を足した。
      値を1つずつ変えたとき・名前を変えたときに落ちることを確かめた
  - E2E の「申込の詳細が横にはみ出さない」のテスト（`e2e/tests/text-zoom-overflow.spec.ts`）が、一覧の最初の行を開くため、ほかのテストが作った申込を見ることがある。そのテストで作った申込を開くようにする
    - **済（2026-12-23、`chore/text-zoom-followup`）**：そのテストで作った申込を、申込番号で開くようにした。
      CSS を一時的に壊して（詳細の値を折り返さないようにして）、このテストが落ちることを確かめ、元に戻した
- PR 前の確認のスキル（スキル②）で、SpecKit を通さない PR（例：PR #82）では、`/speckit-analyze` を省く（今は「実行できず・要確認」になる）
  - SpecKit を通さない PR の見分け方は、まだ決めていない
  - `.specify/feature.json` があるかでは見分けられない。このファイルは git の管理外で、作業場所に前の機能を指したまま残る（2026-12-22 に、007 を指すものが残っていることを確かめた）。PR #82 のときは、その作業場所にこのファイルがなかった（PR #82 の説明文）。なかった理由は未確認
- AWS の設定（ロググループ・IAM・SNS・メトリクスフィルター・アラームなど）を、CloudFormation でまとめて作る。今は人が画面で1つずつ作っている（`docs/log-monitoring-setup.md`。007 の T015・T016 で、手順書だけでは足りないところがあった）
- 007 の C10（料金。spec SC-006）を確かめる：**2027年2月の上旬**（1月分の請求が出たあと）
  - 見る場所：AWS の請求の画面で、2027年1月分の CloudWatch と SNS の額（画面のメニューの名前は未確認）。期待は合わせて月 100 円未満（`specs/007-log-monitoring/quickstart.md` の C10）。請求がドルのときは、見た日のレートで円に直す
  - 結果は `specs/007-log-monitoring/tasks.md` の T017 の表の C10 の行に書く。100 円以上なら、ログの量・保存期間を見直すかを人が決める
