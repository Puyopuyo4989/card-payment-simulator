import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test, vi } from 'vitest'
import RegistrationComplete from './RegistrationComplete'
import { changeStatus, getDetail, register } from './api'

vi.mock('./api', () => ({
  register: vi.fn(),
  list: vi.fn(),
  getDetail: vi.fn(),
  changeStatus: vi.fn(),
}))

/** 登録の直後の画面（FR-025、research.md R16-4）。申込番号は架空のもの */
function renderComplete() {
  const handlers = {
    onRegisterAnother: vi.fn(),
    onShowDetail: vi.fn(),
    onBackToList: vi.fn(),
  }
  render(<RegistrationComplete applicationNumber="A00000001" {...handlers} />)
  return handlers
}

beforeEach(() => {
  vi.mocked(register).mockReset()
  vi.mocked(getDetail).mockReset()
  vi.mocked(changeStatus).mockReset()
})

test('「申込を登録しました」を role="status" で出し、そこにフォーカスを移す', () => {
  renderComplete()

  const status = screen.getByRole('status')
  expect(status).toHaveTextContent('申込を登録しました')
  expect(status).toHaveAttribute('tabindex', '-1')
  expect(status).toHaveFocus()
})

test('登録した申込の申込番号を出す', () => {
  renderComplete()

  expect(screen.getByText('申込番号 A00000001')).toBeInTheDocument()
})

test('「続けて登録する」で、もう一度登録することを伝える', async () => {
  const user = userEvent.setup()
  const handlers = renderComplete()

  await user.click(screen.getByRole('button', { name: '続けて登録する' }))

  expect(handlers.onRegisterAnother).toHaveBeenCalledTimes(1)
  expect(handlers.onShowDetail).not.toHaveBeenCalled()
  expect(handlers.onBackToList).not.toHaveBeenCalled()
})

test('「申込詳細を見る」で、登録した申込番号の詳細を見ることを伝える', async () => {
  const user = userEvent.setup()
  const handlers = renderComplete()

  await user.click(screen.getByRole('button', { name: '申込詳細を見る' }))

  expect(handlers.onShowDetail).toHaveBeenCalledTimes(1)
  expect(handlers.onShowDetail).toHaveBeenCalledWith('A00000001')
  expect(handlers.onRegisterAnother).not.toHaveBeenCalled()
  expect(handlers.onBackToList).not.toHaveBeenCalled()
})

test('「一覧に戻る」で、一覧に戻ることを伝える', async () => {
  const user = userEvent.setup()
  const handlers = renderComplete()

  await user.click(screen.getByRole('button', { name: '一覧に戻る' }))

  expect(handlers.onBackToList).toHaveBeenCalledTimes(1)
  expect(handlers.onRegisterAnother).not.toHaveBeenCalled()
  expect(handlers.onShowDetail).not.toHaveBeenCalled()
})

test('状態を変える操作を出さず、API も呼ばない（登録の確定に要る操作と誤解させない）', () => {
  renderComplete()

  expect(
    screen.getAllByRole('button').map((button) => button.textContent),
  ).toEqual(['続けて登録する', '申込詳細を見る', '一覧に戻る'])
  expect(
    screen.queryByRole('button', { name: '審査中にする' }),
  ).not.toBeInTheDocument()
  expect(
    screen.queryByRole('button', { name: '決定する' }),
  ).not.toBeInTheDocument()
  expect(
    screen.queryByRole('textbox', { name: '担当者名' }),
  ).not.toBeInTheDocument()
  expect(register).not.toHaveBeenCalled()
  expect(getDetail).not.toHaveBeenCalled()
  expect(changeStatus).not.toHaveBeenCalled()
})
