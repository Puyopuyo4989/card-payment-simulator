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
- **検証は人が行い、記録に残す**：一言 → レビュー → 一行メモ
- Claude Codeが自分自身を縛るhookは、中身の確認と止まるかのテストを必ず人が行う
- Claude Codeは権限確認のモードをデフォルトのまま使い、全部自動で許可する設定は使わない
- git hooksが入るまで（Day3まで）は、コミットとpushを人が行う。仕組みでミスを止められるようになった分だけ、AIに任せる範囲を広げる
- **AIの「確かめました」は、同じAIによる自己確認として扱う**。大事な値は、別の方法（レビュー役の別計算、Excel、テスト）で確かめる
- **AIが頼んでいない作業を足したとき**は、次の3つで受け入れるかを判断する：頼んだことの目的に沿っているか／頼んだ作業の範囲の中か／報告されているか

## 毎日の決まりごと
- 始め：その日の完了条件を確認する
- 作業中：AIの回答を受け取る → 自分で一言「気になるところ」を書く → レビュー
- 一行メモ：1日の終わりに、レビュー役（Claude）がその日の気づきを`docs/ai-review-log.md`の追記分としてまとめる。自分は内容を確認して追記する（時間を優先するため、11/16に変更）
- 選定理由は、その場でADRに書く（資料の材料になる）
- 作業の区切り（PRのマージなど）で、Claude Codeの会話を`/clear`する
- 終わり：実績と翌日に持ち越すことを、下の「実績」に1行で残す。Codespaceを停止する。EC2を使った日は、使わない時間にインスタンスを停止する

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
- `node_modules` の消失（11/26・11/30・12/02）と誰も流していない verify の原因の調査：VS Code の Java の拡張機能の自動ビルド（`java.autobuild.enabled`）が、pom.xml の変更をきっかけに npm の手順を動かしたことが**有力（確定ではない）**。12/03 に 004 の verify が `node_modules` のファイルが見つからずに落ちたとき、同じ時刻に拡張機能（redhat.java）の子として `npm test` が動いていた。`java.configuration.updateBuildConfiguration` はもともと interactive なので、それではないと考えた。12/03 に人が `java.autobuild.enabled` を false にした。false にしたあと、pom.xml を変えても（004 の T014〜T018）、verify は `node_modules` の件で落ちなかった。また起きたら確定ではないとわかるので、直さずに止めて報告する
