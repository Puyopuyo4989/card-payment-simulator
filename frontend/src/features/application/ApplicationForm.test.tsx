import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test, vi } from 'vitest'
import ApplicationForm from './ApplicationForm'
import { register } from './api'
import type { ApplicationDetail } from './types'

vi.mock('./api', () => ({ register: vi.fn() }))

const registerMock = vi.mocked(register)

// 値はすべて架空のもの
const registered: ApplicationDetail = {
  applicationNumber: 'A00000001',
  nameKanji: 'テスト 太郎',
  nameKana: 'テスト　タロウ',
  birthDate: '1990-04-01',
  annualIncome: 450,
  employerName: 'テスト株式会社',
  phoneNumber: '0000000000',
  desiredCreditLimit: 80,
  otherMonthlyRepayment: 20000,
  yearsOfService: 3,
  status: 'APPLIED',
  appliedAt: '2026-11-25T01:30:00Z',
  updatedAt: '2026-11-25T01:30:00Z',
  version: 0,
  history: [],
}

beforeEach(() => {
  registerMock.mockReset()
})

const LABELS = [
  '氏名（漢字）',
  '氏名（カナ）',
  '生年月日',
  '年収（万円）',
  '勤務先名',
  '電話番号',
] as const

test('6項目の入力欄がラベルで探せる', () => {
  render(<ApplicationForm onRegistered={vi.fn()} />)

  for (const label of LABELS) {
    expect(screen.getByLabelText(label)).toBeInTheDocument()
  }
  expect(screen.getByLabelText('生年月日')).toHaveAttribute('type', 'date')
  expect(screen.getByLabelText('年収（万円）')).toHaveAttribute(
    'inputmode',
    'numeric',
  )
  expect(screen.getByLabelText('電話番号')).toHaveAttribute(
    'inputmode',
    'numeric',
  )
})

test('ダミーの情報だけを入力するよう注意書きがある', () => {
  render(<ApplicationForm onRegistered={vi.fn()} />)

  expect(
    screen.getByText(
      'ダミーの情報だけを入力してください。本物の氏名・電話番号などは入力しないでください',
    ),
  ).toHaveClass('notice')
})

test('カード番号の入力欄はない', () => {
  render(<ApplicationForm onRegistered={vi.fn()} />)

  expect(screen.queryByLabelText(/カード/)).not.toBeInTheDocument()
  // 入力欄は9つだけ（006 で、目安に使う3項目を足した。006 spec FR-006）
  expect(document.querySelectorAll('input, select, textarea')).toHaveLength(9)
})

test('入力の例には実在しない値だけを使う', () => {
  render(<ApplicationForm onRegistered={vi.fn()} />)

  expect(screen.getByLabelText('氏名（漢字）')).toHaveAttribute(
    'placeholder',
    '例：見本 花子',
  )
  expect(screen.getByLabelText('氏名（カナ）')).toHaveAttribute(
    'placeholder',
    '例：ミホン　ハナコ',
  )
  expect(screen.getByLabelText('電話番号')).toHaveAttribute(
    'placeholder',
    '例：0000000000',
  )
})

async function fillAll(user: ReturnType<typeof userEvent.setup>) {
  await user.type(screen.getByLabelText('氏名（漢字）'), 'テスト 太郎')
  await user.type(screen.getByLabelText('氏名（カナ）'), 'テスト　タロウ')
  await user.type(screen.getByLabelText('生年月日'), '1990-04-01')
  await user.type(screen.getByLabelText('年収（万円）'), '450')
  await user.type(screen.getByLabelText('希望する利用枠（万円）'), '80')
  await user.type(
    screen.getByLabelText('ほかの借入の毎月の返済額（円）'),
    '20000',
  )
  await user.type(screen.getByLabelText('勤続年数（年）'), '3')
  await user.type(screen.getByLabelText('勤務先名'), 'テスト株式会社')
  await user.type(screen.getByLabelText('電話番号'), '0000000000')
}

test('入力したままの文字列で登録し、成功したら申込番号を伝える', async () => {
  const user = userEvent.setup()
  const onRegistered = vi.fn()
  registerMock.mockResolvedValue({ kind: 'success', result: registered })
  render(<ApplicationForm onRegistered={onRegistered} />)

  await fillAll(user)
  await user.click(screen.getByRole('button', { name: '登録する' }))

  expect(registerMock).toHaveBeenCalledWith({
    nameKanji: 'テスト 太郎',
    nameKana: 'テスト　タロウ',
    birthDate: '1990-04-01',
    annualIncome: '450',
    employerName: 'テスト株式会社',
    phoneNumber: '0000000000',
    desiredCreditLimit: '80',
    otherMonthlyRepayment: '20000',
    yearsOfService: '3',
  })
  expect(onRegistered).toHaveBeenCalledWith('A00000001')
})

// 006 の3項目（006 spec FR-006、research.md R7、tasks T019）
const GUIDE_LABELS = [
  '希望する利用枠（万円）',
  'ほかの借入の毎月の返済額（円）',
  '勤続年数（年）',
] as const

test('年収のあと、勤務先名の前に、目安に使う3項目の欄がこの順にあり、必須で数字の入力にする', () => {
  render(<ApplicationForm onRegistered={vi.fn()} />)

  const order = ['年収（万円）', ...GUIDE_LABELS, '勤務先名'].map((label) =>
    screen.getByRole('textbox', { name: label }),
  )
  for (let i = 1; i < order.length; i++) {
    expect(
      order[i - 1].compareDocumentPosition(order[i]) &
        Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy()
  }
  for (const label of GUIDE_LABELS) {
    const input = screen.getByRole('textbox', { name: label })
    expect(input).toBeRequired()
    expect(input).toHaveAttribute('inputmode', 'numeric')
    // 「*」は読み上げず、ラベルの外に置く（今の6項目と同じ作り）
    const mark = screen.getByText(label, {
      selector: 'label',
    }).nextElementSibling
    expect(mark).toHaveAttribute('aria-hidden', 'true')
    expect(mark?.textContent).toBe('*')
  }
})

test('ほかの借入の毎月の返済額の欄に、借入がないときは 0 と入力する手がかりを出す', () => {
  render(<ApplicationForm onRegistered={vi.fn()} />)

  // 空のまま送ってエラーで初めて知ることがないよう、入力の前に見せる（2026-12-17 にユーザーが決定）
  expect(
    screen.getByRole('textbox', { name: 'ほかの借入の毎月の返済額（円）' }),
  ).toHaveAttribute('placeholder', '借入がないときは 0 と入力')
})

test('長い項目名は、言葉の切れ目でだけ折り返せる（001 FR-023）', () => {
  render(<ApplicationForm onRegistered={vi.fn()} />)

  // 狭い画面では、<wbr> の位置でだけ折り返す（index.css の .form-field の項目名）。名前（読み上げ）は変わらない
  expect(
    screen.getByText('希望する利用枠（万円）', { selector: 'label' }).innerHTML,
  ).toBe('希望する<wbr>利用枠<wbr>（万円）')
  expect(
    screen.getByText('ほかの借入の毎月の返済額（円）', { selector: 'label' })
      .innerHTML,
  ).toBe('ほかの<wbr>借入の<wbr>毎月の<wbr>返済額<wbr>（円）')
})

test('3項目は、入力したままの文字列で登録に渡す', async () => {
  const user = userEvent.setup()
  registerMock.mockReturnValue(new Promise(() => {}))
  render(<ApplicationForm onRegistered={vi.fn()} />)

  await user.type(screen.getByLabelText('希望する利用枠（万円）'), '０８０')
  await user.type(
    screen.getByLabelText('ほかの借入の毎月の返済額（円）'),
    '20,000',
  )
  await user.type(screen.getByLabelText('勤続年数（年）'), ' 3 ')
  await user.click(screen.getByRole('button', { name: '登録する' }))

  expect(registerMock).toHaveBeenCalledWith(
    expect.objectContaining({
      desiredCreditLimit: '０８０',
      otherMonthlyRepayment: '20,000',
      yearsOfService: ' 3 ',
    }),
  )
})

test('3項目の入力エラーは、それぞれの欄の下に出して、欄と結び付ける', async () => {
  const user = userEvent.setup()
  const messages = {
    desiredCreditLimit:
      '希望する利用枠は1万円以上999万円以下で入力してください',
    otherMonthlyRepayment:
      'ほかの借入の毎月の返済額は0円以上9,999,999円以下で入力してください',
    yearsOfService: '勤続年数は0年以上80年以下で入力してください',
  } as const
  registerMock.mockResolvedValue({
    kind: 'inputError',
    errors: Object.entries(messages).map(([field, message]) => ({
      field: field as keyof typeof messages,
      message,
    })),
  })
  render(<ApplicationForm onRegistered={vi.fn()} />)

  await user.click(screen.getByRole('button', { name: '登録する' }))

  const alerts = await screen.findAllByRole('alert')
  expect(alerts.map((alert) => alert.textContent)).toEqual(
    Object.values(messages),
  )
  GUIDE_LABELS.forEach((label, i) => {
    const input = screen.getByRole('textbox', { name: label })
    expect(input).toHaveAttribute('aria-invalid', 'true')
    expect(input).toHaveAccessibleDescription(Object.values(messages)[i])
  })
})

test('登録しても、ブラウザ標準の送信（画面の読み込み直し）はしない', async () => {
  const user = userEvent.setup()
  const onRegistered = vi.fn()
  registerMock.mockResolvedValue({ kind: 'success', result: registered })
  render(<ApplicationForm onRegistered={onRegistered} />)
  // document で受けると、React が処理したあとの submit を見られる
  const submitted: Event[] = []
  const record = (event: Event) => submitted.push(event)
  document.addEventListener('submit', record)

  try {
    await user.click(screen.getByRole('button', { name: '登録する' }))
  } finally {
    document.removeEventListener('submit', record)
  }

  expect(submitted).toHaveLength(1)
  expect(submitted[0].defaultPrevented).toBe(true)
  expect(onRegistered).toHaveBeenCalledWith('A00000001')
})

test('入力エラーのとき、各項目の入力欄のすぐ下にメッセージを出す', async () => {
  const user = userEvent.setup()
  const onRegistered = vi.fn()
  registerMock.mockResolvedValue({
    kind: 'inputError',
    errors: [
      { field: 'nameKanji', message: '氏名（漢字）を入力してください' },
      {
        field: 'annualIncome',
        message: '年収は0万円以上9,999万円以下で入力してください',
      },
    ],
  })
  render(<ApplicationForm onRegistered={onRegistered} />)

  await user.click(screen.getByRole('button', { name: '登録する' }))

  const alerts = await screen.findAllByRole('alert')
  expect(alerts.map((alert) => alert.textContent)).toEqual([
    '氏名（漢字）を入力してください',
    '年収は0万円以上9,999万円以下で入力してください',
  ])
  expect(screen.getByLabelText('氏名（漢字）')).toHaveAttribute(
    'aria-invalid',
    'true',
  )
  expect(screen.getByLabelText('氏名（漢字）')).toHaveAccessibleDescription(
    '氏名（漢字）を入力してください',
  )
  expect(screen.getByLabelText('年収（万円）')).toHaveAttribute(
    'aria-invalid',
    'true',
  )
  expect(screen.getByLabelText('氏名（カナ）')).not.toHaveAttribute(
    'aria-invalid',
  )
  expect(onRegistered).not.toHaveBeenCalled()
})

test('登録の実行中はボタンを押せない', async () => {
  const user = userEvent.setup()
  registerMock.mockReturnValue(new Promise(() => {}))
  render(<ApplicationForm onRegistered={vi.fn()} />)

  await user.click(screen.getByRole('button', { name: '登録する' }))

  expect(screen.getByRole('button', { name: '登録する' })).toBeDisabled()
})

test('もう一度登録するとき、前のエラーを消す', async () => {
  const user = userEvent.setup()
  registerMock.mockResolvedValueOnce({
    kind: 'inputError',
    errors: [{ field: 'nameKanji', message: '氏名（漢字）を入力してください' }],
  })
  registerMock.mockReturnValueOnce(new Promise(() => {}))
  render(<ApplicationForm onRegistered={vi.fn()} />)

  await user.click(screen.getByRole('button', { name: '登録する' }))
  await screen.findByRole('alert')
  await user.click(screen.getByRole('button', { name: '登録する' }))

  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
})

// FR-026（2026-11-30 のペアレビューの指摘）。見た目の「*」ではなく、名前と必須であることで確かめる（research.md R16-5）
const TEXT_LABELS = [
  '氏名（漢字）',
  '氏名（カナ）',
  '年収（万円）',
  '勤務先名',
  '電話番号',
] as const

test('6項目とも必須で、名前には「*」も「必須」も入らない', () => {
  render(<ApplicationForm onRegistered={vi.fn()} />)

  for (const name of TEXT_LABELS) {
    expect(screen.getByRole('textbox', { name })).toBeRequired()
  }
  // 生年月日（type="date"）は役割がないので getByRole で探せない。名前は一字一句で確かめる
  const birthDate = screen.getByLabelText(/^生年月日/)
  expect(birthDate).toHaveAccessibleName('生年月日')
  expect(birthDate).toBeRequired()
})

test('必須は aria-required で示し、required 属性は付けない（ブラウザに登録を止めさせない）', () => {
  render(<ApplicationForm onRegistered={vi.fn()} />)

  for (const input of document.querySelectorAll('input')) {
    expect(input).not.toHaveAttribute('required')
  }
})

test('6項目の「*」は読み上げず、ラベルの外にある', () => {
  render(<ApplicationForm onRegistered={vi.fn()} />)

  for (const label of LABELS) {
    const labelElement = screen.getByText(label, { selector: 'label' })
    expect(labelElement).toHaveTextContent(label, {
      normalizeWhitespace: false,
    })
    expect(labelElement.textContent).toBe(label)
    const mark = labelElement.nextElementSibling
    expect(mark).toHaveAttribute('aria-hidden', 'true')
    expect(mark?.textContent).toBe('*')
    expect(mark?.closest('label')).toBeNull()
  }
})

test('「* は必須項目です」を、注意書きのあと、最初の入力欄より前に出す', () => {
  render(<ApplicationForm onRegistered={vi.fn()} />)

  const note = screen.getByText('* は必須項目です')
  const notice = screen.getByText(/^ダミーの情報だけを入力してください/)
  const firstInput = screen.getByRole('textbox', { name: '氏名（漢字）' })
  expect(
    notice.compareDocumentPosition(note) & Node.DOCUMENT_POSITION_FOLLOWING,
  ).toBeTruthy()
  expect(
    note.compareDocumentPosition(firstInput) & Node.DOCUMENT_POSITION_FOLLOWING,
  ).toBeTruthy()
})

test('6項目を空のまま登録しても、ブラウザに止められず空の文字列で送る', async () => {
  const user = userEvent.setup()
  registerMock.mockReturnValue(new Promise(() => {}))
  render(<ApplicationForm onRegistered={vi.fn()} />)

  await user.click(screen.getByRole('button', { name: '登録する' }))

  expect(registerMock).toHaveBeenCalledWith({
    nameKanji: '',
    nameKana: '',
    birthDate: '',
    annualIncome: '',
    employerName: '',
    phoneNumber: '',
    desiredCreditLimit: '',
    otherMonthlyRepayment: '',
    yearsOfService: '',
  })
})

test('予期しないエラーのとき、メッセージを出す', async () => {
  const user = userEvent.setup()
  const onRegistered = vi.fn()
  registerMock.mockResolvedValue({ kind: 'unexpectedError' })
  render(<ApplicationForm onRegistered={onRegistered} />)

  await user.click(screen.getByRole('button', { name: '登録する' }))

  expect(await screen.findByRole('alert')).toHaveTextContent(
    '登録できませんでした。もう一度お試しください',
  )
  expect(onRegistered).not.toHaveBeenCalled()
})
