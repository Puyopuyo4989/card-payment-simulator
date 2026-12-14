import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test, vi } from 'vitest'
import ApplicationList from './ApplicationList'
import { list, statusCounts } from './api'
import type {
  ApiOutcome,
  ApplicationList as ListResult,
  StatusCount,
} from './types'

// 005 US2：「担当」の選ぶ欄（spec FR-007・FR-009・FR-011・US2-3・US2-6・US2-8、tasks T017）。値はすべて架空のもの
vi.mock('./api', () => ({ list: vi.fn(), statusCounts: vi.fn() }))

const listMock = vi.mocked(list)
const countsMock = vi.mocked(statusCounts)

const items: ListResult['items'] = [
  {
    applicationNumber: 'A00000001',
    nameKanji: 'テスト 太郎',
    status: 'APPLIED',
    appliedAt: '2026-12-11T01:30:00Z',
  },
]

const counts: ApiOutcome<StatusCount[], never> = {
  kind: 'success',
  result: [
    { status: 'APPLIED', count: 3 },
    { status: 'UNDER_REVIEW', count: 5 },
    { status: 'APPROVED', count: 2 },
    { status: 'REJECTED', count: 1 },
  ],
}

beforeEach(() => {
  listMock.mockReset()
  listMock.mockResolvedValue({
    kind: 'success',
    result: { items, page: 1, totalPages: 1, totalItems: 1 },
  })
  countsMock.mockReset()
  countsMock.mockResolvedValue(counts)
})

function staffFilter() {
  return screen.getByRole('combobox', { name: '担当' })
}

test('「担当」の選ぶ欄があり、選択肢は「すべての担当」「担当分のみ」で、最初は「すべての担当」', async () => {
  render(<ApplicationList onSelect={vi.fn()} />)
  await screen.findByRole('table')

  expect(
    within(staffFilter())
      .getAllByRole('option')
      .map((option) => option.textContent),
  ).toEqual(['すべての担当', '担当分のみ'])
  expect(staffFilter()).toHaveDisplayValue('すべての担当')
})

test('「担当分のみ」を選ぶと、状態とキーワードを保ったまま1ページ目を mine: true で読み、条件を知らせる', async () => {
  const user = userEvent.setup()
  const onQueryChange = vi.fn()
  render(
    <ApplicationList
      onSelect={vi.fn()}
      initialQuery={{
        status: 'UNDER_REVIEW',
        keyword: 'タロウ',
        page: 2,
        mine: false,
      }}
      onQueryChange={onQueryChange}
    />,
  )
  await screen.findByRole('table')

  await user.selectOptions(staffFilter(), '担当分のみ')

  await waitFor(() =>
    expect(listMock).toHaveBeenLastCalledWith('UNDER_REVIEW', {
      keyword: 'タロウ',
      page: 1,
      mine: true,
    }),
  )
  expect(onQueryChange).toHaveBeenLastCalledWith({
    status: 'UNDER_REVIEW',
    keyword: 'タロウ',
    page: 1,
    mine: true,
  })
  expect(staffFilter()).toHaveDisplayValue('担当分のみ')
})

test('「すべての担当」に戻すと、mine を付けずに今までと同じ形で読む', async () => {
  const user = userEvent.setup()
  const onQueryChange = vi.fn()
  render(
    <ApplicationList
      onSelect={vi.fn()}
      initialQuery={{ status: '', keyword: '', page: 1, mine: true }}
      onQueryChange={onQueryChange}
    />,
  )
  await screen.findByRole('table')

  await user.selectOptions(staffFilter(), 'すべての担当')

  // 「すべての担当」のときは、今の一覧と同じ呼び方（mine を付けない。005 spec FR-013・SC-005）
  await waitFor(() =>
    expect(listMock).toHaveBeenLastCalledWith('', { keyword: '', page: 1 }),
  )
  expect(onQueryChange).toHaveBeenLastCalledWith({
    status: '',
    keyword: '',
    page: 1,
    mine: false,
  })
})

test('「担当分のみ」で0件なら、今と同じ「該当する申込はありません」を出す', async () => {
  const user = userEvent.setup()
  render(<ApplicationList onSelect={vi.fn()} />)
  await screen.findByRole('table')
  listMock.mockResolvedValue({
    kind: 'success',
    result: { items: [], page: 1, totalPages: 0, totalItems: 0 },
  })

  await user.selectOptions(staffFilter(), '担当分のみ')

  expect(
    await screen.findByText('該当する申込はありません'),
  ).toBeInTheDocument()
})

test('「状態」の欄から Tab キーで「担当」の欄に移れ、名前と今の値が取れる', async () => {
  const user = userEvent.setup()
  render(<ApplicationList onSelect={vi.fn()} />)
  await screen.findByRole('table')

  screen.getByRole('combobox', { name: '状態' }).focus()
  await user.tab()

  expect(staffFilter()).toHaveFocus()
  expect(staffFilter()).toHaveAccessibleName('担当')
  expect(staffFilter()).toHaveDisplayValue('すべての担当')
})

test('「担当分のみ」を選んでも件数はすべての申込の数のままで、件数の API に条件を渡さない', async () => {
  const user = userEvent.setup()
  render(<ApplicationList onSelect={vi.fn()} />)
  await screen.findByRole('table')

  await user.selectOptions(staffFilter(), '担当分のみ')

  await waitFor(() => expect(countsMock).toHaveBeenCalledTimes(2))
  for (const call of countsMock.mock.calls) {
    expect(call).toEqual([])
  }
  const countList = screen.getByRole('list', { name: 'すべての申込の状態' })
  expect(
    within(countList)
      .getAllByRole('listitem')
      .map((item) => item.textContent),
  ).toEqual(['申込 3件', '審査中 5件', '承認 2件', '否決 1件'])
})
