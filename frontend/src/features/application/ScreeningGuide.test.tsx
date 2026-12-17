import { render, screen, within } from '@testing-library/react'
import { describe, expect, test } from 'vitest'
import ScreeningGuide, { type GuideState } from './ScreeningGuide'

// 006 spec FR-001〜FR-005・FR-009、research.md R7、tasks T018。値はすべて架空のもの
const NOTE_TRAINING =
  'この目安は、研修用の簡単な参考です。本物の審査の計算（割賦販売法の支払可能見込額など）ではありません。'
const NOTE_DECISION = '承認・否決を決めるのは担当者です。'
const CAUTION_REASON =
  '希望する利用枠（800,000円）は、返済に回せる額（2,760,000円）の5分の1を超え、3分の1以下です。'
const NOT_AVAILABLE_REASON =
  '目安に使う項目（希望する利用枠・ほかの借入の毎月の返済額・勤続年数）が登録されていないため、目安を出せません。'

const success = (
  level: 'GOOD' | 'CAUTION' | 'DIFFICULT' | 'NOT_AVAILABLE',
  reason = CAUTION_REASON,
): GuideState => ({ kind: 'success', guide: { level, reason } })

const allStates: [string, GuideState][] = [
  ['読み込み中', { kind: 'loading' }],
  ['失敗', { kind: 'failed' }],
  ['よさそう', success('GOOD')],
  ['要注意', success('CAUTION')],
  ['きびしい', success('DIFFICULT')],
  ['未登録', success('NOT_AVAILABLE', NOT_AVAILABLE_REASON)],
]

function region() {
  return screen.getByRole('region', { name: '審査の目安' })
}

test('見出し「審査の目安」があり（詳細の画面のほかの区切りと同じ h3）、区切りにその名前が付いている', () => {
  render(<ScreeningGuide state={success('CAUTION')} />)

  expect(
    screen.getByRole('heading', { name: '審査の目安', level: 3 }),
  ).toBeInTheDocument()
  expect(region()).toBeInTheDocument()
})

describe('見出しのすぐあとに段階の名前だけを出し、その下に理由の文を出す', () => {
  test.each([
    ['GOOD', 'よさそう'],
    ['CAUTION', '要注意'],
    ['DIFFICULT', 'きびしい'],
  ] as const)('%s → %s', (level, label) => {
    render(<ScreeningGuide state={success(level)} />)

    // 見出しが「審査の目安」なので、段階は名前だけにする（2026-12-17 の画面の確かめで決定）
    const levelText = within(region()).getByText(label)
    // 子が文字のまとまり1つだけなら、読み上げで区切られない（005 tasks T029 と同じ確かめ方）
    expect(levelText.childNodes).toHaveLength(1)
    expect(levelText.firstChild?.nodeType).toBe(Node.TEXT_NODE)
    // 読み上げで、見出しの次に段階が読まれる（あいだに何も挟まない）
    const heading = screen.getByRole('heading', { name: '審査の目安' })
    expect(heading.nextElementSibling).toBe(levelText)
    const reason = within(region()).getByText(CAUTION_REASON)
    // 理由の文は、段階のすぐあとにある
    expect(levelText.nextElementSibling).toBe(reason)
  })
})

test('未登録（NOT_AVAILABLE）は段階の名前を出さず、理由の文だけを出す', () => {
  render(
    <ScreeningGuide state={success('NOT_AVAILABLE', NOT_AVAILABLE_REASON)} />,
  )

  expect(within(region()).getByText(NOT_AVAILABLE_REASON)).toBeInTheDocument()
  for (const label of ['よさそう', '要注意', 'きびしい']) {
    expect(within(region()).queryByText(label)).not.toBeInTheDocument()
  }
})

describe('どの場合も、研修用の参考であることと、決めるのは担当者であることの2文を出す（spec FR-003）', () => {
  test.each(allStates)('%s', (_name, state) => {
    render(<ScreeningGuide state={state} />)

    expect(within(region()).getByText(NOTE_TRAINING)).toBeInTheDocument()
    expect(within(region()).getByText(NOTE_DECISION)).toBeInTheDocument()
  })
})

test('読み込み中は「審査の目安を読み込み中です」を出す', () => {
  render(<ScreeningGuide state={{ kind: 'loading' }} />)

  expect(
    within(region()).getByText('審査の目安を読み込み中です'),
  ).toBeInTheDocument()
})

test('失敗したときは「審査の目安を表示できませんでした」を出す', () => {
  render(<ScreeningGuide state={{ kind: 'failed' }} />)

  expect(
    within(region()).getByText('審査の目安を表示できませんでした'),
  ).toBeInTheDocument()
})

test('段階によって class と style が変わらない（色で分けない。spec FR-009）', () => {
  const shapes = (['GOOD', 'CAUTION', 'DIFFICULT'] as const).map((level) => {
    const { container, unmount } = render(
      <ScreeningGuide state={success(level)} />,
    )
    const shape = Array.from(container.querySelectorAll('*')).map((el) => [
      el.tagName,
      el.getAttribute('class'),
      el.getAttribute('style'),
    ])
    unmount()
    return shape
  })

  expect(shapes[1]).toEqual(shapes[0])
  expect(shapes[2]).toEqual(shapes[0])
})

describe('ボタン・リンクを出さない（目安から状態を変える操作を出さない。spec FR-005）', () => {
  test.each(allStates)('%s', (_name, state) => {
    render(<ScreeningGuide state={state} />)

    expect(screen.queryByRole('button')).not.toBeInTheDocument()
    expect(screen.queryByRole('link')).not.toBeInTheDocument()
  })
})
