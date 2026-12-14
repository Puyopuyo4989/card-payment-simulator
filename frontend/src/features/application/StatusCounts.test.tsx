import { render, screen, within } from '@testing-library/react'
import { expect, test } from 'vitest'
import StatusCounts from './StatusCounts'
import type { StatusCount } from './types'

// 005 spec FR-001〜FR-006、tasks T005。値はすべて架空のもの
const counts: StatusCount[] = [
  { status: 'APPLIED', count: 3 },
  { status: 'UNDER_REVIEW', count: 5 },
  { status: 'APPROVED', count: 2 },
  { status: 'REJECTED', count: 1 },
]

function items() {
  const list = screen.getByRole('list', { name: 'すべての申込の状態' })
  return within(list)
    .getAllByRole('listitem')
    .map((item) => item.textContent)
}

test('見出し「すべての申込の状態」があり、件数のリストにその名前が付いている', () => {
  render(<StatusCounts state={{ kind: 'success', counts }} />)

  expect(
    screen.getByRole('heading', { name: 'すべての申込の状態' }),
  ).toBeInTheDocument()
  expect(
    screen.getByRole('list', { name: 'すべての申込の状態' }),
  ).toBeInTheDocument()
})

test('4つの状態を、状態の名前と件数を1つの項目にして、申込から否決の順で並べる', () => {
  render(<StatusCounts state={{ kind: 'success', counts }} />)

  expect(items()).toEqual(['申込 3件', '審査中 5件', '承認 2件', '否決 1件'])
})

test('各項目の中身は「審査中 5件」の1つの文字のまとまりで、読み上げで区切られない（tasks T029）', () => {
  render(<StatusCounts state={{ kind: 'success', counts }} />)

  const list = screen.getByRole('list', { name: 'すべての申込の状態' })
  for (const item of within(list).getAllByRole('listitem')) {
    // 子が文字のまとまり1つだけなら、アクセシビリティのツリーでも1つの文字として扱われる
    expect(item.childNodes).toHaveLength(1)
    expect(item.firstChild?.nodeType).toBe(Node.TEXT_NODE)
  }
})

test('0件の状態も出す', () => {
  render(
    <StatusCounts
      state={{
        kind: 'success',
        counts: counts.map((c) =>
          c.status === 'REJECTED' ? { ...c, count: 0 } : c,
        ),
      }}
    />,
  )

  expect(items()).toContain('否決 0件')
})

test('件数は3桁ごとに区切る', () => {
  render(
    <StatusCounts
      state={{
        kind: 'success',
        counts: counts.map((c) =>
          c.status === 'APPLIED' ? { ...c, count: 1234 } : c,
        ),
      }}
    />,
  )

  expect(items()).toContain('申込 1,234件')
})

test('読み込み中は「件数を読み込んでいます」を出す', () => {
  render(<StatusCounts state={{ kind: 'loading' }} />)

  expect(screen.getByText('件数を読み込んでいます')).toBeInTheDocument()
  expect(screen.queryByRole('listitem')).not.toBeInTheDocument()
})

test('読み込みに失敗したときは「件数を表示できませんでした」を出す', () => {
  render(<StatusCounts state={{ kind: 'failed' }} />)

  expect(screen.getByText('件数を表示できませんでした')).toBeInTheDocument()
  expect(screen.queryByRole('listitem')).not.toBeInTheDocument()
})

test('読み込みに失敗したことは、aria-live="polite" で読み上げソフトに伝える（一覧の表示を妨げない、控えめな知らせ）', () => {
  render(<StatusCounts state={{ kind: 'failed' }} />)

  expect(screen.getByText('件数を表示できませんでした')).toHaveAttribute(
    'aria-live',
    'polite',
  )
})

test('押せる部品やフォーカスが止まる要素を持たない（Tab キーで止まらない）', () => {
  const { container } = render(
    <StatusCounts state={{ kind: 'success', counts }} />,
  )

  expect(screen.queryByRole('button')).not.toBeInTheDocument()
  expect(screen.queryByRole('link')).not.toBeInTheDocument()
  expect(container.querySelector('[tabindex]')).toBeNull()
})
