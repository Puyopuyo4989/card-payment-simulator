/// <reference types="node" />
// ↑ この設定ファイルは Node で動く。tsconfig.json は画面の型（vite/client）だけを読むので、Node の型（import.meta.dirname など）をここで読む
// 画面のコードの linter（ADR 0017）。書き方（改行・空白など）は Prettier に任せ、ここではまちがいだけを見る。
// TypeScript は「型を見る版」（typescript-eslint の recommendedTypeChecked）。型の情報は tsconfig.json から読む。
// typescript-eslint は TypeScript 7 に対応していないので、package.json で typescript を 6.0 の互換パッケージにしている（ADR 0017）
import js from '@eslint/js'
import prettier from 'eslint-config-prettier'
import { defineConfig } from 'eslint/config'
import jsxA11y from 'eslint-plugin-jsx-a11y'
import react from 'eslint-plugin-react'
import reactHooks from 'eslint-plugin-react-hooks'
import globals from 'globals'
import tseslint from 'typescript-eslint'

const files = ['src/**/*.{ts,tsx}', 'vite.config.ts']

// 型の情報の読み方。tsconfig.json に入っているファイルはそこから読む。
// この設定ファイル自身は tsconfig.json の外なので、allowDefaultProject で既定の設定（tsconfig.json の compilerOptions）を使って読む。
// 型の情報を読むしくみは1つを使い回すので、どのファイルにも同じ設定を渡す
const parserOptions = {
  projectService: { allowDefaultProject: ['eslint.config.js'] },
  tsconfigRootDir: import.meta.dirname,
}

export default defineConfig(
  // ビルドの成果物・依存・自動で作られるもの（.prettierignore と同じ）
  { ignores: ['node/', 'node_modules/', 'dist/', 'coverage/'] },
  // JavaScript の基本と TypeScript（型を見る版）
  {
    files,
    extends: [js.configs.recommended, tseslint.configs.recommendedTypeChecked],
    languageOptions: { parserOptions },
  },
  // React（JSX の書き方。React 17 からの書き方なので、jsx-runtime で React の import を求めない）
  {
    files,
    extends: [
      react.configs.flat.recommended,
      react.configs.flat['jsx-runtime'],
    ],
  },
  // React の hooks（effect の依存など）
  { files, extends: [reactHooks.configs.flat['recommended-latest']] },
  // 画面の使いやすさ（アクセシビリティ）
  { files, extends: [jsxA11y.flatConfigs.recommended] },
  {
    files,
    languageOptions: { globals: { ...globals.browser } },
    // React の版は node_modules の react から読む（React を上げても設定を直さなくてよい）
    settings: { react: { version: 'detect' } },
  },
  // この設定ファイル自身（Node で動く）。型の情報が要るので、@types/node と @types/eslint-plugin-jsx-a11y を入れている
  {
    files: ['eslint.config.js'],
    extends: [js.configs.recommended, tseslint.configs.recommendedTypeChecked],
    languageOptions: { globals: { ...globals.node }, parserOptions },
  },
  // Prettier とぶつかる決まりを止める（いちばん最後に置く）
  prettier,
)
