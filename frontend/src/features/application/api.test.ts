import { afterEach, describe, expect, test, vi } from 'vitest'
import {
  changeStatus,
  correct,
  getDetail,
  list,
  register,
  screeningGuide,
  statusCounts,
} from './api'
import type { ApplicationDetail } from './types'

// 値はすべて架空のもの
const detail: ApplicationDetail = {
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

const registration = {
  nameKanji: 'テスト 太郎',
  nameKana: 'テスト　タロウ',
  birthDate: '1990-04-01',
  annualIncome: '450',
  employerName: 'テスト株式会社',
  phoneNumber: '0000000000',
  // 006 の3項目（入力されたままの文字列）
  desiredCreditLimit: '50',
  otherMonthlyRepayment: '0',
  yearsOfService: '3',
}

// 004：担当者名は送らない（ログイン中の担当者で記録する）
const statusChange = {
  toStatus: 'UNDER_REVIEW',
  rejectionReason: '',
  version: '0',
}

afterEach(() => {
  vi.unstubAllGlobals()
})

function stubFetch(response: Response) {
  // fetch と同じ型にして、呼ばれたときの引数（URL と init）を型どおりに読めるようにする
  const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(response)
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function problem(status: number, extra: object = {}) {
  return Response.json(
    { type: 'about:blank', title: 'テスト', status, ...extra },
    { status },
  )
}

describe('呼び出し方（contracts の URL・メソッド・本文）', () => {
  test('register は9項目（006 の3項目を含む）を文字列のまま POST /api/card-applications に送る', async () => {
    const fetchMock = stubFetch(Response.json(detail, { status: 201 }))

    await register(registration)

    const [url, init] = fetchMock.mock.calls[0]
    expect(url).toBe('/api/card-applications')
    expect(init?.method).toBe('POST')
    expect(init?.headers).toEqual({ 'Content-Type': 'application/json' })
    expect(init?.body).toBe(JSON.stringify(registration))
  })

  test('list は状態を指定しないとき、パラメーターを付けずに GET する', async () => {
    const fetchMock = stubFetch(Response.json({ items: [] }))

    await list()
    await list('')

    expect(fetchMock.mock.calls.map(([url]) => url)).toEqual([
      '/api/card-applications',
      '/api/card-applications',
    ])
    expect(fetchMock.mock.calls[0][1]?.method ?? 'GET').toBe('GET')
  })

  test('list は状態を指定したとき、status を付けて GET する', async () => {
    const fetchMock = stubFetch(Response.json({ items: [] }))

    await list('UNDER_REVIEW')

    expect(fetchMock.mock.calls[0][0]).toBe(
      '/api/card-applications?status=UNDER_REVIEW',
    )
  })

  // 【Should】キーワード検索とページ分け（contracts 6）
  test('list はキーワードとページを付けて GET し、キーワードはエンコードする', async () => {
    const fetchMock = stubFetch(Response.json({ items: [] }))

    await list('APPLIED', { keyword: 'タロウ&x', page: 2 })

    expect(fetchMock.mock.calls[0][0]).toBe(
      '/api/card-applications?status=APPLIED&keyword=%E3%82%BF%E3%83%AD%E3%82%A6%26x&page=2',
    )
  })

  test('list はキーワードが空ならキーワードを付けない', async () => {
    const fetchMock = stubFetch(Response.json({ items: [] }))

    await list('', { keyword: '', page: 1 })

    expect(fetchMock.mock.calls[0][0]).toBe('/api/card-applications?page=1')
  })

  // 005 US2：「担当分のみ」（contracts 2、tasks T016）
  test('list は mine が true なら mine=true を付け、false なら付けずに今と同じ URL にする', async () => {
    const fetchMock = stubFetch(Response.json({ items: [] }))

    await list('APPLIED', { keyword: 'タロウ', page: 2, mine: true })
    await list('', { keyword: '', page: 1, mine: false })

    expect(fetchMock.mock.calls.map(([url]) => url)).toEqual([
      '/api/card-applications?status=APPLIED&keyword=%E3%82%BF%E3%83%AD%E3%82%A6&page=2&mine=true',
      '/api/card-applications?page=1',
    ])
  })

  test('getDetail は申込番号の詳細を GET する', async () => {
    const fetchMock = stubFetch(Response.json(detail))

    await getDetail('A00000001')

    expect(fetchMock.mock.calls[0][0]).toBe('/api/card-applications/A00000001')
    expect(fetchMock.mock.calls[0][1]?.method ?? 'GET').toBe('GET')
  })

  test('getDetail は申込番号を URL の一部として安全に埋め込む', async () => {
    const fetchMock = stubFetch(problem(404))

    await getDetail('a/b?c')

    expect(fetchMock.mock.calls[0][0]).toBe('/api/card-applications/a%2Fb%3Fc')
  })

  test('changeStatus は4項目を文字列のまま status-changes に POST する', async () => {
    const fetchMock = stubFetch(Response.json(detail))

    await changeStatus('A00000001', statusChange)

    const [url, init] = fetchMock.mock.calls[0]
    expect(url).toBe('/api/card-applications/A00000001/status-changes')
    expect(init?.method).toBe('POST')
    expect(init?.headers).toEqual({ 'Content-Type': 'application/json' })
    expect(init?.body).toBe(JSON.stringify(statusChange))
  })
})

// 004 の CSRF のトークン（contracts/auth-api.md「CSRF のトークン」、tasks T024）
describe('POST に CSRF のトークンを付ける', () => {
  afterEach(() => {
    document.cookie =
      'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/'
  })

  test('登録・状態の変更・差し戻しは、Cookie の XSRF-TOKEN を X-XSRF-TOKEN ヘッダーで送る', async () => {
    document.cookie = 'XSRF-TOKEN=test-token-0001; path=/'
    const fetchMock = vi
      .fn<typeof fetch>()
      .mockImplementation(() =>
        Promise.resolve(Response.json(detail, { status: 200 })),
      )
    vi.stubGlobal('fetch', fetchMock)

    await register(registration)
    await changeStatus('A00000001', statusChange)
    await correct('A00000001', {
      correctionReason: 'テスト用の差し戻し理由',
      version: '2',
    })

    for (const [, init] of fetchMock.mock.calls) {
      expect(init?.headers).toMatchObject({
        'X-XSRF-TOKEN': 'test-token-0001',
        'Content-Type': 'application/json',
      })
    }
    expect(fetchMock).toHaveBeenCalledTimes(3)
  })
})

// 2026-12-01 の差し戻し（contracts 7、tasks T119）
describe('correct（差し戻し）', () => {
  const correction = {
    correctionReason: 'テスト用の差し戻し理由',
    version: '2',
  }

  test('3項目を文字列のまま corrections に POST する', async () => {
    const fetchMock = stubFetch(Response.json(detail))

    await correct('A00000001', correction)

    const [url, init] = fetchMock.mock.calls[0]
    expect(url).toBe('/api/card-applications/A00000001/corrections')
    expect(init?.method).toBe('POST')
    expect(init?.headers).toEqual({ 'Content-Type': 'application/json' })
    expect(init?.body).toBe(JSON.stringify(correction))
  })

  test('200 は success', async () => {
    stubFetch(Response.json(detail))

    await expect(correct('A00000001', correction)).resolves.toEqual({
      kind: 'success',
      result: detail,
    })
  })

  test('errors のある 400 は inputError（3つの項目名。004 で担当者名をなくした）', async () => {
    const errors = [
      {
        field: 'correctionReason',
        message: '差し戻しの理由を入力してください',
      },
      {
        field: 'version',
        message: '画面を開き直してから、もう一度操作してください',
      },
      { field: 'status', message: '差し戻せるのは、承認・否決の申込だけです' },
    ]
    stubFetch(problem(400, { errors }))

    await expect(correct('A00000001', correction)).resolves.toEqual({
      kind: 'inputError',
      errors,
    })
  })

  test('404 は notFound', async () => {
    stubFetch(problem(404, { title: '申込が見つかりません' }))

    await expect(correct('A99999999', correction)).resolves.toEqual({
      kind: 'notFound',
    })
  })

  test('409 は conflict で、title と detail を持つ', async () => {
    stubFetch(problem(409, { title: '本文のtitle', detail: '本文のdetail' }))

    await expect(correct('A00000001', correction)).resolves.toEqual({
      kind: 'conflict',
      title: '本文のtitle',
      detail: '本文のdetail',
    })
  })
})

describe('結果の種類', () => {
  test('201 は success（登録した詳細）', async () => {
    stubFetch(Response.json(detail, { status: 201 }))

    await expect(register(registration)).resolves.toEqual({
      kind: 'success',
      result: detail,
    })
  })

  test('200 は success', async () => {
    stubFetch(Response.json({ items: [] }))

    await expect(list()).resolves.toEqual({
      kind: 'success',
      result: { items: [] },
    })
  })

  test('errors のある 400 は inputError', async () => {
    const errors = [
      { field: 'toStatus', message: '変更後の状態を指定してください' },
    ]
    stubFetch(problem(400, { errors }))

    await expect(changeStatus('A00000001', statusChange)).resolves.toEqual({
      kind: 'inputError',
      errors,
    })
  })

  test('404 は notFound', async () => {
    stubFetch(problem(404, { title: '申込が見つかりません' }))

    await expect(getDetail('A99999999')).resolves.toEqual({ kind: 'notFound' })
  })

  test('409 は conflict で、title と detail を持つ', async () => {
    stubFetch(
      problem(409, {
        title: '本文のtitle',
        detail: '本文のdetail',
      }),
    )

    await expect(changeStatus('A00000001', statusChange)).resolves.toEqual({
      kind: 'conflict',
      title: '本文のtitle',
      detail: '本文のdetail',
    })
  })

  test('409 で title・detail がないときも、決まった文で conflict を返す', async () => {
    stubFetch(Response.json({ status: 409 }, { status: 409 }))

    await expect(changeStatus('A00000001', statusChange)).resolves.toEqual({
      kind: 'conflict',
      title: 'ほかの担当者が先に状態を変えました',
      detail: '最新の状態を確かめてから、もう一度操作してください',
    })
  })

  test('errors のない 400 は unexpectedError', async () => {
    stubFetch(problem(400))

    await expect(register(registration)).resolves.toEqual({
      kind: 'unexpectedError',
    })
  })

  test('500 は unexpectedError', async () => {
    stubFetch(new Response('Internal Server Error', { status: 500 }))

    await expect(list()).resolves.toEqual({ kind: 'unexpectedError' })
  })

  test('通信に失敗したときは unexpectedError', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed')))

    await expect(getDetail('A00000001')).resolves.toEqual({
      kind: 'unexpectedError',
    })
  })
})

// 004 US3：ログインしていない（ログアウト・期限切れ）ときの 401（contracts/auth-api.md「共通」）
describe('401 は unauthorized', () => {
  const calls = {
    一覧: () => list(),
    詳細: () => getDetail('A00000001'),
    登録: () => register(registration),
    状態の変更: () => changeStatus('A00000001', statusChange),
    差し戻し: () =>
      correct('A00000001', {
        correctionReason: 'テスト用の差し戻し理由',
        version: '2',
      }),
  }

  test.each(Object.entries(calls))('%s', async (_name, call) => {
    stubFetch(
      problem(401, {
        title: 'ログインが必要です',
        detail: 'ログインしてから、もう一度操作してください',
      }),
    )

    await expect(call()).resolves.toEqual({ kind: 'unauthorized' })
  })
})

describe('screeningGuide（審査の目安。006 contracts 3）', () => {
  const guide = {
    level: 'CAUTION',
    reason:
      '希望する利用枠（800,000円）は、返済に回せる額（2,760,000円）の5分の1を超え、3分の1以下です。',
  }

  test('GET /api/card-applications/{申込番号}/screening-guide を呼び、段階と理由を返す', async () => {
    const fetchMock = stubFetch(Response.json(guide))

    const outcome = await screeningGuide('A00000001')

    const [url, init] = fetchMock.mock.calls[0]
    expect(url).toBe('/api/card-applications/A00000001/screening-guide')
    expect(init?.method ?? 'GET').toBe('GET')
    expect(outcome).toEqual({ kind: 'success', result: guide })
  })

  test('申込番号を URL の一部として安全に埋め込む', async () => {
    const fetchMock = stubFetch(problem(404))

    await screeningGuide('a/b?c')

    expect(fetchMock.mock.calls[0][0]).toBe(
      '/api/card-applications/a%2Fb%3Fc/screening-guide',
    )
  })

  test('404 は notFound', async () => {
    stubFetch(problem(404, { title: '申込が見つかりません' }))

    await expect(screeningGuide('A99999999')).resolves.toEqual({
      kind: 'notFound',
    })
  })

  test('401 は unauthorized', async () => {
    stubFetch(problem(401))

    await expect(screeningGuide('A00000001')).resolves.toEqual({
      kind: 'unauthorized',
    })
  })

  test('500 は unexpectedError', async () => {
    stubFetch(problem(500))

    await expect(screeningGuide('A00000001')).resolves.toEqual({
      kind: 'unexpectedError',
    })
  })

  test('通信に失敗したときは unexpectedError', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed')))

    await expect(screeningGuide('A00000001')).resolves.toEqual({
      kind: 'unexpectedError',
    })
  })
})

describe('statusCounts（状態ごとの件数。005 contracts 1）', () => {
  const counts = [
    { status: 'APPLIED', count: 3 },
    { status: 'UNDER_REVIEW', count: 5 },
    { status: 'APPROVED', count: 2 },
    { status: 'REJECTED', count: 0 },
  ]

  test('GET /api/card-applications/status-counts を呼び、4つの件数を受け取った順で返す', async () => {
    const fetchMock = stubFetch(Response.json({ counts }))

    const outcome = await statusCounts()

    const [url, init] = fetchMock.mock.calls[0]
    expect(url).toBe('/api/card-applications/status-counts')
    expect(init?.method ?? 'GET').toBe('GET')
    expect(outcome).toEqual({ kind: 'success', result: counts })
  })

  test('401 は unauthorized', async () => {
    stubFetch(problem(401))

    await expect(statusCounts()).resolves.toEqual({ kind: 'unauthorized' })
  })

  test('500 は unexpectedError', async () => {
    stubFetch(problem(500))

    await expect(statusCounts()).resolves.toEqual({ kind: 'unexpectedError' })
  })

  test('通信に失敗したときは unexpectedError', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed')))

    await expect(statusCounts()).resolves.toEqual({ kind: 'unexpectedError' })
  })
})
