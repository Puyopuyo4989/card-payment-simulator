import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test, vi } from 'vitest'
import StatusChangeForm from './StatusChangeForm'
import { changeStatus } from './api'
import type { ApplicationDetail, ApplicationStatus } from './types'

vi.mock('./api', () => ({ changeStatus: vi.fn(), correct: vi.fn() }))

const changeStatusMock = vi.mocked(changeStatus)

// 値はすべて架空のもの
function detailIn(status: ApplicationStatus, version = 1): ApplicationDetail {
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
    updatedAt: '2026-11-25T02:00:00Z',
    version,
    history: [],
  }
}

function renderForm(
  status: ApplicationStatus,
  {
    onChanged = vi.fn(),
    onConflict = vi.fn(),
    version = 1,
  }: { onChanged?: () => void; onConflict?: () => void; version?: number } = {},
) {
  return render(
    <StatusChangeForm
      detail={detailIn(status, version)}
      onChanged={onChanged}
      onConflict={onConflict}
    />,
  )
}

const NO_DECISION = '承認か否決を選んでください'

beforeEach(() => {
  changeStatusMock.mockReset()
})

// 申込のとき（「審査中にする」は取り消せる段階なので、1回で変える）

test('申込のときは「審査中にする」だけを出し、承認・否決の選択と否決の理由の欄は出さない', () => {
  renderForm('APPLIED')

  expect(
    screen.getAllByRole('button').map((button) => button.textContent),
  ).toEqual(['審査中にする'])
  expect(screen.getByLabelText('担当者名')).toBeInTheDocument()
  expect(screen.queryByRole('radio')).not.toBeInTheDocument()
  expect(screen.queryByLabelText('否決の理由')).not.toBeInTheDocument()
})

test('「審査中にする」は否決の理由を空で送る', async () => {
  const user = userEvent.setup()
  changeStatusMock.mockReturnValue(new Promise(() => {}))
  renderForm('APPLIED', { version: 0 })

  await user.type(screen.getByLabelText('担当者名'), 'テスト 担当A')
  await user.click(screen.getByRole('button', { name: '審査中にする' }))

  expect(changeStatusMock).toHaveBeenCalledWith('A00000001', {
    toStatus: 'UNDER_REVIEW',
    staffName: 'テスト 担当A',
    rejectionReason: '',
    version: '0',
  })
})

// 審査中のとき（T081：取り消せない承認・否決は、選んでから「決定する」の2段階）

test('審査中のときは「承認」「否決」を選ぶ欄と「決定する」だけを出し、最初はどちらも選ばない', () => {
  renderForm('UNDER_REVIEW')

  const group = screen.getByRole('group', { name: '審査の結果' })
  expect(group).toBeInTheDocument()
  expect(
    screen.getAllByRole('radio').map((radio) => radio.getAttribute('value')),
  ).toEqual(['APPROVED', 'REJECTED'])
  expect(screen.getByRole('radio', { name: '承認' })).not.toBeChecked()
  expect(screen.getByRole('radio', { name: '否決' })).not.toBeChecked()
  expect(
    screen.getAllByRole('button').map((button) => button.textContent),
  ).toEqual(['決定する'])
  expect(screen.getByLabelText('担当者名')).toBeInTheDocument()
})

test('否決の理由の欄は「否決」を選んだときだけ出し、複数行の入力欄（textarea）', async () => {
  const user = userEvent.setup()
  renderForm('UNDER_REVIEW')

  expect(screen.queryByLabelText('否決の理由')).not.toBeInTheDocument()
  await user.click(screen.getByRole('radio', { name: '承認' }))
  expect(screen.queryByLabelText('否決の理由')).not.toBeInTheDocument()

  await user.click(screen.getByRole('radio', { name: '否決' }))

  const reason = screen.getByRole('textbox', { name: '否決の理由' })
  expect(reason.tagName).toBe('TEXTAREA')
})

test('選ぶだけでは送らない', async () => {
  const user = userEvent.setup()
  renderForm('UNDER_REVIEW')

  await user.click(screen.getByRole('radio', { name: '承認' }))
  await user.click(screen.getByRole('radio', { name: '否決' }))

  expect(changeStatusMock).not.toHaveBeenCalled()
})

// 何も選ばないときも API に送り、サーバーの入力チェックの誤りを一度に出す（登録の FR-003 と同じ）
const NOTHING_ENTERED = [
  { field: 'toStatus', message: '変更後の状態を指定してください' },
  { field: 'staffName', message: '担当者名を入力してください' },
] as const

test('何も入力せずに「決定する」を押すと、審査の結果と担当者名の誤りを一度に、それぞれの欄の下に出す', async () => {
  const user = userEvent.setup()
  changeStatusMock.mockResolvedValue({
    kind: 'inputError',
    errors: [...NOTHING_ENTERED],
  })
  renderForm('UNDER_REVIEW', { version: 2 })

  await user.click(screen.getByRole('button', { name: '決定する' }))

  expect(changeStatusMock).toHaveBeenCalledWith('A00000001', {
    toStatus: '',
    staffName: '',
    rejectionReason: '',
    version: '2',
  })
  expect(
    (await screen.findAllByRole('alert')).map((alert) => alert.textContent),
    // 画面の上から順（担当者名の欄 → 審査の結果の欄）
  ).toEqual(['担当者名を入力してください', NO_DECISION])
  const group = screen.getByRole('group', { name: '審査の結果' })
  expect(group).toContainElement(screen.getByText(NO_DECISION))
  expect(group).toHaveAccessibleDescription(NO_DECISION)
  expect(screen.getByLabelText('担当者名')).toHaveAccessibleDescription(
    '担当者名を入力してください',
  )
})

test('「否決」を選んで何も入力せずに「決定する」を押すと、担当者名と否決の理由の誤りを一度に出す', async () => {
  const user = userEvent.setup()
  changeStatusMock.mockResolvedValue({
    kind: 'inputError',
    errors: [
      { field: 'staffName', message: '担当者名を入力してください' },
      { field: 'rejectionReason', message: '否決の理由を入力してください' },
    ],
  })
  renderForm('UNDER_REVIEW')

  await user.click(screen.getByRole('radio', { name: '否決' }))
  await user.click(screen.getByRole('button', { name: '決定する' }))

  expect(
    (await screen.findAllByRole('alert')).map((alert) => alert.textContent),
  ).toEqual(['担当者名を入力してください', '否決の理由を入力してください'])
})

test('「審査中にする」を担当者名なしで押したときも、担当者名の欄の下に誤りを出す', async () => {
  const user = userEvent.setup()
  changeStatusMock.mockResolvedValue({
    kind: 'inputError',
    errors: [{ field: 'staffName', message: '担当者名を入力してください' }],
  })
  renderForm('APPLIED')

  await user.click(screen.getByRole('button', { name: '審査中にする' }))

  expect(await screen.findByRole('alert')).toHaveTextContent(
    '担当者名を入力してください',
  )
  expect(screen.getByLabelText('担当者名')).toHaveAccessibleDescription(
    '担当者名を入力してください',
  )
})

test('審査の結果を選んだら、その欄の誤りを消し、ほかの欄の誤りは残す', async () => {
  const user = userEvent.setup()
  changeStatusMock.mockResolvedValue({
    kind: 'inputError',
    errors: [...NOTHING_ENTERED],
  })
  renderForm('UNDER_REVIEW')
  await user.click(screen.getByRole('button', { name: '決定する' }))
  await screen.findByText(NO_DECISION)

  await user.click(screen.getByRole('radio', { name: '承認' }))

  expect(screen.queryByText(NO_DECISION)).not.toBeInTheDocument()
  expect(screen.getByText('担当者名を入力してください')).toBeInTheDocument()
})

test('「否決」を選んで「決定する」を押すと、入力のままの値と、詳細の版を文字列にして送る', async () => {
  const user = userEvent.setup()
  changeStatusMock.mockReturnValue(new Promise(() => {}))
  renderForm('UNDER_REVIEW', { version: 3 })

  await user.type(screen.getByLabelText('担当者名'), ' テスト 担当B ')
  await user.click(screen.getByRole('radio', { name: '否決' }))
  await user.type(screen.getByLabelText('否決の理由'), 'テスト用の否決理由')
  await user.click(screen.getByRole('button', { name: '決定する' }))

  expect(changeStatusMock).toHaveBeenCalledWith('A00000001', {
    toStatus: 'REJECTED',
    staffName: ' テスト 担当B ',
    rejectionReason: 'テスト用の否決理由',
    version: '3',
  })
})

test('理由を入れてから「承認」に選び直したときは、見えていない理由を送らない', async () => {
  const user = userEvent.setup()
  changeStatusMock.mockReturnValue(new Promise(() => {}))
  renderForm('UNDER_REVIEW')

  await user.click(screen.getByRole('radio', { name: '否決' }))
  await user.type(screen.getByLabelText('否決の理由'), 'テスト用の否決理由')
  await user.click(screen.getByRole('radio', { name: '承認' }))
  await user.click(screen.getByRole('button', { name: '決定する' }))

  expect(changeStatusMock).toHaveBeenCalledWith(
    'A00000001',
    expect.objectContaining({ toStatus: 'APPROVED', rejectionReason: '' }),
  )
})

// 審査が終わったとき

// 2026-12-01 に変えた：状態の変更の代わりに、差し戻しの欄を出す（spec FR-027、research.md R18、tasks T121）
test.each(['APPROVED', 'REJECTED'] as const)(
  '%s のときは差し戻しの欄を出す',
  (status) => {
    renderForm(status)

    expect(screen.getByLabelText('担当者名')).toBeInTheDocument()
    expect(screen.getByLabelText('差し戻しの理由')).toBeInTheDocument()
    expect(
      screen.getAllByRole('button').map((button) => button.textContent),
    ).toEqual(['差し戻す'])
    expect(screen.queryByRole('radio')).not.toBeInTheDocument()
    expect(
      screen.queryByText('審査が終わった申込の状態は変えられません'),
    ).not.toBeInTheDocument()
  },
)

// API の結果

test('入力エラーのとき、担当者名と否決の理由の欄の下にメッセージを出す', async () => {
  const user = userEvent.setup()
  changeStatusMock.mockResolvedValue({
    kind: 'inputError',
    errors: [
      { field: 'staffName', message: '担当者名を入力してください' },
      { field: 'rejectionReason', message: '否決の理由を入力してください' },
    ],
  })
  renderForm('UNDER_REVIEW')

  await user.click(screen.getByRole('radio', { name: '否決' }))
  await user.click(screen.getByRole('button', { name: '決定する' }))

  expect(
    (await screen.findAllByRole('alert')).map((alert) => alert.textContent),
  ).toEqual(['担当者名を入力してください', '否決の理由を入力してください'])
  expect(screen.getByLabelText('担当者名')).toHaveAttribute(
    'aria-invalid',
    'true',
  )
  expect(screen.getByLabelText('担当者名')).toHaveAccessibleDescription(
    '担当者名を入力してください',
  )
  expect(screen.getByLabelText('否決の理由')).toHaveAttribute(
    'aria-invalid',
    'true',
  )
})

test('変更後の状態や版のエラーは、フォームの上に出す', async () => {
  const user = userEvent.setup()
  changeStatusMock.mockResolvedValue({
    kind: 'inputError',
    errors: [
      {
        field: 'toStatus',
        message: '承認・否決の前に、先に「審査中」にしてください',
      },
      {
        field: 'version',
        message: '画面を開き直してから、もう一度操作してください',
      },
    ],
  })
  renderForm('APPLIED')

  await user.click(screen.getByRole('button', { name: '審査中にする' }))

  expect(
    (await screen.findAllByRole('alert')).map((alert) => alert.textContent),
  ).toEqual([
    '承認・否決の前に、先に「審査中」にしてください',
    '画面を開き直してから、もう一度操作してください',
  ])
})

test('ほかの担当者とぶつかったとき、title と detail を出して知らせ、担当者名と選んだ結果は残す', async () => {
  const user = userEvent.setup()
  const onConflict = vi.fn()
  changeStatusMock.mockResolvedValue({
    kind: 'conflict',
    title: 'ほかの担当者が先に状態を変えました',
    detail: '最新の状態を確かめてから、もう一度操作してください',
  })
  renderForm('UNDER_REVIEW', { onConflict })

  await user.type(screen.getByLabelText('担当者名'), 'テスト 担当B')
  await user.click(screen.getByRole('radio', { name: '承認' }))
  await user.click(screen.getByRole('button', { name: '決定する' }))

  const alert = await screen.findByRole('alert')
  expect(alert).toHaveTextContent('ほかの担当者が先に状態を変えました')
  expect(alert).toHaveTextContent(
    '最新の状態を確かめてから、もう一度操作してください',
  )
  expect(onConflict).toHaveBeenCalledTimes(1)
  expect(screen.getByLabelText('担当者名')).toHaveValue('テスト 担当B')
  expect(screen.getByRole('radio', { name: '承認' })).toBeChecked()
})

test('予期しないエラーのとき、メッセージを出す', async () => {
  const user = userEvent.setup()
  const onChanged = vi.fn()
  changeStatusMock.mockResolvedValue({ kind: 'unexpectedError' })
  renderForm('APPLIED', { onChanged })

  await user.click(screen.getByRole('button', { name: '審査中にする' }))

  expect(await screen.findByRole('alert')).toHaveTextContent(
    '状態を変えられませんでした。もう一度お試しください',
  )
  expect(onChanged).not.toHaveBeenCalled()
})

test('成功したら変更後の詳細を渡し、担当者名・選んだ結果・否決の理由を空にする', async () => {
  const user = userEvent.setup()
  const onChanged = vi.fn()
  const changed = detailIn('REJECTED', 2)
  changeStatusMock.mockResolvedValue({ kind: 'success', result: changed })
  const { rerender } = renderForm('UNDER_REVIEW', { onChanged })

  await user.type(screen.getByLabelText('担当者名'), 'テスト 担当B')
  await user.click(screen.getByRole('radio', { name: '否決' }))
  await user.type(screen.getByLabelText('否決の理由'), 'テスト用の否決理由')
  await user.click(screen.getByRole('button', { name: '決定する' }))

  expect(onChanged).toHaveBeenCalledWith(changed)
  expect(screen.getByLabelText('担当者名')).toHaveValue('')
  expect(screen.getByRole('radio', { name: '否決' })).not.toBeChecked()
  // 選び直したときも、前の理由は残っていない
  await user.click(screen.getByRole('radio', { name: '否決' }))
  expect(screen.getByLabelText('否決の理由')).toHaveValue('')
  rerender(
    <StatusChangeForm
      detail={changed}
      onChanged={onChanged}
      onConflict={vi.fn()}
    />,
  )
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
})

// T085：成功したら「○○に変更しました」を出し、そこにフォーカスを移す
test.each([
  ['APPLIED', '審査中にする', null, 'UNDER_REVIEW', '審査中に変更しました'],
  ['UNDER_REVIEW', '決定する', '承認', 'APPROVED', '承認に変更しました'],
  ['UNDER_REVIEW', '決定する', '否決', 'REJECTED', '否決に変更しました'],
] as const)(
  '%s から「%s」（%s）が成功したら、role="status" で知らせ、そこにフォーカスを移す',
  async (from, button, decision, to, message) => {
    const user = userEvent.setup()
    const changed = detailIn(to, 2)
    changeStatusMock.mockResolvedValue({ kind: 'success', result: changed })
    const { rerender } = renderForm(from)

    if (decision) {
      await user.click(screen.getByRole('radio', { name: decision }))
    }
    await user.click(screen.getByRole('button', { name: button }))
    // 親（ApplicationDetail）が変更後の詳細を渡し直したあと
    rerender(
      <StatusChangeForm
        detail={changed}
        onChanged={vi.fn()}
        onConflict={vi.fn()}
      />,
    )

    const status = await screen.findByRole('status')
    expect(status).toHaveTextContent(message)
    // フォーカスは useEffect で移すので、知らせが出たあとの別のタスクで動くことがある。
    // 出た直後に確かめると、CI のような遅い環境でまれに落ちるので、移るまで待つ
    await waitFor(() => expect(status).toHaveFocus())
  },
)

test('もう一度押すとき、前の成功のメッセージを消す', async () => {
  const user = userEvent.setup()
  const changed = detailIn('UNDER_REVIEW', 1)
  changeStatusMock.mockResolvedValueOnce({ kind: 'success', result: changed })
  changeStatusMock.mockReturnValueOnce(new Promise(() => {}))
  const { rerender } = renderForm('APPLIED')
  await user.click(screen.getByRole('button', { name: '審査中にする' }))
  rerender(
    <StatusChangeForm
      detail={changed}
      onChanged={vi.fn()}
      onConflict={vi.fn()}
    />,
  )
  await screen.findByRole('status')

  await user.click(screen.getByRole('radio', { name: '承認' }))
  await user.click(screen.getByRole('button', { name: '決定する' }))

  expect(screen.queryByRole('status')).not.toBeInTheDocument()
})

test('実行中は「決定する」を押せない', async () => {
  const user = userEvent.setup()
  changeStatusMock.mockReturnValue(new Promise(() => {}))
  renderForm('UNDER_REVIEW')

  await user.click(screen.getByRole('radio', { name: '承認' }))
  await user.click(screen.getByRole('button', { name: '決定する' }))

  expect(screen.getByRole('button', { name: '決定する' })).toBeDisabled()
})

test('もう一度押すとき、前のメッセージを消す', async () => {
  const user = userEvent.setup()
  changeStatusMock.mockResolvedValueOnce({
    kind: 'conflict',
    title: 'ほかの担当者が先に状態を変えました',
    detail: '最新の状態を確かめてから、もう一度操作してください',
  })
  changeStatusMock.mockReturnValueOnce(new Promise(() => {}))
  renderForm('UNDER_REVIEW')

  await user.click(screen.getByRole('radio', { name: '承認' }))
  await user.click(screen.getByRole('button', { name: '決定する' }))
  await screen.findByRole('alert')
  await user.click(screen.getByRole('button', { name: '決定する' }))

  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
})

test.each([
  ['APPLIED', '審査中にする', null],
  ['UNDER_REVIEW', '決定する', '否決'],
] as const)(
  '%s で「%s」のあと入力エラーが返ったら、フォーカスを押したボタンに戻す',
  async (status, label, decision) => {
    const user = userEvent.setup()
    let respond!: (outcome: Awaited<ReturnType<typeof changeStatus>>) => void
    changeStatusMock.mockReturnValueOnce(
      new Promise((resolve) => {
        respond = resolve
      }),
    )
    renderForm(status)

    if (decision) {
      await user.click(screen.getByRole('radio', { name: decision }))
    }
    await user.click(screen.getByRole('button', { name: label }))
    const button = screen.getByRole('button', { name: label })
    // ブラウザーは押せなくなったボタンからフォーカスを外すが、jsdom は外さないので、ここで外す
    button.blur()
    expect(button).not.toHaveFocus()

    respond({
      kind: 'inputError',
      errors: [{ field: 'staffName', message: '担当者名を入力してください' }],
    })

    expect(await screen.findByRole('alert')).toBeInTheDocument()
    // フォーカスは useEffect（useReturnFocus）で戻すので、エラーが出たあとの別のタスクで動くことがある。
    // 出た直後に確かめると、CI のような遅い環境でまれに落ちるので、戻るまで待つ
    await waitFor(() => expect(button).toHaveFocus())
  },
)
