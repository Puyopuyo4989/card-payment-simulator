import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test, vi } from 'vitest'
import ApplicationPage from './ApplicationPage'
import { getDetail, list, register } from './api'
import type { ApplicationDetail } from './types'

vi.mock('./api', () => ({
  register: vi.fn(),
  list: vi.fn(),
  getDetail: vi.fn(),
  changeStatus: vi.fn(),
}))

// 値はすべて架空のもの
const registered: ApplicationDetail = {
  applicationNumber: 'A00000001',
  nameKanji: 'テスト 太郎',
  nameKana: 'テスト　タロウ',
  birthDate: '1990-04-01',
  annualIncome: 450,
  employerName: 'テスト株式会社',
  phoneNumber: '0000000000',
  status: 'APPLIED',
  appliedAt: '2026-11-25T01:30:00Z',
  updatedAt: '2026-11-25T01:30:00Z',
  version: 0,
  history: [],
}

beforeEach(() => {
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
