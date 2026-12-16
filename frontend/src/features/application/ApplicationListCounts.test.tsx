import { act, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test, vi } from 'vitest'
import ApplicationList from './ApplicationList'
import { list, statusCounts } from './api'
import { SessionExpiredContext } from './sessionExpired'
import type {
  ApiOutcome,
  ApplicationList as ListResult,
  StatusCount,
} from './types'

// 005 US1：一覧の上の、状態ごとの件数（spec FR-001・FR-002・FR-006、tasks T006）。値はすべて架空のもの
vi.mock('./api', () => ({ list: vi.fn(), statusCounts: vi.fn() }))

const listMock = vi.mocked(list)
const countsMock = vi.mocked(statusCounts)

const items: ListResult['items'] = Array.from({ length: 20 }, (_, i) => ({
  applicationNumber: `A${String(25 - i).padStart(8, '0')}`,
  nameKanji: 'テスト 太郎',
  status: 'APPLIED',
  appliedAt: '2026-12-11T01:30:00Z',
}))

function listSuccess(
  result: ListResult['items'],
): ApiOutcome<ListResult, never> {
  return {
    kind: 'success',
    result: { items: result, page: 1, totalPages: 2, totalItems: 25 },
  }
}

function counts(
  applied: number,
  underReview: number,
  approved: number,
  rejected: number,
): ApiOutcome<StatusCount[], never> {
  return {
    kind: 'success',
    result: [
      { status: 'APPLIED', count: applied },
      { status: 'UNDER_REVIEW', count: underReview },
      { status: 'APPROVED', count: approved },
      { status: 'REJECTED', count: rejected },
    ],
  }
}

function countItems() {
  const countList = screen.getByRole('list', { name: 'すべての申込の状態' })
  return within(countList)
    .getAllByRole('listitem')
    .map((item) => item.textContent)
}

beforeEach(() => {
  listMock.mockReset()
  listMock.mockResolvedValue(listSuccess(items))
  countsMock.mockReset()
  countsMock.mockResolvedValue(counts(3, 5, 2, 1))
})

test('一覧を開くと件数を1回読み、絞り込みの欄の上に出す', async () => {
  render(<ApplicationList onSelect={vi.fn()} />)

  await waitFor(() =>
    expect(countItems()).toEqual([
      '申込 3件',
      '審査中 5件',
      '承認 2件',
      '否決 1件',
    ]),
  )
  expect(countsMock).toHaveBeenCalledTimes(1)
  const countList = screen.getByRole('list', { name: 'すべての申込の状態' })
  const statusFilter = screen.getByLabelText('状態')
  expect(
    countList.compareDocumentPosition(statusFilter) &
      Node.DOCUMENT_POSITION_FOLLOWING,
  ).toBeTruthy()
})

test('状態・キーワード・ページを変えるたびに件数を読み直し、絞り込みの条件は渡さない', async () => {
  const user = userEvent.setup()
  render(<ApplicationList onSelect={vi.fn()} />)
  await screen.findByRole('table')

  countsMock.mockResolvedValue(counts(4, 5, 2, 1))
  await user.selectOptions(screen.getByLabelText('状態'), 'APPLIED')
  await waitFor(() => expect(countItems()).toContain('申込 4件'))
  expect(countsMock).toHaveBeenCalledTimes(2)

  countsMock.mockResolvedValue(counts(5, 5, 2, 1))
  await user.type(screen.getByLabelText('キーワード'), 'タロウ')
  await user.click(screen.getByRole('button', { name: '検索' }))
  await waitFor(() => expect(countItems()).toContain('申込 5件'))
  expect(countsMock).toHaveBeenCalledTimes(3)

  countsMock.mockResolvedValue(counts(6, 5, 2, 1))
  await user.click(await screen.findByRole('button', { name: '次へ' }))
  await waitFor(() => expect(countItems()).toContain('申込 6件'))
  expect(countsMock).toHaveBeenCalledTimes(4)

  // 件数はすべての申込の数（FR-002）。絞り込みの条件を渡さない
  for (const call of countsMock.mock.calls) {
    expect(call).toEqual([])
  }
})

test('件数の読み込みに失敗しても一覧は出し、件数のところに失敗を出す', async () => {
  countsMock.mockResolvedValue({ kind: 'unexpectedError' })
  render(<ApplicationList onSelect={vi.fn()} />)

  expect(await screen.findByRole('table')).toBeInTheDocument()
  expect(
    await screen.findByText('件数を表示できませんでした'),
  ).toBeInTheDocument()
})

test('件数の API が unauthorized なら、期限切れとして知らせる', async () => {
  countsMock.mockResolvedValue({ kind: 'unauthorized' })
  const onSessionExpired = vi.fn()
  render(
    <SessionExpiredContext.Provider value={onSessionExpired}>
      <ApplicationList onSelect={vi.fn()} />
    </SessionExpiredContext.Provider>,
  )

  await waitFor(() => expect(onSessionExpired).toHaveBeenCalled())
})

test('絞り込みを続けて変えたとき、古い件数の応答で新しい件数を上書きしない', async () => {
  const user = userEvent.setup()
  let resolveSlow: (value: ApiOutcome<StatusCount[], never>) => void = () => {}
  countsMock.mockReturnValueOnce(
    new Promise((resolve) => {
      resolveSlow = resolve
    }),
  )
  countsMock.mockResolvedValueOnce(counts(4, 5, 2, 1))
  render(<ApplicationList onSelect={vi.fn()} />)
  await screen.findByRole('table')

  await user.selectOptions(screen.getByLabelText('状態'), 'APPLIED')
  await waitFor(() => expect(countItems()).toContain('申込 4件'))

  // 古い応答を受け取る処理（then）が終わるまで待ってから確かめる
  await act(async () => {
    resolveSlow(counts(9, 9, 9, 9))
    await Promise.resolve()
  })
  expect(countItems()).toEqual([
    '申込 4件',
    '審査中 5件',
    '承認 2件',
    '否決 1件',
  ])
})

test('申込が0件なら、4つとも0件と、申込がないメッセージの両方を出す', async () => {
  listMock.mockResolvedValue({
    kind: 'success',
    result: { items: [], page: 1, totalPages: 0, totalItems: 0 },
  })
  countsMock.mockResolvedValue(counts(0, 0, 0, 0))
  render(<ApplicationList onSelect={vi.fn()} />)

  expect(
    await screen.findByText('該当する申込はありません'),
  ).toBeInTheDocument()
  await waitFor(() =>
    expect(countItems()).toEqual([
      '申込 0件',
      '審査中 0件',
      '承認 0件',
      '否決 0件',
    ]),
  )
})
