import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import App from './App'
import { getDetail, list, register } from './features/application/api'
import type { ApplicationDetail } from './features/application/types'

// 申込管理の一覧は開くと API を呼ぶので、差し替えるのは api.ts だけにする（tasks.md T042）
vi.mock('./features/application/api', () => ({
  list: vi.fn().mockResolvedValue({ kind: 'success', result: { items: [] } }),
  register: vi.fn(),
  getDetail: vi.fn(),
  changeStatus: vi.fn(),
  // 005：一覧は件数も読む。ここでは件数を見ないので、読めない（unexpectedError）として扱う（tasks T007）
  statusCounts: vi.fn(() => Promise.resolve({ kind: 'unexpectedError' })),
  // 006：詳細は目安も読む。ここでは目安を見ないので、読めない（unexpectedError）として扱う
  screeningGuide: vi.fn(() => Promise.resolve({ kind: 'unexpectedError' })),
}))
// 004：申込管理はログインが要る。ここでは、ログインしている状態（getMe が success）で動かす（tasks T024）
vi.mock('./features/auth/api', () => ({
  getMe: vi.fn().mockResolvedValue({
    kind: 'success',
    staff: { loginId: 'test-staff-a', staffName: 'テスト 担当A' },
  }),
  login: vi.fn(),
}))

test('見出し「カード支払シミュレーション」が表示される', () => {
  render(<App />)

  expect(
    screen.getByRole('heading', { name: 'カード支払シミュレーション' }),
  ).toBeInTheDocument()
})

test('タブ「分割払い」「リボ払い」「申込管理」がある', () => {
  render(<App />)

  const tablist = screen.getByRole('tablist')
  expect(
    within(tablist)
      .getAllByRole('tab')
      .map((tab) => tab.textContent),
  ).toEqual(['分割払い', 'リボ払い', '申込管理'])
})

test('「申込管理」を押すと、申込管理の画面がタブの中に表示される', async () => {
  const user = userEvent.setup()
  render(<App />)

  await user.click(screen.getByRole('tab', { name: '申込管理' }))

  expect(screen.getByRole('tab', { name: '申込管理' })).toHaveAttribute(
    'aria-selected',
    'true',
  )
  expect(screen.getByRole('tab', { name: '分割払い' })).toHaveAttribute(
    'aria-selected',
    'false',
  )
  // ApplicationPage は差し替えず、本物が「新規登録」のボタンを出すことを確かめる
  const panel = screen.getByRole('tabpanel', { name: '申込管理' })
  expect(
    await within(panel).findByRole('button', { name: '新規登録' }),
  ).toBeInTheDocument()
  expect(
    screen.queryByRole('combobox', { name: '支払回数' }),
  ).not.toBeInTheDocument()
})

test('最初は「分割払い」を選んでいて、分割払いの入力フォームがタブの中に表示される', () => {
  render(<App />)

  expect(screen.getByRole('tab', { name: '分割払い' })).toHaveAttribute(
    'aria-selected',
    'true',
  )
  expect(screen.getByRole('tab', { name: 'リボ払い' })).toHaveAttribute(
    'aria-selected',
    'false',
  )
  const panel = screen.getByRole('tabpanel')
  expect(
    within(panel).getByRole('combobox', { name: '支払回数' }),
  ).toBeInTheDocument()
  expect(
    within(panel).getByRole('button', { name: '計算する' }),
  ).toBeInTheDocument()
})

test('「リボ払い」を押すと選んでいるタブが入れ替わり、分割払いのフォームは表示されない', async () => {
  const user = userEvent.setup()
  render(<App />)

  await user.click(screen.getByRole('tab', { name: 'リボ払い' }))

  expect(screen.getByRole('tab', { name: 'リボ払い' })).toHaveAttribute(
    'aria-selected',
    'true',
  )
  expect(screen.getByRole('tab', { name: '分割払い' })).toHaveAttribute(
    'aria-selected',
    'false',
  )
  expect(
    screen.queryByRole('combobox', { name: '支払回数' }),
  ).not.toBeInTheDocument()
})

test('「リボ払い」を押すと、リボ払いの入力フォームがタブの中に表示される', async () => {
  const user = userEvent.setup()
  render(<App />)

  await user.click(screen.getByRole('tab', { name: 'リボ払い' }))

  const panel = screen.getByRole('tabpanel', { name: 'リボ払い' })
  expect(
    within(panel).getByRole('textbox', { name: '毎月の支払額（円）' }),
  ).toBeInTheDocument()
})

test('「分割払い」に戻すと、分割払いのフォームがまた表示される', async () => {
  const user = userEvent.setup()
  render(<App />)

  await user.click(screen.getByRole('tab', { name: 'リボ払い' }))
  await user.click(screen.getByRole('tab', { name: '分割払い' }))

  expect(screen.getByRole('combobox', { name: '支払回数' })).toBeInTheDocument()
})

test('選んでいるタブだけに、見た目で区別するための CSS のクラスが付く', async () => {
  const user = userEvent.setup()
  render(<App />)

  expect(screen.getByRole('tab', { name: '分割払い' })).toHaveClass(
    'tab-selected',
  )
  expect(screen.getByRole('tab', { name: 'リボ払い' })).not.toHaveClass(
    'tab-selected',
  )

  await user.click(screen.getByRole('tab', { name: 'リボ払い' }))

  expect(screen.getByRole('tab', { name: 'リボ払い' })).toHaveClass(
    'tab-selected',
  )
  expect(screen.getByRole('tab', { name: '分割払い' })).not.toHaveClass(
    'tab-selected',
  )
})

test('タブと表示中のパネルは aria-controls と aria-labelledby で結び付いている', () => {
  render(<App />)

  const tab = screen.getByRole('tab', { name: '分割払い' })
  const panel = screen.getByRole('tabpanel', { name: '分割払い' })
  expect(tab).toHaveAttribute('aria-controls', panel.id)
})

// FR-023（2026-11-30 のペアレビューの指摘）：選んでいる「申込管理」タブを押すと一覧に戻る。
// 状態とキーワードは保ち、ページだけ1ページ目に戻す（research.md R15-1・R16-1、tasks.md T096・T103）。値はすべて架空のもの
describe('選んでいる「申込管理」タブを押したとき', () => {
  const summary = {
    applicationNumber: 'A00000001',
    nameKanji: 'テスト 太郎',
    status: 'APPLIED' as const,
    appliedAt: '2026-11-25T01:30:00Z',
  }
  const detail: ApplicationDetail = {
    ...summary,
    nameKana: 'テスト　タロウ',
    birthDate: '1990-04-01',
    annualIncome: 450,
    employerName: 'テスト株式会社',
    phoneNumber: '0000000000',
    desiredCreditLimit: 50,
    otherMonthlyRepayment: 0,
    yearsOfService: 3,
    updatedAt: '2026-11-25T01:30:00Z',
    version: 0,
    history: [],
  }

  beforeEach(() => {
    // 頼まれたページの、2ページある一覧を返す
    vi.mocked(list).mockImplementation((_status, options) =>
      Promise.resolve({
        kind: 'success',
        result: {
          items: [summary],
          page: options?.page ?? 1,
          totalPages: 2,
          totalItems: 21,
        },
      }),
    )
    vi.mocked(getDetail).mockResolvedValue({ kind: 'success', result: detail })
    vi.mocked(register).mockResolvedValue({
      kind: 'success',
      result: { ...detail, applicationNumber: 'A00000002' },
    })
  })

  afterEach(() => {
    // ほかのテストのために、一覧を空で返す形に戻す
    vi.mocked(list).mockReset()
    vi.mocked(list).mockResolvedValue({
      kind: 'success',
      result: { items: [] },
    })
    vi.mocked(getDetail).mockReset()
    vi.mocked(register).mockReset()
    vi.restoreAllMocks()
  })

  type User = ReturnType<typeof userEvent.setup>

  async function openApplicationTab(user: User) {
    await user.click(screen.getByRole('tab', { name: '申込管理' }))
    await screen.findByRole('table')
  }

  async function filterBy(user: User, statusLabel: string, keyword?: string) {
    await user.selectOptions(
      screen.getByRole('combobox', { name: '状態' }),
      statusLabel,
    )
    if (keyword !== undefined) {
      await user.type(
        screen.getByRole('textbox', { name: 'キーワード' }),
        keyword,
      )
      await user.click(screen.getByRole('button', { name: '検索' }))
    }
    await screen.findByRole('table')
  }

  async function openDetail(user: User) {
    await user.click(screen.getByRole('button', { name: 'A00000001' }))
    await screen.findByRole('heading', { name: '申込番号 A00000001' })
  }

  async function registerOne(user: User) {
    await user.click(screen.getByRole('button', { name: '新規登録' }))
    await user.click(screen.getByRole('button', { name: '登録する' }))
    await screen.findByRole('status')
  }

  function expectFilterShown(statusLabel: string, keyword: string) {
    expect(screen.getByRole('combobox', { name: '状態' })).toHaveDisplayValue(
      statusLabel,
    )
    expect(screen.getByRole('textbox', { name: 'キーワード' })).toHaveValue(
      keyword,
    )
  }

  // T096

  test('詳細を出しているときに押すと一覧に戻り、タブは選んだまま、フォーカスはタブにある', async () => {
    const user = userEvent.setup()
    render(<App />)
    await openApplicationTab(user)
    await openDetail(user)

    const tab = screen.getByRole('tab', { name: '申込管理' })
    await user.click(tab)

    expect(
      await screen.findByRole('combobox', { name: '状態' }),
    ).toBeInTheDocument()
    expect(
      screen.queryByRole('heading', { name: '申込番号 A00000001' }),
    ).not.toBeInTheDocument()
    expect(tab).toHaveAttribute('aria-selected', 'true')
    expect(tab).toHaveFocus()
  })

  test('登録フォームに入力の途中でも、確認せずにすぐ一覧に戻り、入力は消える', async () => {
    const user = userEvent.setup()
    const confirmSpy = vi.spyOn(window, 'confirm')
    render(<App />)
    await openApplicationTab(user)
    await user.click(screen.getByRole('button', { name: '新規登録' }))
    await user.type(screen.getByLabelText('氏名（漢字）'), 'テスト 太郎')

    await user.click(screen.getByRole('tab', { name: '申込管理' }))

    // 押した直後に、登録フォームを一度も描かない（research.md R16-1）
    expect(
      screen.queryByRole('button', { name: '登録する' }),
    ).not.toBeInTheDocument()
    expect(confirmSpy).not.toHaveBeenCalled()
    await screen.findByRole('table')
    await user.click(screen.getByRole('button', { name: '新規登録' }))
    expect(screen.getByLabelText('氏名（漢字）')).toHaveValue('')
  })

  test('状態とキーワードは保ち、ページだけ1ページ目に戻して、一覧を読み直す', async () => {
    const user = userEvent.setup()
    render(<App />)
    await openApplicationTab(user)
    await filterBy(user, '審査中', 'タロウ')
    await user.click(screen.getByRole('button', { name: '次へ' }))
    await screen.findByText('2 / 2 ページ')
    await openDetail(user)
    const callsBeforeTab = vi.mocked(list).mock.calls.length

    await user.click(screen.getByRole('tab', { name: '申込管理' }))

    expect(await screen.findByText('1 / 2 ページ')).toBeInTheDocument()
    expect(vi.mocked(list).mock.calls.length).toBe(callsBeforeTab + 1)
    expect(list).toHaveBeenLastCalledWith('UNDER_REVIEW', {
      keyword: 'タロウ',
      page: 1,
    })

    // 覚えている条件のページも1に戻っている
    await openDetail(user)
    await user.click(screen.getByRole('button', { name: '一覧に戻る' }))
    await screen.findByRole('table')
    expect(list).toHaveBeenLastCalledWith('UNDER_REVIEW', {
      keyword: 'タロウ',
      page: 1,
    })
  })

  test('一覧を出しているときに押しても、1ページ目を読み直し、検索していない入力は最後に検索したキーワードに戻る', async () => {
    const user = userEvent.setup()
    render(<App />)
    await openApplicationTab(user)
    await filterBy(user, '審査中', 'タロウ')
    await user.click(screen.getByRole('button', { name: '次へ' }))
    await screen.findByText('2 / 2 ページ')
    await user.type(screen.getByRole('textbox', { name: 'キーワード' }), 'X')
    const callsBeforeTab = vi.mocked(list).mock.calls.length

    await user.click(screen.getByRole('tab', { name: '申込管理' }))

    expect(await screen.findByText('1 / 2 ページ')).toBeInTheDocument()
    expect(vi.mocked(list).mock.calls.length).toBe(callsBeforeTab + 1)
    expect(list).toHaveBeenLastCalledWith('UNDER_REVIEW', {
      keyword: 'タロウ',
      page: 1,
    })
    expect(screen.getByRole('textbox', { name: 'キーワード' })).toHaveValue(
      'タロウ',
    )
  })

  test('別のタブに切り替えてから戻ると、最初の一覧になる（今までと同じ）', async () => {
    const user = userEvent.setup()
    render(<App />)
    await openApplicationTab(user)
    await filterBy(user, '審査中')

    await user.click(screen.getByRole('tab', { name: '分割払い' }))
    await openApplicationTab(user)

    expectFilterShown('すべて', '')
    expect(list).toHaveBeenLastCalledWith('', { keyword: '', page: 1 })
  })

  // 005 US2（spec のエッジケース、tasks T018）
  test('「担当分のみ」を選んでから別のタブに切り替えて戻ると、「すべての担当」の最初の一覧になる', async () => {
    const user = userEvent.setup()
    render(<App />)
    await openApplicationTab(user)
    await user.selectOptions(
      screen.getByRole('combobox', { name: '担当' }),
      '担当分のみ',
    )
    await screen.findByRole('table')

    await user.click(screen.getByRole('tab', { name: '分割払い' }))
    await openApplicationTab(user)

    expect(screen.getByRole('combobox', { name: '担当' })).toHaveDisplayValue(
      'すべての担当',
    )
    expect(list).toHaveBeenLastCalledWith('', { keyword: '', page: 1 })
  })

  test('選んでいる「分割払い」のタブをもう一度押しても、入力は残る', async () => {
    const user = userEvent.setup()
    render(<App />)
    await user.type(
      screen.getByRole('textbox', { name: '利用金額（円）' }),
      '100000',
    )

    await user.click(screen.getByRole('tab', { name: '分割払い' }))

    // 入力は残る。利用金額の欄は、欄から離れたときに桁区切りの形に整える（InstallmentForm の onBlur）
    expect(screen.getByRole('textbox', { name: '利用金額（円）' })).toHaveValue(
      '100,000',
    )
  })

  test('登録の直後の画面で押すと、一覧に戻り、状態を保って読み直す', async () => {
    const user = userEvent.setup()
    render(<App />)
    await openApplicationTab(user)
    await filterBy(user, '審査中')
    await registerOne(user)

    await user.click(screen.getByRole('tab', { name: '申込管理' }))

    await screen.findByRole('table')
    expect(screen.queryByText('申込を登録しました')).not.toBeInTheDocument()
    expect(list).toHaveBeenLastCalledWith('UNDER_REVIEW', {
      keyword: '',
      page: 1,
    })
  })

  // T103：保っている条件が欄に出ていること

  test('登録の直後から戻り、登録した申込が条件に合わず出ないときも、条件が欄に出ている', async () => {
    const user = userEvent.setup()
    render(<App />)
    await openApplicationTab(user)
    await filterBy(user, '承認', 'タロウ')
    await registerOne(user)

    await user.click(screen.getByRole('tab', { name: '申込管理' }))

    await screen.findByRole('table')
    expect(
      screen.queryByRole('button', { name: 'A00000002' }),
    ).not.toBeInTheDocument()
    expectFilterShown('承認', 'タロウ')
  })

  test('詳細・登録フォームから戻ったときも、条件が欄に出ている', async () => {
    const user = userEvent.setup()
    render(<App />)
    await openApplicationTab(user)
    await filterBy(user, '承認', 'タロウ')

    await openDetail(user)
    await user.click(screen.getByRole('tab', { name: '申込管理' }))
    await screen.findByRole('table')
    expectFilterShown('承認', 'タロウ')

    await user.click(screen.getByRole('button', { name: '新規登録' }))
    await user.click(screen.getByRole('tab', { name: '申込管理' }))
    await screen.findByRole('table')
    expectFilterShown('承認', 'タロウ')
  })

  test('2ページ目から戻ると、1ページ目に戻ったことが画面で分かる', async () => {
    const user = userEvent.setup()
    render(<App />)
    await openApplicationTab(user)
    await filterBy(user, '承認', 'タロウ')
    await user.click(screen.getByRole('button', { name: '次へ' }))
    await screen.findByText('2 / 2 ページ')
    await openDetail(user)

    await user.click(screen.getByRole('tab', { name: '申込管理' }))

    expect(await screen.findByText('1 / 2 ページ')).toBeInTheDocument()
    expectFilterShown('承認', 'タロウ')
  })
})
