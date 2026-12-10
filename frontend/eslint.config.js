// 画面のコードの linter（ADR 0017）。書き方（改行・空白など）は Prettier に任せ、ここではまちがいだけを見る。
// 1回目は「型を見ない版」（typescript-eslint の recommended）。2回目に「型を見る版」（recommendedTypeChecked）に上げる。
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

export default defineConfig(
  // ビルドの成果物・依存・自動で作られるもの（.prettierignore と同じ）
  { ignores: ['node/', 'node_modules/', 'dist/', 'coverage/'] },
  // JavaScript の基本と TypeScript
  {
    files,
    extends: [js.configs.recommended, tseslint.configs.recommended],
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
  // Prettier とぶつかる決まりを止める（いちばん最後に置く）
  prettier,
)
