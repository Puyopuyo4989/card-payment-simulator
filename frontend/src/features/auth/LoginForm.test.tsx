import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, test, vi } from 'vitest'
import LoginForm from './LoginForm'
import { login } from './api'
import type { LoginOutcome } from './types'

vi.mock('./api', () => ({ login: vi.fn() }))

const loginMock = vi.mocked(login)

// ログインの画面（004 spec US1、contracts/auth-api.md 1、tasks T023）。値はすべてテストの中だけで使う架空のもの
const staff = { loginId: 'test-staff-a', staffName: 'テスト 担当A' }
const PASSWORD = 'test-password-0001'

afterEach(() => {
  loginMock.mockReset()
})

function renderForm({
  onLoggedIn = vi.fn(),
  expired = false,
}: { onLoggedIn?: () => void; expired?: boolean } = {}) {
  render(<LoginForm onLoggedIn={onLoggedIn} expired={expired} />)
  return { onLoggedIn }
}

async function fillAndSubmit(loginId: string, password: string) {
  const user = userEvent.setup()
  if (loginId) {
    await user.type(screen.getByLabelText('ログインID'), loginId)
  }
  if (password) {
    await user.type(screen.getByLabelText('パスワード'), password)
  }
  await user.click(screen.getByRole('button', { name: 'ログイン' }))
}

test('送っても、ブラウザ標準の送信（画面の読み込み直し）はしない', async () => {
  loginMock.mockResolvedValue({ kind: 'success', staff })
  const { onLoggedIn } = renderForm()
  // document で受けると、React が処理したあとの submit を見られる
  const submitted: Event[] = []
  const record = (event: Event) => submitted.push(event)
  document.addEventListener('submit', record)

  try {
    await fillAndSubmit('test-staff-a', PASSWORD)
  } finally {
    document.removeEventListener('submit', record)
  }

  expect(submitted).toHaveLength(1)
  expect(submitted[0].defaultPrevented).toBe(true)
  await waitFor(() => expect(onLoggedIn).toHaveBeenCalledWith(staff))
})

test('ログインIDとパスワードの入力欄とログインのボタンがあり、必須の印はない', () => {
  renderForm()

  const loginId = screen.getByLabelText('ログインID')
  const password = screen.getByLabelText('パスワード')
  expect(loginId).toHaveAttribute('autocomplete', 'username')
  expect(password).toHaveAttribute('type', 'password')
  expect(password).toHaveAttribute('autocomplete', 'current-password')
  expect(screen.getByRole('button', { name: 'ログイン' })).toBeInTheDocument()
  expect(screen.queryByText(/\*/)).not.toBeInTheDocument()
  expect(screen.queryByText(/必須項目/)).not.toBeInTheDocument()
})

test('送ると入力した値で login を呼び、成功したら担当者を渡す', async () => {
  loginMock.mockResolvedValue({ kind: 'success', staff })
  const { onLoggedIn } = renderForm()

  await fillAndSubmit('test-staff-a', PASSWORD)

  expect(loginMock).toHaveBeenCalledWith('test-staff-a', PASSWORD)
  await waitFor(() => expect(onLoggedIn).toHaveBeenCalledWith(staff))
})

test('400 の入力の誤りを、それぞれの欄の下に出す', async () => {
  loginMock.mockResolvedValue({
    kind: 'inputError',
    errors: [
      { field: 'loginId', message: 'ログインIDを入力してください' },
      { field: 'password', message: 'パスワードを入力してください' },
    ],
  })
  renderForm()

  await fillAndSubmit('', '')

  expect(
    await screen.findByText('ログインIDを入力してください'),
  ).toBeInTheDocument()
  expect(screen.getByText('パスワードを入力してください')).toBeInTheDocument()
  expect(screen.getByLabelText('ログインID')).toHaveAttribute(
    'aria-invalid',
    'true',
  )
  expect(screen.getByLabelText('パスワード')).toHaveAttribute(
    'aria-describedby',
    'password-error',
  )
})

test('401 の title を出し、パスワードの欄を空にする', async () => {
  loginMock.mockResolvedValue({
    kind: 'loginFailed',
    title: 'ログインIDまたはパスワードが正しくありません',
  })
  const { onLoggedIn } = renderForm()

  await fillAndSubmit('test-staff-a', 'wrong-password-01')

  expect(
    await screen.findByText('ログインIDまたはパスワードが正しくありません'),
  ).toBeInTheDocument()
  expect(screen.getByLabelText('パスワード')).toHaveValue('')
  expect(screen.getByLabelText('ログインID')).toHaveValue('test-staff-a')
  expect(onLoggedIn).not.toHaveBeenCalled()
})

test('予期しないエラーのときは、もう一度試すよう出す', async () => {
  loginMock.mockResolvedValue({ kind: 'unexpectedError' })
  renderForm()

  await fillAndSubmit('test-staff-a', PASSWORD)

  expect(
    await screen.findByText('ログインできませんでした。もう一度お試しください'),
  ).toBeInTheDocument()
})

test('期限切れのときは、フォームの上に期限が切れたことを出す', () => {
  renderForm({ expired: true })

  expect(
    screen.getByText(
      'ログインの期限が切れました。もう一度ログインしてください',
    ),
  ).toBeInTheDocument()
})

test('期限切れでないときは、期限の文を出さない', () => {
  renderForm()

  expect(screen.queryByText(/期限が切れました/)).not.toBeInTheDocument()
})

test('送っているあいだは、ボタンを押せない', async () => {
  let resolve: (outcome: LoginOutcome) => void = () => {}
  loginMock.mockReturnValue(
    new Promise((r) => {
      resolve = r
    }),
  )
  renderForm()

  await fillAndSubmit('test-staff-a', PASSWORD)

  expect(screen.getByRole('button', { name: 'ログイン' })).toBeDisabled()
  resolve({ kind: 'success', staff })
  await waitFor(() =>
    expect(screen.getByRole('button', { name: 'ログイン' })).toBeEnabled(),
  )
})
