# 0017 画面のコードの linter：ESLint

## 状態

Accepted（2026-12-09）。2回目（型を見る版・hook）を 2026-12-10 に反映

## 背景

- 画面のコード（`frontend/`）で今動いている見張りは、書き方の Prettier（[0008](0008-品質の多層防御.md)）、型チェックの `tsc`、テストとカバレッジの Vitest（[0012](0012-フロントのビルドとテスト.md)）。
  まちがいやすい書き方（React の hooks の使い方など）を見る linter はなかった（`docs/ai-review-log.md` #173 でバックログにした）。
- 2026-12-09 に、ユーザーが ESLint を入れると決めた。先に今のコードに試し、指摘の数と時間を測った（下の「結果」）。

## 決定

### 道具と決まり

- ESLint（9.39.5）を `frontend/` に入れ、設定は `frontend/eslint.config.js` に `defineConfig`（`eslint/config`）で書く。対象は `src/**/*.{ts,tsx}`・`vite.config.ts`・設定ファイル自身（`eslint.config.js`）。
- 型の情報は `projectService` で `tsconfig.json` から読む。設定ファイル自身は `tsconfig.json` の外なので、`allowDefaultProject` で読む。
  設定ファイルの型のために `@types/node`（`/// <reference types="node" />` で読む。`tsconfig.json` は画面の型だけを読むため）と `@types/eslint-plugin-jsx-a11y` を入れた。
- React の版は設定に直接書かず、`'detect'`（`node_modules` の react から読む）にする。React を上げても設定を直さなくてよい。
- 入れる決まり：

| 決まり | 何を見るか |
|---|---|
| JavaScript の基本（`@eslint/js` の recommended） | 使っていない変数、書きまちがえた名前、通らない条件など |
| TypeScript（`typescript-eslint`） | TypeScript の書き方のまちがいと、型の情報を使って見るまちがい（非同期の処理の放置、型があいまいな値など）。2回目（2026-12-10）に型を見る版に上げた |
| React（`eslint-plugin-react`） | JSX の書き方のまちがい（一覧の key がない、など） |
| React の hooks（`eslint-plugin-react-hooks`） | effect の依存の入れ忘れなど、hooks の決まり |
| 画面の使いやすさ（`eslint-plugin-jsx-a11y`） | 画像の説明の文、入力欄のラベル、キーボードで操作できるか、など |

- **Prettier とは分ける。** 書き方（改行・空白など）は Prettier に任せ、ESLint はまちがいだけを見る。`eslint-config-prettier` を設定の最後に置き、ぶつかる決まりを止める（試したとき、止めた 359 の決まりのうち、最後に置いたあとも動いているものは 0）。
- **注意（warning）も失敗にする**（`npm run lint` は `eslint --max-warnings 0 .`）。`react-hooks/exhaustive-deps` は注意として出るので、そのままだと verify が止まらない。

### 2段階で強くする

| 段階 | 決まりの強さ | 今のコードへの指摘 | やること |
|---|---|---|---|
| 1回目（2026-12-09） | 型を見ない版（`tseslint.configs.recommended`） | 1件 | 道具を入れ、verify で動かす。指摘の1件を直す |
| 2回目（2026-12-10） | 型を見る版（`tseslint.configs.recommendedTypeChecked`） | 76件（アプリ 34・テスト 42。自動で直せるものは 0）と、設定ファイル自身 2件 | 78件をすべて直す（どの決まりも止めていない）。ファイルを変えたあとの hook（`.claude/hooks/format_and_test.py`）にも入れる |

- 理由：道具を入れる変更と、コードを直す変更を分けると、それぞれを確かめやすい。76件は自動で直せず、動きが変わりうる直しもある。
- もっと厳しい版（`strictTypeChecked`、122件）は、書き方の好みが多いので入れない。

### 動かす場所

| 場所 | 入れるか | 理由 |
|---|---|---|
| `./mvnw verify` | 入れる（1回目） | pre-push・Stop の hook・CI でも動く。Prettier の確認と同じ verify の段階に置く |
| ファイルを変えたあとの hook | 入れる（2回目） | 1ファイル約 2.3〜2.7 秒で、コマンド1つの時間切れ（25 秒）に収まる。AI のまちがいにその場で気づける。Prettier のあと、`vitest related` の前に動かす。コマンドが3つになり 25 秒 × 3 が 60 秒を超えるので、hook 全体の制限を 60 秒から 90 秒にした（ユーザーが決定） |
| コミットの前（lefthook） | 入れない | push の前の verify で同じ見張りが動く |
| CI | verify に入るので、別に足さない | |

### TypeScript 6 と 7 を並べて入れる

- `typescript-eslint`（8.74.0）は TypeScript 7 に対応していない（対応は `>=4.8.4 <6.1.0`）。TypeScript 7 には、ほかの道具から呼び出すための JavaScript の API がなく、試すと「typescript-eslint does not support TS 7.0」で止まった。
- TypeScript の公式の案内（TypeScript 7.0 の発表の「Running Side-by-Side with TypeScript 6.0」）のとおり、npm の別名で並べて入れる：
  - `"typescript": "npm:@typescript/typescript6@6.0.2"`：ESLint が読む（中で TypeScript 6.0.3 を使う）
  - `"@typescript/native": "npm:typescript@7.0.2"`：`tsc`（型チェック・`npm run build`）は今までどおり 7.0.2
- `npm run build` の型チェックは、7.0.2 の `tsc` を道のりで名指しする（`node node_modules/@typescript/native/bin/tsc`）。
  6.0 の互換パッケージが中で使う `typescript@6.0.3` も `tsc` という名前のコマンドを持ち、`node_modules/.bin/tsc` がどちらを指すかは、npm が部品を並べる順で決まるため。
  7 で動いていることは `cd frontend && node node_modules/@typescript/native/bin/tsc --version`（`Version 7.0.2`）で確かめられる。
- 手で型チェックするときは `npx tsc` を使わない（TypeScript 6 で動くことがあるため）。確かめ方は `node node_modules/@typescript/native/bin/tsc`。
- **やめる条件**：`typescript-eslint` が TypeScript 7 に対応したら、`typescript` を 7 に戻し、`@typescript/native` を消す。`npm run build` のコマンドも、元の書き方（`tsc --noEmit && vite build`）に戻す。

### 版

公開から7日以上たった版に固定する。間接の部品も含め、`npm install --before=2026-12-02` で入れた（[0008](0008-品質の多層防御.md)）。
2回目に足した `@types/node`・`@types/eslint-plugin-jsx-a11y` は `npm install --before=2026-12-03`（UTC）で入れた。間接の部品は `undici-types` 7.24.6（2026-03-25 公開）だけ。

【2026-12-15 に変えた】下の表には版の数字を書かない。今の版は `frontend/package.json` で見る（理由は [0008](0008-品質の多層防御.md)「使うツールの版」）。
どれも `frontend/package.json` で固定し、Dependabot（npm）が見る。ただし `typescript`（6.0 の互換パッケージ）と `@typescript/native` は手で上げる（上の「TypeScript 6 と 7 を並べて入れる」、[0019](0019-Dependabot.md)）。

| 部品 | メモ（版を選ぶときに気をつけること） |
|---|---|
| eslint・@eslint/js | 入れたときは 9 系にした。10 系もあったが、`eslint-plugin-react`・`eslint-plugin-jsx-a11y` が 10 に対応すると書いていなかった。10 に上げる PR が来たら、この2つが対応しているかを確かめる |
| typescript-eslint | TypeScript 7 に対応したら、TypeScript を並べて入れるのをやめる（上の「やめる条件」） |
| eslint-plugin-react | |
| eslint-plugin-react-hooks | |
| eslint-plugin-jsx-a11y | |
| eslint-config-prettier | |
| globals | |
| @typescript/typescript6（`typescript` の別名） | 中の TypeScript は 6.0 系。Dependabot に上げさせない |
| @types/node | 2回目に足した。Node の版（`pom.xml` の `nodeVersion`）と同じ major に合わせる |
| @types/eslint-plugin-jsx-a11y | 2回目に足した |

## 検討した他の案

| 案 | 採らなかった理由 |
|---|---|
| oxlint | TypeScript を使わずに動き、速い。TypeScript 7 の問題も起きない。ただ、型の情報を使う決まりと、React の hooks の決まりは ESLint のほうがそろっている |
| SonarQube | プロジェクト全体の健康診断（重複・複雑さ・セキュリティなど）。サーバーが要り、書いたそばで気づく使い方には向かない。全体を定期的に見る道具として、バックログに置く |
| Semgrep | 独自の決まりやセキュリティの見張りを書ける。React の hooks の決まりはない。金額に `double`・`float` を使わないことの確認（今は grep。スキル②）を置きかえる案として、バックログに置く |
| ESLint を `frontend/` とは別の npm のプロジェクトに置く | TypeScript 7 と分けられるが、ESLint が React の型などの画面の部品を読めるようにする手間が増える |
| まとめて1回で「型を見る版」にする | 上の「2段階で強くする」の理由 |

ESLint を選んだ理由：React の hooks の決まり（`react-hooks/exhaustive-deps` など）がそろっていて、verify と、2回目からはファイルを変えたあとの hook で、書いたそばで気づける。

## 結果

- 1回目の指摘の1件（`ApplicationList.tsx` の effect の依存の入れ忘れ）は、動きのまちがいではなかった（親が変わらない関数を渡しているため）。
  ただ、依存に入れると、描くたびに作り直されて読み直しが止まらなくなる。2026-12-01 に「今は変えない」と決めていた 003 の Minor 10（`specs/003-card-application/tasks.md`）を、ESLint を入れるのに合わせて変え（ユーザーが決定）、`useEffectEvent` で包んで直した。
  テストを先に書き、直す前に落ちること、依存に入れて壊すと「読み直さない」のテストが落ちること（読み込みが 104 回）を確かめた。
- 時間（1回目）：`npm run lint` は約 5 秒（型を見る版は約 6〜7 秒）。`./mvnw verify` は 58 秒（同じ日、ESLint を入れる前は 50〜53 秒）。
- メモリ：`./mvnw verify` の間の使用は最大 4,185MB（全体は約 7.9GB。VS Code の Java の拡張機能は止めている）。
- `frontend/node_modules` は約 105MB 増える。
- 間接の部品のうち、もともとあった `@babel/parser`・`@babel/types`・`@babel/helper-string-parser` が 7.29.14 から 7.29.15 に上がった（`eslint-plugin-react-hooks` が使う `@babel/core` が求めるため。7.29.15 は 2026-11-20 公開）。

### 2回目（2026-12-10）

- 直し方（決まりの種類ごとにコミットした。動きは変えていない）：

| 決まり | 件数 | 直し方 |
|---|---|---|
| `unbound-method` | アプリ 14 | 入力エラーの表示の関数（`shared/fieldErrors.tsx`）を、`this` に頼らないアロー関数にした。14件とも、この関数を分割代入で取り出していたため |
| `no-unsafe-assignment` | アプリ 7 | `response.json()` の型が any のため。API の契約の型として読む `shared/readJson.ts` にまとめた。中身を確かめないのは今までどおり |
| `no-floating-promises` | アプリ 5 | 待たずに呼ぶ非同期の処理に `void` を付けた。呼ぶ API の関数は、通信の失敗も結果として返し、例外を投げない（`api.test.ts` で確かめている） |
| `no-misused-promises` | アプリ 7 | `onSubmit`・`onClick` には、非同期の処理を `void` で呼ぶ関数を渡した。先に「送ってもブラウザ標準の送信をしない」テストを登録とログインのフォームに足し、`preventDefault` を消すと落ちることを確かめた |
| `no-unsafe-*` | テスト 39 | `fetch` の偽物を `vi.fn<typeof fetch>()` で作り、送った値を型どおりに読む。ヘッダーは今までどおり、名前を大文字小文字まで一致で見る |
| `require-await` | テスト 3 | `await` のない偽物の処理を `async` にせず、`Promise.resolve` で返す |
| 設定ファイル自身 | 2 | 型の部品（`@types/node`・`@types/eslint-plugin-jsx-a11y`）を入れた |

- テストのコードだけ決まりを止めたものはない。
- 書き方を `defineConfig` にし、React の版を `'detect'` にしたことで、効いている決まりが変わっていないことを、`src/App.tsx`・`src/App.test.tsx`・`vite.config.ts` で前の設定と比べて確かめた。
- わざと悪い書き方（待たない Promise、使っていない変数）を、画面のコードと設定ファイル自身に流して、止まることを確かめた。本物の hook でも、待たない Promise を書くと ESLint の失敗が返ることを確かめた。
- 時間：`npm run lint` は約 3.3 秒 → 約 7.5 秒（型を見る版）。`./mvnw verify` は、2回目の前 54.3〜60.0 秒 → 66〜73 秒（3回ずつ）。
  確かめたのは、ESLint 単体が約 4 秒増えたこと。残りの約 8 秒は、測っている間に人が手元で別の作業をしていたので、その影響の可能性が高い（確かめていない）。落ち着いた状態で測り直すことをバックログに置いた。
- メモリ：`./mvnw verify` の間の使用は最大 5.4GB（動かす前が約 3.4GB）。

### 良い影響

- React の hooks の決まりなど、テストや型チェックでは見つけにくいまちがいに、verify で気づける。
- Prettier と役割を分けたので、書き方の指摘がぶつからない。

### 悪い影響

- `typescript` の名前で 6.0 を入れているので、ほかの道具が `typescript` を読むと 6.0 になる。今は ESLint だけが読む（`tsc` は 7.0.2、Vitest・Vite は使わない）。道具を足すときは、どちらの版を読むかを確かめる。
- verify が数秒長くなる（型を見る版で ESLint 単体がさらに約 4 秒）。
- フロントのファイルを変えるたびに、hook が ESLint の分（約 2.3〜2.7 秒）長くなる。
- 型を見る版は、`void` を付ければ「待たない」ことを通す。`void` を付けた処理が本当に例外を投げないかは、ESLint では見ない（テストで確かめる）。
- `eslint-plugin-react`・`eslint-plugin-jsx-a11y` は更新が止まりぎみで、ESLint 10 に上げられない。
