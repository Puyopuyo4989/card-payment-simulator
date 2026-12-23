import { describe, expect, test } from 'vitest'
import tokensCss from './tokens.css?raw'

/**
 * 狭い画面の余白（--space-narrow-*、px）が、もとの余白（--space-*、rem）と、文字の大きさ 100%（1rem = 16px）のとき同じ値であること。
 * 二重に持っているので、片方だけを変えると、狭い画面の見た目がずれる（001 FR-023 の直し。PR #82 のコードレビューの指摘）
 */

/** 文字の大きさ 100% のときの 1rem（ブラウザの標準の文字の大きさ） */
const REM_IN_PX = 16

/** 今ある組（--space-narrow-<名前> と --space-<名前>）。名前が変わったり消えたりしたら、黙って通らずに落ちるようにする */
const EXPECTED_PAIRS = ['3', '4', '6']

/** tokens.css の `--<前置き><名前>: <値>;` を、名前 → 値 で読み取る */
function readVariables(prefix: string): Map<string, string> {
  const variables = new Map<string, string>()
  const pattern = new RegExp(`${prefix}([\\w-]+)\\s*:\\s*([^;]+);`, 'g')
  for (const match of tokensCss.matchAll(pattern)) {
    variables.set(match[1], match[2].trim())
  }
  return variables
}

const narrow = readVariables('--space-narrow-')
// --space-narrow-* も --space- で始まるので、もとの余白からは除く
const base = new Map(
  [...readVariables('--space-')].filter(
    ([name]) => !name.startsWith('narrow-'),
  ),
)

describe('tokens.css の狭い画面の余白', () => {
  test('狭い画面の余白が、決めた組とちょうど同じだけある（足す・名前を変える・消すと落ちる）', () => {
    expect([...narrow.keys()].sort()).toEqual(EXPECTED_PAIRS)
  })

  test.each(EXPECTED_PAIRS)(
    '--space-narrow-%s（px）が、同じ名前の --space-*（rem）× 16 と同じ',
    (name) => {
      const narrowValue = narrow.get(name)
      const baseValue = base.get(name)
      expect(
        narrowValue,
        `--space-narrow-${name} が tokens.css にない`,
      ).toBeDefined()
      expect(baseValue, `--space-${name} が tokens.css にない`).toBeDefined()

      const px = /^(\d+(?:\.\d+)?)px$/.exec(narrowValue!)
      const rem = /^(\d+(?:\.\d+)?)rem$/.exec(baseValue!)
      expect(
        px,
        `--space-narrow-${name} が px で書かれていない：${narrowValue}`,
      ).not.toBeNull()
      expect(
        rem,
        `--space-${name} が rem で書かれていない：${baseValue}`,
      ).not.toBeNull()

      expect(
        Number(px![1]),
        `--space-narrow-${name}（${narrowValue}）が --space-${name}（${baseValue}）× ${REM_IN_PX} と違う`,
      ).toBe(Number(rem![1]) * REM_IN_PX)
    },
  )
})
