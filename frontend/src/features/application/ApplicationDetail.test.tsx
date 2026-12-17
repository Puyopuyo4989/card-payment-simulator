import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test, vi } from 'vitest'
import ApplicationDetail from './ApplicationDetail'
import { changeStatus, correct, getDetail, screeningGuide } from './api'
import { SessionExpiredContext } from './sessionExpired'
import type { ApplicationDetail as Detail } from './types'

vi.mock('./api', () => ({
  getDetail: vi.fn(),
  changeStatus: vi.fn(),
  correct: vi.fn(),
  screeningGuide: vi.fn(),
}))

const getDetailMock = vi.mocked(getDetail)

// 値はすべて架空のもの
const rejected: Detail = {
  applicationNumber: 'A00000001',
  nameKanji: 'テスト 太郎',
  nameKana: 'テスト　タロウ',
  birthDate: '1990-04-01',
  annualIncome: 9999,
  employerName: 'テスト株式会社',
  phoneNumber: '0000000000',
  desiredCreditLimit: 80,
  otherMonthlyRepayment: 20000,
  yearsOfService: 3,
  status: 'REJECTED',
  appliedAt: '2026-11-25T01:30:00Z',
  updatedAt: '2026-11-25T03:10:00Z',
  version: 2,
  history: [
    {
      changedAt: '2026-11-25T02:00:00Z',
      fromStatus: 'APPLIED',
      toStatus: 'UNDER_REVIEW',
      staffName: 'テスト 担当A',
      rejectionReason: null,
      correctionReason: null,
    },
    {
      changedAt: '2026-11-25T03:10:00Z',
      fromStatus: 'UNDER_REVIEW',
      toStatus: 'REJECTED',
      staffName: 'テスト 担当B',
      rejectionReason: 'テスト用の否決理由',
      correctionReason: null,
    },
  ],
}

const CAUTION_REASON =
  '希望する利用枠（800,000円）は、返済に回せる額（2,760,000円）の5分の1を超え、3分の1以下です。'
const screeningGuideMock = vi.mocked(screeningGuide)

beforeEach(() => {
  getDetailMock.mockReset()
  getDetailMock.mockResolvedValue({ kind: 'success', result: rejected })
  // 006：詳細は目安も読む（tasks T020 の (c)）
  screeningGuideMock.mockReset()
  screeningGuideMock.mockResolvedValue({
    kind: 'success',
    result: { level: 'CAUTION', reason: CAUTION_REASON },
  })
  vi.mocked(changeStatus).mockReset()
  vi.mocked(correct).mockReset()
})

/** 要約（dl）の「項目名 → 値」 */
function summaryOf(container: HTMLElement) {
  const list = container.querySelector('dl.summary') as HTMLElement
  return Object.fromEntries(
    within(list)
      .getAllByRole('term')
      .map((term) => [term.textContent, term.nextElementSibling?.textContent]),
  )
}

test('申込番号の詳細を読み、全項目・状態・日時（日本時間）を出す', async () => {
  const { container } = render(
    <ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />,
  )

  expect(
    await screen.findByRole('heading', { name: '申込番号 A00000001' }),
  ).toBeInTheDocument()
  expect(getDetailMock).toHaveBeenCalledWith('A00000001')
  expect(summaryOf(container)).toEqual({
    '氏名（漢字）': 'テスト 太郎',
    '氏名（カナ）': 'テスト　タロウ',
    生年月日: '1990-04-01',
    年収: '9,999万円',
    勤務先名: 'テスト株式会社',
    電話番号: '0000000000',
    // 006 で足した3項目（2026-12-17 にユーザーが決定。006 spec SC-007）
    希望する利用枠: '80万円',
    ほかの借入の毎月の返済額: '20,000円',
    勤続年数: '3年',
    状態: '否決',
    申込日時: '2026/11/25 10:30',
    更新日時: '2026/11/25 12:10',
  })
  expect(
    screen.getByText('否決', { selector: '.status-badge' }),
  ).toBeInTheDocument()
})

test('変更履歴を API の順（古い順）で表に出す', async () => {
  render(<ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />)

  const table = await screen.findByRole('table', { name: '変更履歴' })
  expect(
    within(table)
      .getAllByRole('columnheader')
      .map((header) => header.textContent),
  ).toEqual(['変更日時', '変更前 → 変更後', '担当者名', '理由'])
  expect(rowsOf(table)).toEqual([
    ['2026/11/25 11:00', '申込 → 審査中', 'テスト 担当A', ''],
    [
      '2026/11/25 12:10',
      '審査中 → 否決',
      'テスト 担当B',
      '否決：テスト用の否決理由',
    ],
  ])
})

// 2026-12-01 の差し戻し（research.md R20、tasks T120）
const correction = {
  changedAt: '2026-11-26T01:00:00Z',
  fromStatus: 'REJECTED',
  toStatus: 'UNDER_REVIEW',
  staffName: 'テスト 担当C',
  rejectionReason: null,
  correctionReason: 'テスト用の差し戻し理由',
} as const

test('差し戻しの行の理由は「差し戻し：」を付けて出す', async () => {
  getDetailMock.mockResolvedValue({
    kind: 'success',
    result: {
      ...rejected,
      status: 'UNDER_REVIEW',
      version: 3,
      history: [...rejected.history, correction],
    },
  })
  render(<ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />)

  const table = await screen.findByRole('table', { name: '変更履歴' })

  expect(rowsOf(table)[2]).toEqual([
    '2026/11/26 10:00',
    '否決 → 審査中',
    'テスト 担当C',
    '差し戻し：テスト用の差し戻し理由',
  ])
  expect(rowsOf(table)[0][3]).toBe('')
})

test('差し戻して承認した4行の履歴を API の順に出す', async () => {
  getDetailMock.mockResolvedValue({
    kind: 'success',
    result: {
      ...rejected,
      status: 'APPROVED',
      version: 4,
      history: [
        ...rejected.history,
        correction,
        {
          changedAt: '2026-11-26T02:00:00Z',
          fromStatus: 'UNDER_REVIEW',
          toStatus: 'APPROVED',
          staffName: 'テスト 担当D',
          rejectionReason: null,
          correctionReason: null,
        },
      ],
    },
  })
  render(<ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />)

  const table = await screen.findByRole('table', { name: '変更履歴' })

  expect(rowsOf(table).map((cells) => cells[1])).toEqual([
    '申込 → 審査中',
    '審査中 → 否決',
    '否決 → 審査中',
    '審査中 → 承認',
  ])
  expect(rowsOf(table).map((cells) => cells[3])).toEqual([
    '',
    '否決：テスト用の否決理由',
    '差し戻し：テスト用の差し戻し理由',
    '',
  ])
})

test('差し戻しが成功すると、審査中の詳細に置き換え、「審査中に変更しました」にフォーカスを移して承認・否決を選び直せる', async () => {
  const user = userEvent.setup()
  vi.mocked(correct).mockResolvedValue({
    kind: 'success',
    result: {
      ...rejected,
      status: 'UNDER_REVIEW',
      version: 3,
      history: [...rejected.history, correction],
    },
  })
  const { container } = render(
    <ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />,
  )

  // 004：担当者名の欄はなくなったので、詳細を読み終わるのを状態の変更の見出しで待つ
  await screen.findByRole('heading', { name: '状態の変更' })
  await user.type(
    screen.getByLabelText('差し戻しの理由'),
    'テスト用の差し戻し理由',
  )
  await user.click(screen.getByRole('button', { name: '差し戻す' }))
  await user.click(screen.getByRole('button', { name: '差し戻しを確定する' }))

  const status = await screen.findByRole('status')
  expect(status).toHaveTextContent('審査中に変更しました')
  await waitFor(() => expect(status).toHaveFocus())
  expect(summaryOf(container)['状態']).toBe('審査中')
  expect(screen.getByRole('radio', { name: '承認' })).toBeInTheDocument()
  expect(screen.getByRole('radio', { name: '否決' })).toBeInTheDocument()
  expect(
    screen.queryByRole('button', { name: '差し戻す' }),
  ).not.toBeInTheDocument()
  expect(rowsOf(screen.getByRole('table', { name: '変更履歴' }))).toHaveLength(
    3,
  )
  expect(getDetailMock).toHaveBeenCalledTimes(1)
})

// 409 のメッセージは、読み直して欄が入れ替わっても、次に操作するまで残す（spec FR-029。2026-12-02 の画面の確認での指摘）

const CONFLICT = {
  kind: 'conflict',
  title: 'ほかの担当者が先に状態を変えました',
  detail: '最新の状態を確かめてから、もう一度操作してください',
} as const

const approvedDetail: Detail = {
  ...rejected,
  status: 'APPROVED',
  history: [
    rejected.history[0],
    {
      ...rejected.history[1],
      toStatus: 'APPROVED',
      rejectionReason: null,
    },
  ],
}

test('差し戻しで 409 になり、読み直して状態の変更の欄に入れ替わったあとも、次に操作するまでメッセージを出す', async () => {
  const user = userEvent.setup()
  const correctedByOther: Detail = {
    ...approvedDetail,
    status: 'UNDER_REVIEW',
    version: 3,
    history: [
      ...approvedDetail.history,
      { ...correction, fromStatus: 'APPROVED', staffName: 'テスト 担当D' },
    ],
  }
  getDetailMock
    .mockResolvedValueOnce({ kind: 'success', result: approvedDetail })
    .mockResolvedValueOnce({ kind: 'success', result: correctedByOther })
  vi.mocked(correct).mockResolvedValue(CONFLICT)
  const { container } = render(
    <ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />,
  )

  // 004：担当者名の欄はなくなったので、詳細を読み終わるのを状態の変更の見出しで待つ
  await screen.findByRole('heading', { name: '状態の変更' })
  await user.type(
    screen.getByLabelText('差し戻しの理由'),
    'テスト用の差し戻し理由',
  )
  await user.click(screen.getByRole('button', { name: '差し戻す' }))
  await user.click(screen.getByRole('button', { name: '差し戻しを確定する' }))

  // 読み直して審査中になり、差し戻しの欄が状態の変更の欄に入れ替わる
  expect(
    await screen.findByRole('button', { name: '決定する' }),
  ).toBeInTheDocument()
  expect(getDetailMock).toHaveBeenCalledTimes(2)
  expect(summaryOf(container)['状態']).toBe('審査中')
  const alert = screen.getByRole('alert')
  expect(alert).toHaveTextContent('ほかの担当者が先に状態を変えました')
  expect(alert).toHaveTextContent(
    '最新の状態を確かめてから、もう一度操作してください',
  )

  // 次に操作したら消す
  vi.mocked(changeStatus).mockResolvedValue({
    kind: 'success',
    result: { ...correctedByOther, status: 'APPROVED', version: 4 },
  })
  await user.click(screen.getByRole('radio', { name: '承認' }))
  await user.click(screen.getByRole('button', { name: '決定する' }))

  expect(
    await screen.findByRole('button', { name: '差し戻す' }),
  ).toBeInTheDocument()
  expect(
    screen.queryByText('ほかの担当者が先に状態を変えました'),
  ).not.toBeInTheDocument()
})

/** 審査中で承認して 409 になり、読み直すと（ほかの担当者が否決していて）差し戻しの欄に入れ替わるところまで進める */
async function conflictOnApproveThenRejectedByOther(
  user: ReturnType<typeof userEvent.setup>,
) {
  const underReview: Detail = {
    ...rejected,
    status: 'UNDER_REVIEW',
    version: 1,
    history: [rejected.history[0]],
  }
  getDetailMock
    .mockResolvedValueOnce({ kind: 'success', result: underReview })
    .mockResolvedValueOnce({ kind: 'success', result: rejected })
  vi.mocked(changeStatus).mockResolvedValue(CONFLICT)
  render(<ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />)

  // 004：担当者名の欄はなくなったので、詳細を読み終わるのを状態の変更の見出しで待つ
  await screen.findByRole('heading', { name: '状態の変更' })
  await user.click(screen.getByRole('radio', { name: '承認' }))
  await user.click(screen.getByRole('button', { name: '決定する' }))
  await screen.findByRole('button', { name: '差し戻す' })
}

test('審査中で承認して 409 になり、読み直して差し戻しの欄に入れ替わったあとも、メッセージを出す', async () => {
  const user = userEvent.setup()

  await conflictOnApproveThenRejectedByOther(user)

  expect(getDetailMock).toHaveBeenCalledTimes(2)
  const alert = screen.getByRole('alert')
  expect(alert).toHaveTextContent('ほかの担当者が先に状態を変えました')
  expect(alert).toHaveTextContent(
    '最新の状態を確かめてから、もう一度操作してください',
  )
})

test('状態の変更の 409 のメッセージは、入れ替わった差し戻しの欄で次に差し戻しを送ったときに消す', async () => {
  const user = userEvent.setup()
  await conflictOnApproveThenRejectedByOther(user)
  vi.mocked(correct).mockResolvedValue({ kind: 'unexpectedError' })

  await user.type(
    screen.getByLabelText('差し戻しの理由'),
    'テスト用の差し戻し理由',
  )
  await user.click(screen.getByRole('button', { name: '差し戻す' }))
  await user.click(screen.getByRole('button', { name: '差し戻しを確定する' }))

  expect(await screen.findByRole('alert')).toHaveTextContent(
    '状態を変えられませんでした。もう一度お試しください',
  )
  expect(
    screen.queryByText('ほかの担当者が先に状態を変えました'),
  ).not.toBeInTheDocument()
})

// 409 のあと読み直して欄が入れ替わると、押したボタンが消えてフォーカスの行き先がなくなる。
// そのときは 409 のメッセージにフォーカスを移す（2026-12-02 の PR 前の確認での指摘4。状態の変更と差し戻しでそろえる）

test('差し戻しで 409 になり、読み直して状態の変更の欄に入れ替わったら、409 のメッセージにフォーカスを移す', async () => {
  const user = userEvent.setup()
  getDetailMock
    .mockResolvedValueOnce({ kind: 'success', result: approvedDetail })
    .mockResolvedValueOnce({
      kind: 'success',
      result: { ...approvedDetail, status: 'UNDER_REVIEW', version: 3 },
    })
  vi.mocked(correct).mockResolvedValue(CONFLICT)
  render(<ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />)

  // 004：担当者名の欄はなくなったので、詳細を読み終わるのを状態の変更の見出しで待つ
  await screen.findByRole('heading', { name: '状態の変更' })
  await user.type(
    screen.getByLabelText('差し戻しの理由'),
    'テスト用の差し戻し理由',
  )
  await user.click(screen.getByRole('button', { name: '差し戻す' }))
  await user.click(screen.getByRole('button', { name: '差し戻しを確定する' }))

  await screen.findByRole('button', { name: '決定する' })
  const alert = screen.getByRole('alert')
  expect(alert).toHaveTextContent('ほかの担当者が先に状態を変えました')
  await waitFor(() => expect(alert).toHaveFocus())
})

test('審査中で承認して 409 になり、読み直して差し戻しの欄に入れ替わったら、409 のメッセージにフォーカスを移す', async () => {
  const user = userEvent.setup()

  await conflictOnApproveThenRejectedByOther(user)

  const alert = screen.getByRole('alert')
  expect(alert).toHaveTextContent('ほかの担当者が先に状態を変えました')
  await waitFor(() => expect(alert).toHaveFocus())
})

test('409 のあと読み直しても欄が入れ替わらなければ、押したボタンにフォーカスを戻す', async () => {
  const user = userEvent.setup()
  const underReview: Detail = {
    ...rejected,
    status: 'UNDER_REVIEW',
    version: 1,
    history: [rejected.history[0]],
  }
  // ほかの担当者が承認して差し戻したので、読み直しても審査中のまま（版だけが進む）
  getDetailMock
    .mockResolvedValueOnce({ kind: 'success', result: underReview })
    .mockResolvedValueOnce({
      kind: 'success',
      result: { ...underReview, version: 3 },
    })
  vi.mocked(changeStatus).mockResolvedValue(CONFLICT)
  render(<ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />)

  // 004：担当者名の欄はなくなったので、詳細を読み終わるのを状態の変更の見出しで待つ
  await screen.findByRole('heading', { name: '状態の変更' })
  await user.click(screen.getByRole('radio', { name: '承認' }))
  await user.click(screen.getByRole('button', { name: '決定する' }))

  await waitFor(() => expect(getDetailMock).toHaveBeenCalledTimes(2))
  expect(screen.getByRole('alert')).toHaveTextContent(
    'ほかの担当者が先に状態を変えました',
  )
  await waitFor(() =>
    expect(screen.getByRole('button', { name: '決定する' })).toHaveFocus(),
  )
})

/** 表の見出しの行を除いた、各行のセルの文字 */
function rowsOf(table: HTMLElement) {
  return within(table)
    .getAllByRole('row')
    .slice(1)
    .map((row) =>
      within(row)
        .getAllByRole('cell')
        .map((cell) => cell.textContent),
    )
}

test('別の申込に切り替えたあと、前の申込の古い応答で上書きしない', async () => {
  let resolveFirst: (
    value: Awaited<ReturnType<typeof getDetail>>,
  ) => void = () => {}
  getDetailMock.mockReturnValueOnce(
    new Promise((resolve) => {
      resolveFirst = resolve
    }),
  )
  getDetailMock.mockResolvedValueOnce({
    kind: 'success',
    result: { ...rejected, applicationNumber: 'A00000002' },
  })
  const { rerender } = render(
    <ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />,
  )
  rerender(<ApplicationDetail applicationNumber="A00000002" onBack={vi.fn()} />)
  await screen.findByRole('heading', { name: '申込番号 A00000002' })

  resolveFirst({ kind: 'success', result: rejected })

  await screen.findByRole('heading', { name: '申込番号 A00000002' })
  expect(
    screen.queryByRole('heading', { name: '申込番号 A00000001' }),
  ).not.toBeInTheDocument()
})

test('変更履歴がないときはメッセージを出す', async () => {
  getDetailMock.mockResolvedValue({
    kind: 'success',
    result: { ...rejected, status: 'APPLIED', history: [] },
  })
  render(<ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />)

  expect(await screen.findByText('変更履歴はありません')).toBeInTheDocument()
  expect(screen.queryByRole('table')).not.toBeInTheDocument()
})

test('ない申込のときは「申込が見つかりません」と一覧に戻るボタンを出す', async () => {
  const user = userEvent.setup()
  const onBack = vi.fn()
  getDetailMock.mockResolvedValue({ kind: 'notFound' })
  render(<ApplicationDetail applicationNumber="A99999999" onBack={onBack} />)

  expect(await screen.findByRole('alert')).toHaveTextContent(
    '申込が見つかりません',
  )
  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))
  expect(onBack).toHaveBeenCalledTimes(1)
})

test('詳細を読み込めなかったときはメッセージを出す', async () => {
  getDetailMock.mockResolvedValue({ kind: 'unexpectedError' })
  render(<ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />)

  expect(await screen.findByRole('alert')).toHaveTextContent(
    '詳細を読み込めませんでした。もう一度お試しください',
  )
  expect(screen.getByRole('button', { name: '一覧に戻る' })).toBeInTheDocument()
})

// 006 審査の目安（006 spec FR-001・FR-002・FR-005・FR-006、research.md R2・R7、tasks T020）

test('目安に使う3項目を、利用枠は万円・返済は円・勤続は年で出す', async () => {
  const { container } = render(
    <ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />,
  )

  await screen.findByRole('heading', { name: '申込番号 A00000001' })
  const summary = summaryOf(container)
  expect(summary['希望する利用枠']).toBe('80万円')
  expect(summary['ほかの借入の毎月の返済額']).toBe('20,000円')
  expect(summary['勤続年数']).toBe('3年')
})

test('長い項目名は、言葉の切れ目（ほかの／借入の／毎月の／返済額、希望する／利用枠）でだけ折り返せる', async () => {
  const { container } = render(
    <ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />,
  )

  await screen.findByRole('heading', { name: '申込番号 A00000001' })
  const terms = within(
    container.querySelector('dl.summary') as HTMLElement,
  ).getAllByRole('term')
  const term = (text: string) =>
    terms.find((dt) => dt.textContent === text)?.innerHTML
  // 狭い画面で文字を大きくしたときだけ、<wbr> の位置で折り返す（001 FR-023。index.css の .detail-summary dt）
  expect(term('ほかの借入の毎月の返済額')).toBe(
    'ほかの<wbr>借入の<wbr>毎月の<wbr>返済額',
  )
  expect(term('希望する利用枠')).toBe('希望する<wbr>利用枠')
})

test('3項目がない申込（この機能より前）は、3つとも「未登録」と出す', async () => {
  getDetailMock.mockResolvedValue({
    kind: 'success',
    result: {
      ...rejected,
      desiredCreditLimit: null,
      otherMonthlyRepayment: null,
      yearsOfService: null,
    },
  })
  const { container } = render(
    <ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />,
  )

  await screen.findByRole('heading', { name: '申込番号 A00000001' })
  const summary = summaryOf(container)
  expect(summary['希望する利用枠']).toBe('未登録')
  expect(summary['ほかの借入の毎月の返済額']).toBe('未登録')
  expect(summary['勤続年数']).toBe('未登録')
})

test('目安の区切りを、申込の項目のすぐあと（変更履歴の前）に出し、申込番号で目安を読む', async () => {
  const { container } = render(
    <ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />,
  )

  const guide = await screen.findByRole('region', { name: '審査の目安' })
  expect(await within(guide).findByText('要注意')).toBeInTheDocument()
  expect(screeningGuideMock).toHaveBeenCalledWith('A00000001')
  const summary = container.querySelector('dl.summary') as HTMLElement
  // 変更履歴が長い申込でも、目安が下に押し出されないよう、申込の項目のすぐ下に置く（2026-12-17 にユーザーが決定）
  expect(summary.nextElementSibling).toBe(guide)
  const history = screen.getByRole('heading', { name: '変更履歴' })
  expect(
    guide.compareDocumentPosition(history) & Node.DOCUMENT_POSITION_FOLLOWING,
  ).toBeTruthy()
})

test('目安を読み込めなくても、詳細の項目・変更履歴・状態の変更のフォームは出す', async () => {
  getDetailMock.mockResolvedValue({
    kind: 'success',
    result: applied,
  })
  screeningGuideMock.mockResolvedValue({ kind: 'unexpectedError' })
  const { container } = render(
    <ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />,
  )

  const guide = await screen.findByRole('region', { name: '審査の目安' })
  expect(
    await within(guide).findByText('審査の目安を表示できませんでした'),
  ).toBeInTheDocument()
  expect(summaryOf(container)['氏名（漢字）']).toBe('テスト 太郎')
  expect(screen.getByText('変更履歴はありません')).toBeInTheDocument()
  expect(
    screen.getByRole('button', { name: '審査中にする' }),
  ).toBeInTheDocument()
})

test('状態を変えたあと、目安は読み直さない（目安は状態で変わらない）', async () => {
  const user = userEvent.setup()
  getDetailMock.mockResolvedValue({ kind: 'success', result: applied })
  vi.mocked(changeStatus).mockResolvedValue({
    kind: 'success',
    result: { ...applied, status: 'UNDER_REVIEW', version: 1 },
  })
  render(<ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />)

  await user.click(await screen.findByRole('button', { name: '審査中にする' }))
  await screen.findByText('審査中に変更しました')

  expect(screeningGuideMock).toHaveBeenCalledTimes(1)
})

test('目安が unauthorized を返すと、ログインの期限切れを知らせる', async () => {
  const onSessionExpired = vi.fn()
  screeningGuideMock.mockResolvedValue({ kind: 'unauthorized' })
  render(
    <SessionExpiredContext.Provider value={onSessionExpired}>
      <ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />
    </SessionExpiredContext.Provider>,
  )

  await waitFor(() => expect(onSessionExpired).toHaveBeenCalledTimes(1))
})

// 状態の変更とのつながり（US3。tasks.md T058）

const applied: Detail = {
  ...rejected,
  status: 'APPLIED',
  updatedAt: '2026-11-25T01:30:00Z',
  version: 0,
  history: [],
}

test('状態の変更が成功すると、返った詳細で状態・更新日時・履歴を置き換える', async () => {
  const user = userEvent.setup()
  getDetailMock.mockResolvedValue({ kind: 'success', result: applied })
  vi.mocked(changeStatus).mockResolvedValue({
    kind: 'success',
    result: {
      ...applied,
      status: 'UNDER_REVIEW',
      updatedAt: '2026-11-25T02:00:00Z',
      version: 1,
      history: [rejected.history[0]],
    },
  })
  const { container } = render(
    <ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />,
  )

  // 004：担当者名の欄はなくなったので、詳細を読み終わるのを状態の変更の見出しで待つ
  await screen.findByRole('heading', { name: '状態の変更' })
  await user.click(screen.getByRole('button', { name: '審査中にする' }))

  expect(
    await screen.findByRole('button', { name: '決定する' }),
  ).toBeInTheDocument()
  expect(summaryOf(container)['状態']).toBe('審査中')
  expect(summaryOf(container)['更新日時']).toBe('2026/11/25 11:00')
  expect(
    within(screen.getByRole('table', { name: '変更履歴' }))
      .getAllByRole('row')
      .slice(1),
  ).toHaveLength(1)
  // 詳細を読み直さず、返った詳細を使う
  expect(getDetailMock).toHaveBeenCalledTimes(1)
})

test('ほかの担当者とぶつかったら、詳細を読み直して最新の状態と履歴を出し、メッセージは残す', async () => {
  const user = userEvent.setup()
  const underReview: Detail = {
    ...applied,
    status: 'UNDER_REVIEW',
    version: 1,
    history: [rejected.history[0]],
  }
  const approvedByOther: Detail = {
    ...underReview,
    status: 'APPROVED',
    updatedAt: '2026-11-25T03:00:00Z',
    version: 2,
    history: [
      rejected.history[0],
      {
        changedAt: '2026-11-25T03:00:00Z',
        fromStatus: 'UNDER_REVIEW',
        toStatus: 'APPROVED',
        staffName: 'テスト 担当C',
        rejectionReason: null,
        correctionReason: null,
      },
    ],
  }
  getDetailMock
    .mockResolvedValueOnce({ kind: 'success', result: underReview })
    .mockResolvedValueOnce({ kind: 'success', result: approvedByOther })
  vi.mocked(changeStatus).mockResolvedValue({
    kind: 'conflict',
    title: 'ほかの担当者が先に状態を変えました',
    detail: '最新の状態を確かめてから、もう一度操作してください',
  })
  const { container } = render(
    <ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />,
  )

  // 004：担当者名の欄はなくなったので、詳細を読み終わるのを状態の変更の見出しで待つ
  await screen.findByRole('heading', { name: '状態の変更' })
  await user.click(screen.getByRole('radio', { name: '否決' }))
  await user.type(screen.getByLabelText('否決の理由'), 'テスト用の否決理由')
  await user.click(screen.getByRole('button', { name: '決定する' }))

  // 承認になったので、差し戻しの欄が出る（2026-12-01 に変えた。tasks T120）
  expect(
    await screen.findByRole('button', { name: '差し戻す' }),
  ).toBeInTheDocument()
  expect(getDetailMock).toHaveBeenCalledTimes(2)
  expect(summaryOf(container)['状態']).toBe('承認')
  expect(screen.getByText('テスト 担当C')).toBeInTheDocument()
  expect(screen.getByRole('alert')).toHaveTextContent(
    '最新の状態を確かめてから、もう一度操作してください',
  )
})

test('一覧に戻るボタンで一覧に戻る', async () => {
  const user = userEvent.setup()
  const onBack = vi.fn()
  render(<ApplicationDetail applicationNumber="A00000001" onBack={onBack} />)

  await screen.findByRole('heading', { name: '申込番号 A00000001' })
  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))

  expect(onBack).toHaveBeenCalledTimes(1)
  expect(screen.getByRole('button', { name: '一覧に戻る' })).toHaveClass(
    'button-secondary',
  )
})

// 取り消せない決定のボタンにフォーカスがあると、続けて Enter を押しただけで承認・否決になる（T086）。
// 成功したら「○○に変更しました」にフォーカスを移す（T085）
test('「審査中にする」が成功したら「審査中に変更しました」にフォーカスを移し、承認・否決の操作にはフォーカスがない', async () => {
  const user = userEvent.setup()
  getDetailMock.mockResolvedValue({ kind: 'success', result: applied })
  vi.mocked(changeStatus).mockResolvedValue({
    kind: 'success',
    result: {
      ...applied,
      status: 'UNDER_REVIEW',
      version: 1,
      history: [rejected.history[0]],
    },
  })
  render(<ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />)

  // 004：担当者名の欄はなくなったので、詳細を読み終わるのを状態の変更の見出しで待つ
  await screen.findByRole('heading', { name: '状態の変更' })
  await user.click(screen.getByRole('button', { name: '審査中にする' }))

  const decide = await screen.findByRole('button', { name: '決定する' })
  const status = screen.getByRole('status')
  expect(status).toHaveTextContent('審査中に変更しました')
  // フォーカスは useEffect で移すので、知らせが出たあとの別のタスクで動くことがある。
  // 出た直後に確かめると、CI のような遅い環境でまれに落ちるので、移るまで待つ
  await waitFor(() => expect(status).toHaveFocus())
  expect(decide).not.toHaveFocus()
  expect(screen.getByRole('radio', { name: '承認' })).not.toHaveFocus()
  expect(screen.getByRole('radio', { name: '否決' })).not.toHaveFocus()
})

test('読み込みが終わるまでは「読み込み中です」を出し、終わったら消す', async () => {
  let resolve: (value: Awaited<ReturnType<typeof getDetail>>) => void = () => {}
  getDetailMock.mockReturnValue(
    new Promise((r) => {
      resolve = r
    }),
  )
  render(<ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />)

  expect(screen.getByRole('status')).toHaveTextContent('読み込み中です')
  expect(screen.getByRole('button', { name: '一覧に戻る' })).toBeInTheDocument()

  resolve({ kind: 'success', result: rejected })

  expect(
    await screen.findByRole('heading', { name: '申込番号 A00000001' }),
  ).toBeInTheDocument()
  expect(screen.queryByRole('status')).not.toBeInTheDocument()
})

test('ぶつかったあとの読み直しに失敗しても、今の詳細と 409 のメッセージを残し、読み直せなかったことを知らせる', async () => {
  const user = userEvent.setup()
  const underReview: Detail = {
    ...applied,
    status: 'UNDER_REVIEW',
    version: 1,
    history: [rejected.history[0]],
  }
  getDetailMock
    .mockResolvedValueOnce({ kind: 'success', result: underReview })
    .mockResolvedValueOnce({ kind: 'unexpectedError' })
  vi.mocked(changeStatus).mockResolvedValue({
    kind: 'conflict',
    title: 'ほかの担当者が先に状態を変えました',
    detail: '最新の状態を確かめてから、もう一度操作してください',
  })
  const { container } = render(
    <ApplicationDetail applicationNumber="A00000001" onBack={vi.fn()} />,
  )

  // 004：担当者名の欄はなくなったので、詳細を読み終わるのを状態の変更の見出しで待つ
  await screen.findByRole('heading', { name: '状態の変更' })
  await user.click(screen.getByRole('radio', { name: '承認' }))
  await user.click(screen.getByRole('button', { name: '決定する' }))

  expect(
    await screen.findByText(
      '最新の状態を読み込めませんでした。一覧に戻って、開き直してください',
    ),
  ).toBeInTheDocument()
  expect(getDetailMock).toHaveBeenCalledTimes(2)
  expect(
    screen.queryByText('詳細を読み込めませんでした。もう一度お試しください'),
  ).not.toBeInTheDocument()
  expect(
    screen.getByRole('heading', { name: '申込番号 A00000001' }),
  ).toBeInTheDocument()
  expect(summaryOf(container)['状態']).toBe('審査中')
  expect(
    screen.getByText('最新の状態を確かめてから、もう一度操作してください', {
      exact: false,
    }),
  ).toBeInTheDocument()

  // そのあと変更が成功したら、読み直せなかったことの知らせは消す
  vi.mocked(changeStatus).mockResolvedValue({
    kind: 'success',
    result: { ...underReview, status: 'APPROVED', version: 2 },
  })
  // 選んだ「承認」は残っているので、そのまま決定する
  await user.click(screen.getByRole('button', { name: '決定する' }))

  // 承認になったので、差し戻しの欄が出る（2026-12-01 に変えた。tasks T120）
  expect(
    await screen.findByRole('button', { name: '差し戻す' }),
  ).toBeInTheDocument()
  expect(
    screen.queryByText(
      '最新の状態を読み込めませんでした。一覧に戻って、開き直してください',
    ),
  ).not.toBeInTheDocument()
})
