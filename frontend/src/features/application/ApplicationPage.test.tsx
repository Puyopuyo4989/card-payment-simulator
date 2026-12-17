import { act, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { StrictMode } from 'react'
import { beforeEach, expect, test, vi } from 'vitest'
import ApplicationPage from './ApplicationPage'
import { getMe, login, logout } from '../auth/api'
import {
  changeStatus,
  correct,
  getDetail,
  list,
  register,
  statusCounts,
} from './api'
import type { ApiOutcome, ApplicationDetail, StatusCount } from './types'

vi.mock('./api', () => ({
  register: vi.fn(),
  list: vi.fn(),
  getDetail: vi.fn(),
  changeStatus: vi.fn(),
  correct: vi.fn(),
  statusCounts: vi.fn(),
  // 006：詳細は目安も読む。ここでは目安を見ないので、読めない（unexpectedError）として扱う
  screeningGuide: vi.fn(() => Promise.resolve({ kind: 'unexpectedError' })),
}))
// 004：申込管理はログインが要る。今までのテストは、ログインしている状態（getMe が success）で動かす
vi.mock('../auth/api', () => ({
  getMe: vi.fn(),
  login: vi.fn(),
  logout: vi.fn(),
}))

const loggedInStaff = { loginId: 'test-staff-a', staffName: 'テスト 担当A' }

// 値はすべて架空のもの
const registered: ApplicationDetail = {
  applicationNumber: 'A00000001',
  nameKanji: 'テスト 太郎',
  nameKana: 'テスト　タロウ',
  birthDate: '1990-04-01',
  annualIncome: 450,
  employerName: 'テスト株式会社',
  phoneNumber: '0000000000',
  desiredCreditLimit: 50,
  otherMonthlyRepayment: 0,
  yearsOfService: 3,
  status: 'APPLIED',
  appliedAt: '2026-11-25T01:30:00Z',
  updatedAt: '2026-11-25T01:30:00Z',
  version: 0,
  history: [],
}

beforeEach(() => {
  vi.mocked(getMe).mockReset()
  vi.mocked(getMe).mockResolvedValue({ kind: 'success', staff: loggedInStaff })
  vi.mocked(login).mockReset()
  vi.mocked(logout).mockReset()
  vi.mocked(changeStatus).mockReset()
  vi.mocked(correct).mockReset()
  vi.mocked(register).mockReset()
  vi.mocked(list).mockReset()
  vi.mocked(list).mockResolvedValue({
    kind: 'success',
    result: { items: [] },
  })
  vi.mocked(getDetail).mockReset()
  vi.mocked(getDetail).mockResolvedValue({
    kind: 'success',
    result: registered,
  })
  // 005：一覧は件数も読む（tasks T007）。今までのテストでは、4つとも0件を返す
  vi.mocked(statusCounts).mockReset()
  vi.mocked(statusCounts).mockResolvedValue(countsOf(0, 0, 0, 0))
})

/** 状態ごとの件数の API の成功（005 contracts 1） */
function countsOf(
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

// 004 のログイン（spec US1-1・US1-2・US1-7・FR-006、tasks T024）

test('ログインしていなければログインの画面を出し、一覧を読まない', async () => {
  vi.mocked(getMe).mockResolvedValue({ kind: 'unauthorized' })
  render(<ApplicationPage />)

  expect(await screen.findByLabelText('ログインID')).toBeInTheDocument()
  expect(
    screen.queryByRole('button', { name: '新規登録' }),
  ).not.toBeInTheDocument()
  expect(list).not.toHaveBeenCalled()
})

test('ログインに成功すると一覧とログイン中の担当者名を出す', async () => {
  const user = userEvent.setup()
  vi.mocked(getMe).mockResolvedValue({ kind: 'unauthorized' })
  vi.mocked(login).mockResolvedValue({ kind: 'success', staff: loggedInStaff })
  render(<ApplicationPage />)

  await user.type(await screen.findByLabelText('ログインID'), 'test-staff-a')
  await user.type(screen.getByLabelText('パスワード'), 'test-password-0001')
  await user.click(screen.getByRole('button', { name: 'ログイン' }))

  expect(
    await screen.findByRole('button', { name: '新規登録' }),
  ).toBeInTheDocument()
  expect(screen.getByText('ログイン中：テスト 担当A')).toBeInTheDocument()
  expect(screen.queryByLabelText('ログインID')).not.toBeInTheDocument()
  expect(list).toHaveBeenCalled()
})

test('ログインしていればログインの画面を出さずに一覧を出す', async () => {
  render(<ApplicationPage />)

  expect(
    await screen.findByRole('button', { name: '新規登録' }),
  ).toBeInTheDocument()
  expect(screen.getByText('ログイン中：テスト 担当A')).toBeInTheDocument()
  expect(screen.queryByLabelText('ログインID')).not.toBeInTheDocument()
})

// tasks T059：一覧では「新規登録 → ログイン中 → ログアウト」の順に並べる（右寄せは CSS で行い、jsdom では確かめない）
test('一覧では「新規登録」「ログイン中」「ログアウト」の順に並ぶ', async () => {
  render(<ApplicationPage />)

  const registerButton = await screen.findByRole('button', { name: '新規登録' })
  const staffName = screen.getByText('ログイン中：テスト 担当A')
  const logoutButton = screen.getByRole('button', { name: 'ログアウト' })

  expect(
    registerButton.compareDocumentPosition(staffName) &
      Node.DOCUMENT_POSITION_FOLLOWING,
  ).toBeTruthy()
  expect(
    staffName.compareDocumentPosition(logoutButton) &
      Node.DOCUMENT_POSITION_FOLLOWING,
  ).toBeTruthy()
})

// ログインの状態の返事が来る前に画面が消えたら、その返事は捨てる。StrictMode（main.tsx）は、画面を出したあと
// 一度消して出し直すので、1回目の getMe の返事が遅れて届く。それで出し直した画面を上書きしない
test('ログインの状態の返事が来る前に画面を消して出し直すと、消す前の返事で画面を変えない', async () => {
  let resolveFirst: (
    value: Awaited<ReturnType<typeof getMe>>,
  ) => void = () => {}
  vi.mocked(getMe).mockReturnValueOnce(
    new Promise((resolve) => {
      resolveFirst = resolve
    }),
  )
  render(
    <StrictMode>
      <ApplicationPage />
    </StrictMode>,
  )
  expect(
    await screen.findByRole('button', { name: '新規登録' }),
  ).toBeInTheDocument()
  expect(getMe).toHaveBeenCalledTimes(2)

  await act(async () => {
    resolveFirst({ kind: 'unauthorized' })
    await Promise.resolve()
  })

  expect(screen.getByRole('button', { name: '新規登録' })).toBeInTheDocument()
  expect(screen.queryByLabelText('ログインID')).not.toBeInTheDocument()
})

test('ログインの状態を確かめられないときは、もう一度試すよう出す', async () => {
  vi.mocked(getMe).mockResolvedValue({ kind: 'unexpectedError' })
  render(<ApplicationPage />)

  expect(
    await screen.findByText(
      'ログインの状態を確かめられませんでした。画面を開き直してください',
    ),
  ).toBeInTheDocument()
  expect(list).not.toHaveBeenCalled()
})

test('「新規登録」を押すと登録のフォームが出る', async () => {
  const user = userEvent.setup()
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: '新規登録' }))

  expect(screen.getByLabelText('氏名（漢字）')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: '登録する' })).toBeInTheDocument()
})

// 2026-11-30：FR-025 で要件が変わった（登録に成功したら詳細を開く → 「申込を登録しました」と3つのボタンから選ぶ）。
// もとの「登録が成功すると、その申込の詳細が出る」を直した。もとのテストが確かめていた「登録が返した申込番号で詳細を読む」は、
// 下の「「申込詳細を見る」を押すと…」で確かめる（tasks.md T091）
test('登録が成功すると「申込を登録しました」と3つのボタンを出し、詳細は開かない', async () => {
  const user = userEvent.setup()
  vi.mocked(register).mockResolvedValue({
    kind: 'success',
    result: registered,
  })
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: '新規登録' }))
  await user.click(screen.getByRole('button', { name: '登録する' }))

  expect(await screen.findByRole('status')).toHaveTextContent(
    '申込を登録しました',
  )
  for (const name of ['続けて登録する', '申込詳細を見る', '一覧に戻る']) {
    expect(screen.getByRole('button', { name })).toBeInTheDocument()
  }
  expect(
    screen.queryByRole('heading', { name: '申込番号 A00000001' }),
  ).not.toBeInTheDocument()
  expect(
    screen.queryByRole('button', { name: '審査中にする' }),
  ).not.toBeInTheDocument()
  expect(
    screen.queryByRole('button', { name: '登録する' }),
  ).not.toBeInTheDocument()
  expect(getDetail).not.toHaveBeenCalled()
})

test('登録のあと「申込詳細を見る」を押すと、登録が返した申込番号の詳細を出す', async () => {
  const user = userEvent.setup()
  vi.mocked(register).mockResolvedValue({
    kind: 'success',
    result: registered,
  })
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: '新規登録' }))
  await user.click(screen.getByRole('button', { name: '登録する' }))
  await user.click(
    await screen.findByRole('button', { name: '申込詳細を見る' }),
  )

  expect(
    await screen.findByRole('heading', { name: '申込番号 A00000001' }),
  ).toBeInTheDocument()
  // 登録が返した申込番号で、詳細を読み直す（tasks.md T050 の注記）
  expect(getDetail).toHaveBeenCalledWith('A00000001')
})

test('登録のあと「続けて登録する」を押すと、6項目が空の登録フォームを出す', async () => {
  const user = userEvent.setup()
  vi.mocked(register).mockResolvedValue({
    kind: 'success',
    result: registered,
  })
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: '新規登録' }))
  await user.type(screen.getByLabelText('氏名（漢字）'), 'テスト 太郎')
  await user.type(screen.getByLabelText('生年月日'), '1990-04-01')
  await user.type(screen.getByLabelText('勤務先名'), 'テスト株式会社')
  await user.click(screen.getByRole('button', { name: '登録する' }))
  await user.click(
    await screen.findByRole('button', { name: '続けて登録する' }),
  )

  for (const label of [
    '氏名（漢字）',
    '氏名（カナ）',
    '生年月日',
    '年収（万円）',
    '勤務先名',
    '電話番号',
  ]) {
    expect(screen.getByLabelText(label)).toHaveValue('')
  }
  expect(screen.getByRole('button', { name: '登録する' })).toBeEnabled()
  expect(screen.queryByRole('status')).not.toBeInTheDocument()
})

test('登録のあと「一覧に戻る」を押すと、一覧を読み直して出す', async () => {
  const user = userEvent.setup()
  vi.mocked(register).mockResolvedValue({
    kind: 'success',
    result: registered,
  })
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: '新規登録' }))
  expect(list).toHaveBeenCalledTimes(1)
  await user.click(screen.getByRole('button', { name: '登録する' }))
  // 登録の直後の画面の「一覧に戻る」を押す（登録フォームの上・詳細の「一覧に戻る」と取り違えない）
  expect(await screen.findByRole('status')).toHaveTextContent(
    '申込を登録しました',
  )
  const backButtons = screen.getAllByRole('button', { name: '一覧に戻る' })
  expect(backButtons).toHaveLength(1)
  await user.click(backButtons[0])

  expect(
    await screen.findByRole('combobox', { name: '状態' }),
  ).toBeInTheDocument()
  expect(list).toHaveBeenCalledTimes(2)
  expect(getDetail).not.toHaveBeenCalled()
})

const summary = {
  applicationNumber: 'A00000001',
  nameKanji: 'テスト 太郎',
  status: 'APPLIED' as const,
  appliedAt: '2026-11-25T01:30:00Z',
}

test('最初は一覧を出す', async () => {
  vi.mocked(list).mockResolvedValue({
    kind: 'success',
    result: { items: [summary] },
  })
  render(<ApplicationPage />)

  expect(
    await screen.findByRole('button', { name: 'A00000001' }),
  ).toBeInTheDocument()
  expect(screen.getByRole('combobox', { name: '状態' })).toBeInTheDocument()
  expect(list).toHaveBeenCalledTimes(1)
})

test('一覧で選んだ申込の詳細を出し、一覧に戻ると一覧を読み直す', async () => {
  const user = userEvent.setup()
  vi.mocked(list).mockResolvedValue({
    kind: 'success',
    result: { items: [summary] },
  })
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: 'A00000001' }))

  expect(
    await screen.findByRole('heading', { name: '申込番号 A00000001' }),
  ).toBeInTheDocument()
  expect(getDetail).toHaveBeenCalledWith('A00000001')
  expect(
    screen.queryByRole('combobox', { name: '状態' }),
  ).not.toBeInTheDocument()

  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))

  expect(
    await screen.findByRole('combobox', { name: '状態' }),
  ).toBeInTheDocument()
  expect(list).toHaveBeenCalledTimes(2)
})

test('登録のフォームから、登録せずに一覧に戻れる', async () => {
  const user = userEvent.setup()
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: '新規登録' }))
  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))

  expect(
    await screen.findByRole('combobox', { name: '状態' }),
  ).toBeInTheDocument()
  expect(register).not.toHaveBeenCalled()
})

// FR-024（2026-11-30 のペアレビューの指摘）：一覧に戻ったとき、条件を保つ（tasks.md T094・T102）

/** 頼まれたページの、2ページある一覧を返す（申込は架空のもの） */
function listWithTwoPages() {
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
}

async function filterBy(
  user: ReturnType<typeof userEvent.setup>,
  statusLabel: string,
  keyword?: string,
) {
  await screen.findByRole('table')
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

/** 登録の直後の画面まで進める（register は A00000002 を返す） */
async function registerFromList(user: ReturnType<typeof userEvent.setup>) {
  vi.mocked(register).mockResolvedValue({
    kind: 'success',
    result: { ...registered, applicationNumber: 'A00000002' },
  })
  await user.click(screen.getByRole('button', { name: '新規登録' }))
  await user.click(screen.getByRole('button', { name: '登録する' }))
  await screen.findByRole('status')
}

test('詳細から一覧に戻ると、状態・キーワード・ページを保って最新の一覧を読む', async () => {
  const user = userEvent.setup()
  listWithTwoPages()
  render(<ApplicationPage />)

  await filterBy(user, '審査中', 'タロウ')
  await user.click(screen.getByRole('button', { name: '次へ' }))
  expect(await screen.findByText('2 / 2 ページ')).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'A00000001' }))
  await screen.findByRole('heading', { name: '申込番号 A00000001' })
  const callsBeforeBack = vi.mocked(list).mock.calls.length

  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))

  expect(await screen.findByText('2 / 2 ページ')).toBeInTheDocument()
  expect(vi.mocked(list).mock.calls.length).toBe(callsBeforeBack + 1)
  expect(list).toHaveBeenLastCalledWith('UNDER_REVIEW', {
    keyword: 'タロウ',
    page: 2,
  })
})

test('登録フォームの上の「一覧に戻る」でも、状態を保って一覧を読む', async () => {
  const user = userEvent.setup()
  listWithTwoPages()
  render(<ApplicationPage />)

  await filterBy(user, '審査中')
  await user.click(screen.getByRole('button', { name: '新規登録' }))
  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))

  await screen.findByRole('table')
  expect(list).toHaveBeenLastCalledWith('UNDER_REVIEW', {
    keyword: '',
    page: 1,
  })
})

test('登録の直後の画面の「一覧に戻る」でも、状態を保って一覧を読む', async () => {
  const user = userEvent.setup()
  listWithTwoPages()
  render(<ApplicationPage />)

  await filterBy(user, '審査中')
  await registerFromList(user)
  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))

  await screen.findByRole('table')
  expect(list).toHaveBeenLastCalledWith('UNDER_REVIEW', {
    keyword: '',
    page: 1,
  })
})

// T102：保っている条件が欄に出ていること（登録した申込が絞り込みで見えないとき、理由に気づけるように）

function expectFilterShown(statusLabel: string, keyword: string) {
  expect(screen.getByRole('combobox', { name: '状態' })).toHaveDisplayValue(
    statusLabel,
  )
  expect(screen.getByRole('textbox', { name: 'キーワード' })).toHaveValue(
    keyword,
  )
}

test('登録の直後から一覧に戻り、登録した申込が条件に合わず出ないときも、条件が欄に出ている', async () => {
  const user = userEvent.setup()
  listWithTwoPages()
  render(<ApplicationPage />)

  await filterBy(user, '承認', 'タロウ')
  await registerFromList(user)
  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))

  await screen.findByRole('table')
  expect(list).toHaveBeenLastCalledWith('APPROVED', {
    keyword: 'タロウ',
    page: 1,
  })
  expect(
    screen.queryByRole('button', { name: 'A00000002' }),
  ).not.toBeInTheDocument()
  expectFilterShown('承認', 'タロウ')
})

test('登録フォームの上の「一覧に戻る」のあと、条件が欄に出ている', async () => {
  const user = userEvent.setup()
  listWithTwoPages()
  render(<ApplicationPage />)

  await filterBy(user, '承認', 'タロウ')
  await user.click(screen.getByRole('button', { name: '新規登録' }))
  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))

  await screen.findByRole('table')
  expectFilterShown('承認', 'タロウ')
})

test('詳細から一覧に戻ったあと、条件が欄に出ている', async () => {
  const user = userEvent.setup()
  listWithTwoPages()
  render(<ApplicationPage />)

  await filterBy(user, '承認', 'タロウ')
  await user.click(screen.getByRole('button', { name: 'A00000001' }))
  await screen.findByRole('heading', { name: '申込番号 A00000001' })
  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))

  await screen.findByRole('table')
  expectFilterShown('承認', 'タロウ')
})

test('検索せずに入力しただけのキーワードは保たず、最後に検索したキーワードを欄に出す', async () => {
  const user = userEvent.setup()
  listWithTwoPages()
  render(<ApplicationPage />)

  await filterBy(user, '承認', 'タロウ')
  const keywordBox = screen.getByRole('textbox', { name: 'キーワード' })
  await user.clear(keywordBox)
  await user.type(keywordBox, 'ハナコ')
  await user.click(screen.getByRole('button', { name: 'A00000001' }))
  await screen.findByRole('heading', { name: '申込番号 A00000001' })
  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))

  await screen.findByRole('table')
  expectFilterShown('承認', 'タロウ')
  expect(list).toHaveBeenLastCalledWith('APPROVED', {
    keyword: 'タロウ',
    page: 1,
  })
})

// 004 のログアウトと期限切れ（spec US3-1・US3-4・US3-5・FR-007・FR-009、tasks T045）

const EXPIRED = 'ログインの期限が切れました。もう一度ログインしてください'

async function loginAgain(user: ReturnType<typeof userEvent.setup>) {
  vi.mocked(login).mockResolvedValue({ kind: 'success', staff: loggedInStaff })
  await user.type(await screen.findByLabelText('ログインID'), 'test-staff-a')
  await user.type(screen.getByLabelText('パスワード'), 'test-password-0001')
  await user.click(screen.getByRole('button', { name: 'ログイン' }))
}

test('「ログアウト」を押すとログアウトし、getMe で新しいトークンを受け取ってからログインの画面を出す。期限切れの文は出さない', async () => {
  const user = userEvent.setup()
  vi.mocked(getMe)
    .mockResolvedValueOnce({ kind: 'success', staff: loggedInStaff })
    .mockResolvedValueOnce({ kind: 'unauthorized' })
  vi.mocked(logout).mockResolvedValue({ kind: 'success' })
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: 'ログアウト' }))

  expect(await screen.findByLabelText('ログインID')).toBeInTheDocument()
  expect(logout).toHaveBeenCalledTimes(1)
  // ログアウトの応答は XSRF-TOKEN を消すだけなので、ログアウトのあとに getMe を呼ぶ（tasks T048 の注記）
  expect(getMe).toHaveBeenCalledTimes(2)
  expect(vi.mocked(logout).mock.invocationCallOrder[0]).toBeLessThan(
    vi.mocked(getMe).mock.invocationCallOrder[1],
  )
  expect(screen.queryByText(EXPIRED)).not.toBeInTheDocument()
  expect(screen.queryByText(/ログイン中：/)).not.toBeInTheDocument()
})

// spec US3-6・FR-007：ログアウトに失敗したら、ログインしているかを確かめ直した結果に従う
test('ログアウトに失敗し、確かめ直すとログインしたままなら、申込管理の画面と担当者名をそのまま出す', async () => {
  const user = userEvent.setup()
  vi.mocked(logout).mockResolvedValue({ kind: 'unexpectedError' })
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: 'ログアウト' }))

  await vi.waitFor(() => expect(getMe).toHaveBeenCalledTimes(2))
  expect(screen.getByText('ログイン中：テスト 担当A')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: '新規登録' })).toBeInTheDocument()
  expect(screen.queryByLabelText('ログインID')).not.toBeInTheDocument()
})

test('ログアウトに失敗し、確かめ直せなければ、確かめられなかったことを出す', async () => {
  const user = userEvent.setup()
  vi.mocked(getMe)
    .mockResolvedValueOnce({ kind: 'success', staff: loggedInStaff })
    .mockResolvedValueOnce({ kind: 'unexpectedError' })
  vi.mocked(logout).mockResolvedValue({ kind: 'unexpectedError' })
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: 'ログアウト' }))

  expect(
    await screen.findByText(
      'ログインの状態を確かめられませんでした。画面を開き直してください',
    ),
  ).toBeInTheDocument()
  expect(screen.queryByLabelText('ログインID')).not.toBeInTheDocument()
})

// spec FR-021（tasks T061）：ログアウトの失敗を知らせ、送っているあいだはボタンを押せなくする
const LOGOUT_FAILED = 'ログアウトできませんでした。もう一度お試しください'

test('ログアウトに失敗し、確かめ直すとログインしたままなら、ログアウトできなかったことを知らせる', async () => {
  const user = userEvent.setup()
  vi.mocked(logout).mockResolvedValue({ kind: 'unexpectedError' })
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: 'ログアウト' }))

  expect(await screen.findByRole('alert')).toHaveTextContent(LOGOUT_FAILED)
  expect(screen.getByText('ログイン中：テスト 担当A')).toBeInTheDocument()
})

test('ログアウトの失敗の知らせは、もう一度ログアウトを押すと消える', async () => {
  const user = userEvent.setup()
  vi.mocked(logout).mockResolvedValue({ kind: 'unexpectedError' })
  render(<ApplicationPage />)
  await user.click(await screen.findByRole('button', { name: 'ログアウト' }))
  expect(await screen.findByText(LOGOUT_FAILED)).toBeInTheDocument()

  let finishLogout: (outcome: { kind: 'success' }) => void = () => {}
  vi.mocked(logout).mockReturnValue(
    new Promise((resolve) => {
      finishLogout = resolve
    }),
  )
  await user.click(screen.getByRole('button', { name: 'ログアウト' }))

  expect(screen.queryByText(LOGOUT_FAILED)).not.toBeInTheDocument()
  vi.mocked(getMe).mockResolvedValue({ kind: 'unauthorized' })
  finishLogout({ kind: 'success' })
  expect(await screen.findByLabelText('ログインID')).toBeInTheDocument()
})

// PR #62 のコードレビューの Minor 1：期限切れのあとにログインし直したとき、前の失敗の知らせを残さない
test('ログアウトの失敗の知らせのあと期限切れになり、ログインし直すと、知らせは出ない', async () => {
  const user = userEvent.setup()
  vi.mocked(logout).mockResolvedValue({ kind: 'unexpectedError' })
  render(<ApplicationPage />)
  await user.click(await screen.findByRole('button', { name: 'ログアウト' }))
  expect(await screen.findByText(LOGOUT_FAILED)).toBeInTheDocument()

  vi.mocked(list).mockResolvedValue({ kind: 'unauthorized' })
  await user.selectOptions(screen.getByLabelText('状態'), 'APPLIED')
  expect(await screen.findByText(EXPIRED)).toBeInTheDocument()

  vi.mocked(list).mockResolvedValue({ kind: 'success', result: { items: [] } })
  await loginAgain(user)

  expect(
    await screen.findByText('ログイン中：テスト 担当A'),
  ).toBeInTheDocument()
  expect(screen.queryByText(LOGOUT_FAILED)).not.toBeInTheDocument()
})

// PR #62 の2回目のコードレビューの Minor 1：ログアウトの返事を待つあいだに期限切れになり、ログインし直したとき、
// 古い返事で画面の状態を上書きせず、ボタンも押せないまま残さない
test('ログアウトの返事を待つあいだに期限切れになりログインし直すと、ボタンを押せ、古い返事で画面が変わらない', async () => {
  const user = userEvent.setup()
  let finishLogout: (outcome: { kind: 'unexpectedError' }) => void = () => {}
  vi.mocked(logout).mockReturnValue(
    new Promise((resolve) => {
      finishLogout = resolve
    }),
  )
  render(<ApplicationPage />)
  await user.click(await screen.findByRole('button', { name: 'ログアウト' }))

  vi.mocked(list).mockResolvedValue({ kind: 'unauthorized' })
  await user.selectOptions(screen.getByLabelText('状態'), 'APPLIED')
  expect(await screen.findByText(EXPIRED)).toBeInTheDocument()
  vi.mocked(list).mockResolvedValue({ kind: 'success', result: { items: [] } })
  await loginAgain(user)

  expect(
    await screen.findByRole('button', { name: 'ログアウト' }),
  ).toBeEnabled()
  // 古いログアウトの返事のあとの確かめ直しが「ログインしていない」でも、今のログインの画面を変えない
  vi.mocked(getMe).mockResolvedValue({ kind: 'unauthorized' })
  await act(async () => {
    finishLogout({ kind: 'unexpectedError' })
    // 古い返事のあとの処理（確かめ直しと画面の状態の更新）が終わるまで待つ
    await new Promise((resolve) => setTimeout(resolve, 0))
  })
  expect(screen.getByText('ログイン中：テスト 担当A')).toBeInTheDocument()
  expect(screen.queryByLabelText('ログインID')).not.toBeInTheDocument()
  expect(screen.queryByText(LOGOUT_FAILED)).not.toBeInTheDocument()
})

test('ログアウトを送っているあいだはボタンを押せず、2回押しても送るのは1回', async () => {
  const user = userEvent.setup()
  let finishLogout: (outcome: { kind: 'unexpectedError' }) => void = () => {}
  vi.mocked(logout).mockReturnValue(
    new Promise((resolve) => {
      finishLogout = resolve
    }),
  )
  render(<ApplicationPage />)
  const button = await screen.findByRole('button', { name: 'ログアウト' })

  await user.click(button)

  expect(button).toBeDisabled()
  await user.click(button)
  expect(logout).toHaveBeenCalledTimes(1)
  finishLogout({ kind: 'unexpectedError' })
  expect(await screen.findByText(LOGOUT_FAILED)).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'ログアウト' })).toBeEnabled()
})

test('ログアウトに失敗しても、確かめ直すとログインしていなければ、知らせは出さずにログインの画面を出す', async () => {
  const user = userEvent.setup()
  vi.mocked(getMe)
    .mockResolvedValueOnce({ kind: 'success', staff: loggedInStaff })
    .mockResolvedValueOnce({ kind: 'unauthorized' })
  vi.mocked(logout).mockResolvedValue({ kind: 'unexpectedError' })
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: 'ログアウト' }))

  expect(await screen.findByLabelText('ログインID')).toBeInTheDocument()
  expect(screen.queryByText(LOGOUT_FAILED)).not.toBeInTheDocument()
})

test('状態の変更が 409 のあと、詳細の読み直しが unauthorized を返すと、期限切れを知らせてログインの画面を出す', async () => {
  const user = userEvent.setup()
  vi.mocked(list).mockResolvedValue({
    kind: 'success',
    result: { items: [summary] },
  })
  vi.mocked(getDetail)
    .mockResolvedValueOnce({
      kind: 'success',
      result: { ...registered, status: 'UNDER_REVIEW', version: 1 },
    })
    .mockResolvedValueOnce({ kind: 'unauthorized' })
  vi.mocked(changeStatus).mockResolvedValue({
    kind: 'conflict',
    title: 'ほかの担当者が先に状態を変えました',
    detail: '最新の状態を確かめてから、もう一度操作してください',
  })
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: 'A00000001' }))
  await screen.findByRole('heading', { name: '状態の変更' })
  await user.click(screen.getByRole('radio', { name: '承認' }))
  await user.click(screen.getByRole('button', { name: '決定する' }))

  expect(await screen.findByText(EXPIRED)).toBeInTheDocument()
  expect(screen.getByLabelText('ログインID')).toBeInTheDocument()
  expect(getDetail).toHaveBeenCalledTimes(2)
})

test('一覧が unauthorized を返すと、期限切れを知らせてログインの画面を出す', async () => {
  vi.mocked(list).mockResolvedValue({ kind: 'unauthorized' })
  render(<ApplicationPage />)

  expect(await screen.findByText(EXPIRED)).toBeInTheDocument()
  expect(screen.getByLabelText('ログインID')).toBeInTheDocument()
  expect(screen.queryByText(/ログイン中：/)).not.toBeInTheDocument()
})

test('詳細が unauthorized を返すと、期限切れを知らせてログインの画面を出す', async () => {
  const user = userEvent.setup()
  vi.mocked(list).mockResolvedValue({
    kind: 'success',
    result: { items: [summary] },
  })
  vi.mocked(getDetail).mockResolvedValue({ kind: 'unauthorized' })
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: 'A00000001' }))

  expect(await screen.findByText(EXPIRED)).toBeInTheDocument()
  expect(screen.getByLabelText('ログインID')).toBeInTheDocument()
})

test('登録が unauthorized を返すと期限切れを知らせ、ログインし直すと入力を残さずに一覧を出す', async () => {
  const user = userEvent.setup()
  vi.mocked(register).mockResolvedValue({ kind: 'unauthorized' })
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: '新規登録' }))
  await user.type(screen.getByLabelText('氏名（漢字）'), 'テスト 太郎')
  await user.click(screen.getByRole('button', { name: '登録する' }))

  expect(await screen.findByText(EXPIRED)).toBeInTheDocument()

  await loginAgain(user)

  expect(
    await screen.findByRole('combobox', { name: '状態' }),
  ).toBeInTheDocument()
  expect(
    screen.queryByRole('button', { name: '登録する' }),
  ).not.toBeInTheDocument()
  expect(screen.queryByDisplayValue('テスト 太郎')).not.toBeInTheDocument()
  expect(screen.queryByText(EXPIRED)).not.toBeInTheDocument()
})

test('状態の変更が unauthorized を返すと、期限切れを知らせてログインの画面を出す', async () => {
  const user = userEvent.setup()
  vi.mocked(list).mockResolvedValue({
    kind: 'success',
    result: { items: [summary] },
  })
  vi.mocked(getDetail).mockResolvedValue({
    kind: 'success',
    result: { ...registered, status: 'UNDER_REVIEW', version: 1 },
  })
  vi.mocked(changeStatus).mockResolvedValue({ kind: 'unauthorized' })
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: 'A00000001' }))
  await screen.findByRole('heading', { name: '状態の変更' })
  await user.click(screen.getByRole('radio', { name: '承認' }))
  await user.click(screen.getByRole('button', { name: '決定する' }))

  expect(await screen.findByText(EXPIRED)).toBeInTheDocument()
  expect(screen.getByLabelText('ログインID')).toBeInTheDocument()
})

test('差し戻しが unauthorized を返すと期限切れを知らせ、ログインし直すと詳細ではなく一覧を出す', async () => {
  const user = userEvent.setup()
  vi.mocked(list).mockResolvedValue({
    kind: 'success',
    result: { items: [summary] },
  })
  vi.mocked(getDetail).mockResolvedValue({
    kind: 'success',
    result: { ...registered, status: 'APPROVED', version: 2 },
  })
  vi.mocked(correct).mockResolvedValue({ kind: 'unauthorized' })
  render(<ApplicationPage />)

  await user.click(await screen.findByRole('button', { name: 'A00000001' }))
  await screen.findByRole('heading', { name: '状態の変更' })
  await user.type(
    screen.getByLabelText('差し戻しの理由'),
    'テスト用の差し戻し理由',
  )
  await user.click(screen.getByRole('button', { name: '差し戻す' }))
  await user.click(screen.getByRole('button', { name: '差し戻しを確定する' }))

  expect(await screen.findByText(EXPIRED)).toBeInTheDocument()

  await loginAgain(user)

  expect(
    await screen.findByRole('button', { name: 'A00000001' }),
  ).toBeInTheDocument()
  expect(
    screen.queryByRole('heading', { name: '申込番号 A00000001' }),
  ).not.toBeInTheDocument()
})

// 005 US2：「担当分のみ」を、ほかの条件と同じに保つ（spec FR-013・US2-7、research.md R8、tasks T018）

function staffFilter() {
  return screen.getByRole('combobox', { name: '担当' })
}

test('「担当分のみ」で2ページ目から詳細を開き「一覧に戻る」と、mine と2ページ目を保って読み直す', async () => {
  const user = userEvent.setup()
  listWithTwoPages()
  render(<ApplicationPage />)
  await screen.findByRole('table')

  await user.selectOptions(staffFilter(), '担当分のみ')
  await user.click(await screen.findByRole('button', { name: '次へ' }))
  await screen.findByText('2 / 2 ページ')
  await user.click(screen.getByRole('button', { name: 'A00000001' }))
  await screen.findByRole('heading', { name: '申込番号 A00000001' })
  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))

  await screen.findByText('2 / 2 ページ')
  expect(list).toHaveBeenLastCalledWith('', {
    keyword: '',
    page: 2,
    mine: true,
  })
  expect(staffFilter()).toHaveDisplayValue('担当分のみ')
})

test('「担当分のみ」で新規登録し、登録の直後の「一覧に戻る」で mine を保つ', async () => {
  const user = userEvent.setup()
  listWithTwoPages()
  render(<ApplicationPage />)
  await screen.findByRole('table')

  await user.selectOptions(staffFilter(), '担当分のみ')
  await screen.findByRole('table')
  await registerFromList(user)
  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))

  await screen.findByRole('table')
  expect(list).toHaveBeenLastCalledWith('', {
    keyword: '',
    page: 1,
    mine: true,
  })
  expect(staffFilter()).toHaveDisplayValue('担当分のみ')
})

test('「担当分のみ」で詳細を開き、選んでいる「申込管理」タブを押すと、mine を保って1ページ目を読む', async () => {
  const user = userEvent.setup()
  listWithTwoPages()
  const { rerender } = render(<ApplicationPage backToListSignal={0} />)
  await screen.findByRole('table')

  await user.selectOptions(staffFilter(), '担当分のみ')
  await user.click(await screen.findByRole('button', { name: '次へ' }))
  await screen.findByText('2 / 2 ページ')
  await user.click(screen.getByRole('button', { name: 'A00000001' }))
  await screen.findByRole('heading', { name: '申込番号 A00000001' })
  rerender(<ApplicationPage backToListSignal={1} />)

  await screen.findByText('1 / 2 ページ')
  expect(list).toHaveBeenLastCalledWith('', {
    keyword: '',
    page: 1,
    mine: true,
  })
  expect(staffFilter()).toHaveDisplayValue('担当分のみ')
})

test('「担当分のみ」のまま期限が切れてログインし直すと、「すべての担当」の最初の一覧を読む', async () => {
  const user = userEvent.setup()
  listWithTwoPages()
  render(<ApplicationPage />)
  await screen.findByRole('table')

  vi.mocked(list).mockResolvedValueOnce({ kind: 'unauthorized' })
  await user.selectOptions(staffFilter(), '担当分のみ')
  expect(await screen.findByText(EXPIRED)).toBeInTheDocument()
  await loginAgain(user)

  await screen.findByRole('table')
  expect(list).toHaveBeenLastCalledWith('', { keyword: '', page: 1 })
  expect(staffFilter()).toHaveDisplayValue('すべての担当')
})

// 005：一覧に戻ったとき、件数も取り直す（research.md R2 の決定の追加の指示、spec US1-2、tasks T007）

/** 件数のリストの各項目の文 */
function countItems() {
  const countList = screen.getByRole('list', { name: 'すべての申込の状態' })
  return within(countList)
    .getAllByRole('listitem')
    .map((item) => item.textContent)
}

/** 1回目は「申込 1件」、2回目からは「申込 0件・審査中 1件」などを返すようにする */
function countsBeforeAndAfter(after: ApiOutcome<StatusCount[], never>) {
  vi.mocked(statusCounts)
    .mockResolvedValueOnce(countsOf(1, 0, 0, 0))
    .mockResolvedValue(after)
}

async function openDetailFromList(
  user: ReturnType<typeof userEvent.setup>,
  detail: ApplicationDetail,
) {
  vi.mocked(list).mockResolvedValue({
    kind: 'success',
    result: { items: [summary] },
  })
  vi.mocked(getDetail).mockResolvedValue({ kind: 'success', result: detail })
  await user.click(await screen.findByRole('button', { name: 'A00000001' }))
  await screen.findByRole('heading', { name: '状態の変更' })
}

test('詳細で状態を変更してから一覧に戻ると、件数を取り直して新しい件数を出す', async () => {
  const user = userEvent.setup()
  countsBeforeAndAfter(countsOf(0, 0, 1, 0))
  vi.mocked(list).mockResolvedValue({
    kind: 'success',
    result: { items: [summary] },
  })
  render(<ApplicationPage />)
  await waitFor(() => expect(countItems()).toContain('申込 1件'))

  const underReview = {
    ...registered,
    status: 'UNDER_REVIEW' as const,
    version: 1,
  }
  await openDetailFromList(user, underReview)
  vi.mocked(changeStatus).mockResolvedValue({
    kind: 'success',
    result: { ...underReview, status: 'APPROVED', version: 2 },
  })
  await user.click(screen.getByRole('radio', { name: '承認' }))
  await user.click(screen.getByRole('button', { name: '決定する' }))
  await waitFor(() => expect(changeStatus).toHaveBeenCalled())
  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))

  await waitFor(() => expect(countItems()).toContain('承認 1件'))
  expect(statusCounts).toHaveBeenCalledTimes(2)
})

test('詳細で差し戻してから一覧に戻ると、件数を取り直して新しい件数を出す', async () => {
  const user = userEvent.setup()
  countsBeforeAndAfter(countsOf(0, 1, 0, 0))
  vi.mocked(list).mockResolvedValue({
    kind: 'success',
    result: { items: [summary] },
  })
  render(<ApplicationPage />)
  await waitFor(() => expect(countItems()).toContain('申込 1件'))

  const approved = { ...registered, status: 'APPROVED' as const, version: 2 }
  await openDetailFromList(user, approved)
  vi.mocked(correct).mockResolvedValue({
    kind: 'success',
    result: { ...approved, status: 'UNDER_REVIEW', version: 3 },
  })
  await user.type(
    screen.getByLabelText('差し戻しの理由'),
    'テスト用の差し戻し理由',
  )
  await user.click(screen.getByRole('button', { name: '差し戻す' }))
  await user.click(screen.getByRole('button', { name: '差し戻しを確定する' }))
  await waitFor(() => expect(correct).toHaveBeenCalled())
  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))

  await waitFor(() => expect(countItems()).toContain('審査中 1件'))
  expect(statusCounts).toHaveBeenCalledTimes(2)
})

test('新規登録のあと、登録の直後の画面から一覧に戻ると、件数を取り直して新しい件数を出す', async () => {
  const user = userEvent.setup()
  countsBeforeAndAfter(countsOf(2, 0, 0, 0))
  render(<ApplicationPage />)
  await waitFor(() => expect(countItems()).toContain('申込 1件'))

  vi.mocked(register).mockResolvedValue({
    kind: 'success',
    result: { ...registered, applicationNumber: 'A00000002' },
  })
  await user.click(screen.getByRole('button', { name: '新規登録' }))
  await user.click(screen.getByRole('button', { name: '登録する' }))
  await screen.findByRole('status')
  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))

  await waitFor(() => expect(countItems()).toContain('申込 2件'))
  expect(statusCounts).toHaveBeenCalledTimes(2)
})

test('詳細を開いた状態で選んでいる「申込管理」タブを押すと、件数を取り直して新しい件数を出す', async () => {
  const user = userEvent.setup()
  countsBeforeAndAfter(countsOf(0, 1, 0, 0))
  vi.mocked(list).mockResolvedValue({
    kind: 'success',
    result: { items: [summary] },
  })
  const { rerender } = render(<ApplicationPage backToListSignal={0} />)
  await waitFor(() => expect(countItems()).toContain('申込 1件'))

  await openDetailFromList(user, registered)
  rerender(<ApplicationPage backToListSignal={1} />)

  await waitFor(() => expect(countItems()).toContain('審査中 1件'))
  expect(statusCounts).toHaveBeenCalledTimes(2)
})
