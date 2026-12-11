// 一覧の条件を受け取る・知らせる・最後のページに直す（FR-024、research.md R16-2・R16-3、tasks.md T093）。値はすべて架空のもの
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test, vi } from 'vitest'
import ApplicationList from './ApplicationList'
import { list } from './api'
import type { ApiOutcome, ApplicationList as ListResult } from './types'

// 005：一覧は件数も読む。ここでは件数を見ないので、読めない（unexpectedError）として一覧だけを確かめる（tasks T007）
vi.mock('./api', () => ({
  list: vi.fn(),
  statusCounts: vi.fn(() => Promise.resolve({ kind: 'unexpectedError' })),
}))

const listMock = vi.mocked(list)

const item: ListResult['items'][number] = {
  applicationNumber: 'A00000001',
  nameKanji: 'テスト 太郎',
  status: 'APPLIED',
  appliedAt: '2026-11-25T01:30:00Z',
}

function page(
  current: number,
  totalPages: number,
  items: ListResult['items'] = [item],
): ApiOutcome<ListResult, 'status'> {
  return {
    kind: 'success',
    result: { items, page: current, totalPages, totalItems: totalPages * 20 },
  }
}

beforeEach(() => {
  listMock.mockReset()
  listMock.mockResolvedValue(page(1, 2))
})

test('最初の条件を受け取ると、その条件で読み、欄にも出す', async () => {
  listMock.mockResolvedValue(page(2, 2))
  render(
    <ApplicationList
      onSelect={vi.fn()}
      initialQuery={{ status: 'APPLIED', keyword: 'タロウ', page: 2 }}
    />,
  )

  await screen.findByRole('table')
  expect(listMock).toHaveBeenCalledTimes(1)
  expect(listMock).toHaveBeenCalledWith('APPLIED', {
    keyword: 'タロウ',
    page: 2,
  })
  expect(screen.getByRole('combobox', { name: '状態' })).toHaveDisplayValue(
    '申込',
  )
  expect(screen.getByRole('textbox', { name: 'キーワード' })).toHaveValue(
    'タロウ',
  )
})

test('状態・検索・ページを変えるたびに、新しい条件を知らせる', async () => {
  const user = userEvent.setup()
  const onQueryChange = vi.fn()
  render(<ApplicationList onSelect={vi.fn()} onQueryChange={onQueryChange} />)
  await screen.findByRole('table')

  await user.selectOptions(
    screen.getByRole('combobox', { name: '状態' }),
    '審査中',
  )
  expect(onQueryChange).toHaveBeenLastCalledWith({
    status: 'UNDER_REVIEW',
    keyword: '',
    page: 1,
  })

  const callsBeforeTyping = onQueryChange.mock.calls.length
  await user.type(screen.getByRole('textbox', { name: 'キーワード' }), 'タロウ')
  // 入力しただけ（検索を押す前）では知らせない
  expect(onQueryChange).toHaveBeenCalledTimes(callsBeforeTyping)

  await user.click(screen.getByRole('button', { name: '検索' }))
  expect(onQueryChange).toHaveBeenLastCalledWith({
    status: 'UNDER_REVIEW',
    keyword: 'タロウ',
    page: 1,
  })

  await screen.findByRole('table')
  await user.click(screen.getByRole('button', { name: '次へ' }))
  expect(onQueryChange).toHaveBeenLastCalledWith({
    status: 'UNDER_REVIEW',
    keyword: 'タロウ',
    page: 2,
  })
})

test('保っていたページが最後のページを超えたら、最後のページを読み直す（そのあいだ「該当なし」を出さない）', async () => {
  const onQueryChange = vi.fn()
  let resolveRetry: (
    outcome: ApiOutcome<ListResult, 'status'>,
  ) => void = () => {}
  listMock.mockResolvedValueOnce(page(2, 1, []))
  listMock.mockReturnValueOnce(
    new Promise((resolve) => {
      resolveRetry = resolve
    }),
  )
  render(
    <ApplicationList
      onSelect={vi.fn()}
      initialQuery={{ status: '', keyword: '', page: 2 }}
      onQueryChange={onQueryChange}
    />,
  )

  await vi.waitFor(() => expect(listMock).toHaveBeenCalledTimes(2))
  expect(listMock).toHaveBeenLastCalledWith('', { keyword: '', page: 1 })
  expect(screen.queryByText('該当する申込はありません')).not.toBeInTheDocument()
  expect(onQueryChange).toHaveBeenLastCalledWith({
    status: '',
    keyword: '',
    page: 1,
  })

  resolveRetry(page(1, 1))

  expect(
    await screen.findByRole('button', { name: 'A00000001' }),
  ).toBeInTheDocument()
  expect(screen.queryByText('該当する申込はありません')).not.toBeInTheDocument()
})

test('該当が0件になったら、1ページ目を読み直して「該当なし」を出し、それ以上は読まない', async () => {
  listMock.mockResolvedValueOnce(page(2, 0, []))
  listMock.mockResolvedValueOnce(page(1, 0, []))
  render(
    <ApplicationList
      onSelect={vi.fn()}
      initialQuery={{ status: 'APPROVED', keyword: '', page: 2 }}
    />,
  )

  expect(
    await screen.findByText('該当する申込はありません'),
  ).toBeInTheDocument()
  expect(listMock).toHaveBeenCalledTimes(2)
  expect(listMock).toHaveBeenLastCalledWith('APPROVED', {
    keyword: '',
    page: 1,
  })
})

test('ページの数がない応答（Should を外したとき）では、読み直さない', async () => {
  listMock.mockResolvedValue({ kind: 'success', result: { items: [] } })
  render(
    <ApplicationList
      onSelect={vi.fn()}
      initialQuery={{ status: '', keyword: '', page: 2 }}
    />,
  )

  expect(
    await screen.findByText('該当する申込はありません'),
  ).toBeInTheDocument()
  expect(listMock).toHaveBeenCalledTimes(1)
})

test('読み込みの途中で親が知らせ先を変えたら、最後のページに直したことは新しい知らせ先に知らせる', async () => {
  // 親がその場で作る関数を渡しても、古い関数を呼ばない（003 tasks.md Minor 10。ESLint の react-hooks/exhaustive-deps）
  let resolveFirst: (
    outcome: ApiOutcome<ListResult, 'status'>,
  ) => void = () => {}
  listMock.mockReturnValueOnce(
    new Promise((resolve) => {
      resolveFirst = resolve
    }),
  )
  listMock.mockResolvedValueOnce(page(1, 1))
  const first = vi.fn()
  const second = vi.fn()
  const query = { status: '' as const, keyword: '', page: 2 }
  const { rerender } = render(
    <ApplicationList
      onSelect={vi.fn()}
      initialQuery={query}
      onQueryChange={first}
    />,
  )
  rerender(
    <ApplicationList
      onSelect={vi.fn()}
      initialQuery={query}
      onQueryChange={second}
    />,
  )

  resolveFirst(page(2, 1, []))

  await vi.waitFor(() => expect(listMock).toHaveBeenCalledTimes(2))
  expect(second).toHaveBeenCalledWith({ status: '', keyword: '', page: 1 })
  expect(first).not.toHaveBeenCalled()
})

test('親が描き直されて知らせ先が変わっても、一覧を読み直さない', async () => {
  const { rerender } = render(
    <ApplicationList onSelect={vi.fn()} onQueryChange={vi.fn()} />,
  )
  await screen.findByRole('table')

  for (let i = 0; i < 3; i++) {
    rerender(<ApplicationList onSelect={vi.fn()} onQueryChange={vi.fn()} />)
  }
  // 読み直しが始まるなら、ここで始まっている。
  // この待ちは念のため。待たなくても、読み直しが起きる作りならこのテストは落ちる（2026-12-09 に確かめた）
  await new Promise((resolve) => setTimeout(resolve, 50))

  expect(listMock).toHaveBeenCalledTimes(1)
})

test('「次へ」で読んだページが、件数が減って最後のページを超えていたら、最後のページを読み直す', async () => {
  const user = userEvent.setup()
  listMock.mockResolvedValueOnce(page(1, 2))
  listMock.mockResolvedValueOnce(page(2, 1, []))
  listMock.mockResolvedValueOnce(page(1, 1))
  render(<ApplicationList onSelect={vi.fn()} />)
  await screen.findByRole('table')

  await user.click(screen.getByRole('button', { name: '次へ' }))

  await vi.waitFor(() => expect(listMock).toHaveBeenCalledTimes(3))
  expect(listMock).toHaveBeenLastCalledWith('', { keyword: '', page: 1 })
  expect(
    await screen.findByRole('button', { name: 'A00000001' }),
  ).toBeInTheDocument()
  expect(screen.queryByText('該当する申込はありません')).not.toBeInTheDocument()
})
