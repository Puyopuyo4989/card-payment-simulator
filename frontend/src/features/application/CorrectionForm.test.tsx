import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import CorrectionForm from './CorrectionForm'
import { correct } from './api'
import type { ApplicationDetail, ApplicationStatus } from './types'

vi.mock('./api', () => ({ correct: vi.fn() }))

const correctMock = vi.mocked(correct)

// 承認・否決のあとの差し戻し（2026-12-01。spec FR-027・FR-031、research.md R18 案A、tasks T121）。値はすべて架空のもの
const STAFF = 'テスト 担当C'
const REASON = 'テスト用の差し戻し理由'

function detailIn(status: ApplicationStatus, version = 2): ApplicationDetail {
  return {
    applicationNumber: 'A00000001',
    nameKanji: 'テスト 太郎',
    nameKana: 'テスト　タロウ',
    birthDate: '1990-04-01',
    annualIncome: 450,
    employerName: 'テスト株式会社',
    phoneNumber: '0000000000',
    status,
    appliedAt: '2026-11-25T01:30:00Z',
    updatedAt: '2026-11-25T03:00:00Z',
    version,
    history: [],
  }
}

function renderForm(
  status: ApplicationStatus = 'APPROVED',
  {
    onChanged = vi.fn(),
    onConflict = vi.fn(),
  }: {
    onChanged?: () => void
    onConflict?: (title: string, detail: string) => void
  } = {},
) {
  return render(
    <CorrectionForm
      detail={detailIn(status)}
      onChanged={onChanged}
      onConflict={onConflict}
    />,
  )
}

/** 担当者名と理由を入れて「差し戻す」を押し、確認を出す */
async function fillAndAsk(
  user: ReturnType<typeof userEvent.setup>,
  staff = STAFF,
  reason = REASON,
) {
  if (staff) {
    await user.type(screen.getByLabelText('担当者名'), staff)
  }
  if (reason) {
    await user.type(screen.getByLabelText('差し戻しの理由'), reason)
  }
  await user.click(screen.getByRole('button', { name: '差し戻す' }))
}

beforeEach(() => {
  correctMock.mockReset()
})

afterEach(() => {
  vi.restoreAllMocks()
})

// (1) 欄

test.each(['APPROVED', 'REJECTED'] as const)(
  '%s のときは担当者名・差し戻しの理由（複数行）と「差し戻す」を出し、承認・否決の選択と「決定する」は出さない',
  (status) => {
    renderForm(status)

    expect(screen.getByLabelText('担当者名')).toHaveValue('')
    expect(screen.getByLabelText('差し戻しの理由').tagName).toBe('TEXTAREA')
    expect(
      screen.getAllByRole('button').map((button) => button.textContent),
    ).toEqual(['差し戻す'])
    expect(screen.queryByRole('radio')).not.toBeInTheDocument()
  },
)

// (2) 同じ欄の中の確認

test.each([
  ['APPROVED', '元の承認の履歴'],
  ['REJECTED', '元の否決の履歴'],
] as const)(
  '%s で「差し戻す」を押すと、API を呼ばずに同じ欄の中で確かめ、確認の文にフォーカスを移す',
  async (status, history) => {
    const user = userEvent.setup()
    const confirmSpy = vi.spyOn(window, 'confirm')
    renderForm(status)

    await fillAndAsk(user)

    const message = screen.getByText(
      `この申込を「審査中」に差し戻します。${history}は消えずに残ります。`,
    )
    expect(correctMock).not.toHaveBeenCalled()
    expect(confirmSpy).not.toHaveBeenCalled()
    expect(
      screen.getByRole('button', { name: '差し戻しを確定する' }),
    ).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'やめる' })).toBeInTheDocument()
    expect(
      screen.queryByRole('button', { name: '差し戻す' }),
    ).not.toBeInTheDocument()
    await waitFor(() => expect(message).toHaveFocus())
  },
)

test('確認のあいだは、担当者名と理由を変えられない', async () => {
  const user = userEvent.setup()
  renderForm()

  await fillAndAsk(user)

  const staff = screen.getByLabelText('担当者名')
  const reason = screen.getByLabelText('差し戻しの理由')
  await user.type(staff, 'X')
  await user.type(reason, 'X')
  expect(staff).toHaveValue(STAFF)
  expect(reason).toHaveValue(REASON)
})

// (3) やめる

test('「やめる」を押すと、確認を消し、API を呼ばず、入力は残し、「差し戻す」にフォーカスを戻す', async () => {
  const user = userEvent.setup()
  renderForm()

  await fillAndAsk(user)
  await user.click(screen.getByRole('button', { name: 'やめる' }))

  expect(
    screen.queryByRole('button', { name: '差し戻しを確定する' }),
  ).not.toBeInTheDocument()
  expect(screen.queryByText(/差し戻します。/)).not.toBeInTheDocument()
  expect(correctMock).not.toHaveBeenCalled()
  expect(screen.getByLabelText('担当者名')).toHaveValue(STAFF)
  expect(screen.getByLabelText('差し戻しの理由')).toHaveValue(REASON)
  await waitFor(() =>
    expect(screen.getByRole('button', { name: '差し戻す' })).toHaveFocus(),
  )
})

// (4) 確定

// 2026-12-02 に期待を変えた（PR 前の確認での指摘1。ユーザーの指示）：成功するとこの欄は外れ、知らせは外側の状態の変更のフォームが出すので、
// この欄の中には知らせを出さない（前は「知らせにフォーカスを移す」を確かめていた）
test('「差し戻しを確定する」を押すと、入力のままの値と版を文字列にして1回だけ送り、成功したら詳細を外に渡し、この欄の中には知らせを出さない', async () => {
  const user = userEvent.setup()
  const onChanged = vi.fn()
  const corrected = { ...detailIn('UNDER_REVIEW', 3) }
  let resolve: (value: Awaited<ReturnType<typeof correct>>) => void = () => {}
  correctMock.mockReturnValue(
    new Promise((r) => {
      resolve = r
    }),
  )
  renderForm('APPROVED', { onChanged })

  await fillAndAsk(user)
  await user.click(screen.getByRole('button', { name: '差し戻しを確定する' }))

  // 送っているあいだは押せない
  expect(
    screen.getByRole('button', { name: '差し戻しを確定する' }),
  ).toBeDisabled()
  await user.click(screen.getByRole('button', { name: '差し戻しを確定する' }))
  expect(correctMock).toHaveBeenCalledTimes(1)
  expect(correctMock).toHaveBeenCalledWith('A00000001', {
    staffName: STAFF,
    correctionReason: REASON,
    version: '2',
  })

  resolve({ kind: 'success', result: corrected })

  await waitFor(() => expect(onChanged).toHaveBeenCalledWith(corrected))
  expect(onChanged).toHaveBeenCalledTimes(1)
  expect(screen.queryByRole('status')).not.toBeInTheDocument()
})

// (5) 入力エラー

test('入力エラーのとき、確認を閉じて入力に戻り、担当者名と理由の誤りをそれぞれの欄の下に一度に出す', async () => {
  const user = userEvent.setup()
  correctMock.mockResolvedValue({
    kind: 'inputError',
    errors: [
      { field: 'staffName', message: '担当者名を入力してください' },
      {
        field: 'correctionReason',
        message: '差し戻しの理由を入力してください',
      },
    ],
  })
  renderForm()

  await fillAndAsk(user, '', '')
  await user.click(screen.getByRole('button', { name: '差し戻しを確定する' }))

  const staff = screen.getByLabelText('担当者名')
  const reason = screen.getByLabelText('差し戻しの理由')
  expect(await screen.findByText('担当者名を入力してください')).toHaveAttribute(
    'id',
    'staffName-error',
  )
  expect(staff).toHaveAttribute('aria-invalid', 'true')
  expect(staff).toHaveAttribute('aria-describedby', 'staffName-error')
  expect(reason).toHaveAttribute('aria-invalid', 'true')
  expect(reason).toHaveAttribute('aria-describedby', 'correctionReason-error')
  expect(screen.getByText('差し戻しの理由を入力してください')).toHaveAttribute(
    'id',
    'correctionReason-error',
  )
  // 確認を閉じ、入力に戻る（欄を変えられる）
  expect(
    screen.queryByRole('button', { name: '差し戻しを確定する' }),
  ).not.toBeInTheDocument()
  expect(screen.getByRole('button', { name: '差し戻す' })).toBeEnabled()
  await user.type(staff, STAFF)
  expect(staff).toHaveValue(STAFF)
})

test('状態や版のエラーは、フォームの上に出す', async () => {
  const user = userEvent.setup()
  correctMock.mockResolvedValue({
    kind: 'inputError',
    errors: [
      {
        field: 'version',
        message: '画面を開き直してから、もう一度操作してください',
      },
      { field: 'status', message: '差し戻せるのは、承認・否決の申込だけです' },
    ],
  })
  renderForm()

  await fillAndAsk(user)
  await user.click(screen.getByRole('button', { name: '差し戻しを確定する' }))

  const alerts = await screen.findAllByRole('alert')
  expect(alerts.map((alert) => alert.textContent)).toEqual([
    '画面を開き直してから、もう一度操作してください',
    '差し戻せるのは、承認・否決の申込だけです',
  ])
  expect(screen.getByLabelText('担当者名')).not.toHaveAttribute('aria-invalid')
})

// (6) 409

// 2026-12-02 に変えた：409 のメッセージは、読み直して欄が入れ替わっても消えないよう、この欄の中ではなく、
// 外側の状態の変更のフォームに title と detail を渡して出してもらう（spec FR-029。画面の確認での指摘）
test('ほかの担当者とぶつかったとき、title と detail を外に渡して知らせ、この欄の中には出さず、入力は残す', async () => {
  const user = userEvent.setup()
  const onConflict = vi.fn()
  correctMock.mockResolvedValue({
    kind: 'conflict',
    title: 'ほかの担当者が先に状態を変えました',
    detail: '最新の状態を確かめてから、もう一度操作してください',
  })
  renderForm('REJECTED', { onConflict })

  await fillAndAsk(user)
  await user.click(screen.getByRole('button', { name: '差し戻しを確定する' }))

  await waitFor(() =>
    expect(onConflict).toHaveBeenCalledWith(
      'ほかの担当者が先に状態を変えました',
      '最新の状態を確かめてから、もう一度操作してください',
    ),
  )
  expect(onConflict).toHaveBeenCalledTimes(1)
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  expect(screen.getByLabelText('担当者名')).toHaveValue(STAFF)
  expect(screen.getByLabelText('差し戻しの理由')).toHaveValue(REASON)
})

test('「差し戻しを確定する」を押したら、送る前に外に知らせる（前の 409 のメッセージを消してもらう）', async () => {
  const user = userEvent.setup()
  const onSubmit = vi.fn()
  correctMock.mockImplementation(async () => {
    // 送る時点で、すでに知らせている
    expect(onSubmit).toHaveBeenCalledTimes(1)
    return { kind: 'unexpectedError' }
  })
  render(
    <CorrectionForm
      detail={detailIn('APPROVED')}
      onChanged={vi.fn()}
      onConflict={vi.fn()}
      onSubmit={onSubmit}
    />,
  )

  await fillAndAsk(user)
  expect(onSubmit).not.toHaveBeenCalled()
  await user.click(screen.getByRole('button', { name: '差し戻しを確定する' }))

  await screen.findByRole('alert')
  expect(correctMock).toHaveBeenCalledTimes(1)
})

// (7) 予期しないエラー

test('予期しないエラーのとき、メッセージを出す', async () => {
  const user = userEvent.setup()
  correctMock.mockResolvedValue({ kind: 'unexpectedError' })
  renderForm()

  await fillAndAsk(user)
  await user.click(screen.getByRole('button', { name: '差し戻しを確定する' }))

  expect(await screen.findByRole('alert')).toHaveTextContent(
    '状態を変えられませんでした。もう一度お試しください',
  )
})

// (8) 入力のチェックはサーバーだけ（research.md R1）

test('空のままでも、確認のあと API に空の文字列で送る', async () => {
  const user = userEvent.setup()
  correctMock.mockResolvedValue({ kind: 'unexpectedError' })
  renderForm()

  await fillAndAsk(user, '', '')
  await user.click(screen.getByRole('button', { name: '差し戻しを確定する' }))

  expect(correctMock).toHaveBeenCalledWith('A00000001', {
    staffName: '',
    correctionReason: '',
    version: '2',
  })
})
