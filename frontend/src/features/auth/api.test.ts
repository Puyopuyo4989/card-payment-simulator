import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import { getMe, login, logout } from './api'

// 値はすべてテストの中だけで使う架空のもの
const staff = { loginId: 'test-staff-a', staffName: 'テスト 担当A' }

beforeEach(() => {
  document.cookie = 'XSRF-TOKEN=test-token-0001; path=/'
})

afterEach(() => {
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/'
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

describe('login（POST /api/auth/login。contracts/auth-api.md 1）', () => {
  test('フォームの形の本文と X-XSRF-TOKEN を付けて送り、200 なら担当者を返す', async () => {
    const fetchMock = stubFetch(Response.json(staff, { status: 200 }))

    const outcome = await login('test-staff-a', 'test pass&=1')

    const [url, init] = fetchMock.mock.calls[0]
    expect(url).toBe('/api/auth/login')
    expect(init?.method).toBe('POST')
    expect(init?.headers).toMatchObject({
      'Content-Type': 'application/x-www-form-urlencoded',
      'X-XSRF-TOKEN': 'test-token-0001',
    })
    // 本文はフォームの形の文字列で送る
    expect(typeof init?.body).toBe('string')
    const body = new URLSearchParams(init?.body as string)
    expect(body.get('loginId')).toBe('test-staff-a')
    expect(body.get('password')).toBe('test pass&=1')
    expect(outcome).toEqual({ kind: 'success', staff })
  })

  test('400 なら入力の誤りを返す', async () => {
    const errors = [
      { field: 'loginId', message: 'ログインIDを入力してください' },
    ]
    stubFetch(problem(400, { errors }))

    expect(await login('', 'x')).toEqual({ kind: 'inputError', errors })
  })

  test('401 ならログインできなかったことと title を返す', async () => {
    stubFetch(
      problem(401, { title: 'ログインIDまたはパスワードが正しくありません' }),
    )

    expect(await login('test-staff-a', 'wrong')).toEqual({
      kind: 'loginFailed',
      title: 'ログインIDまたはパスワードが正しくありません',
    })
  })

  test('401 の本文に title がないときも、決まった文でログインできなかったことを返す', async () => {
    stubFetch(Response.json({ status: 401 }, { status: 401 }))

    expect(await login('test-staff-a', 'wrong')).toEqual({
      kind: 'loginFailed',
      title: 'ログインIDまたはパスワードが正しくありません',
    })
  })

  test.each([403, 500])('%i なら予期しないエラー', async (status) => {
    stubFetch(problem(status))

    expect(await login('test-staff-a', 'x')).toEqual({
      kind: 'unexpectedError',
    })
  })

  test('errors のない 400 は予期しないエラー', async () => {
    stubFetch(problem(400))

    expect(await login('test-staff-a', 'x')).toEqual({
      kind: 'unexpectedError',
    })
  })

  test('ネットワークの誤りなら予期しないエラー', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('network')))

    expect(await login('test-staff-a', 'x')).toEqual({
      kind: 'unexpectedError',
    })
  })
})

describe('getMe（GET /api/auth/me。contracts/auth-api.md 3）', () => {
  test('200 ならログイン中の担当者を返す', async () => {
    const fetchMock = stubFetch(Response.json(staff, { status: 200 }))

    expect(await getMe()).toEqual({ kind: 'success', staff })
    expect(fetchMock.mock.calls[0][0]).toBe('/api/auth/me')
  })

  test('401 ならログインしていないことを返す', async () => {
    stubFetch(problem(401))

    expect(await getMe()).toEqual({ kind: 'unauthorized' })
  })

  test('そのほかの誤りなら予期しないエラー', async () => {
    stubFetch(problem(500))

    expect(await getMe()).toEqual({ kind: 'unexpectedError' })
  })

  test('ネットワークの誤りなら予期しないエラー', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('network')))

    expect(await getMe()).toEqual({ kind: 'unexpectedError' })
  })
})

describe('logout（POST /api/auth/logout。contracts/auth-api.md 2）', () => {
  test('X-XSRF-TOKEN を付けて POST し、204 なら success を返す', async () => {
    const fetchMock = stubFetch(new Response(null, { status: 204 }))

    const outcome = await logout()

    const [url, init] = fetchMock.mock.calls[0]
    expect(url).toBe('/api/auth/logout')
    expect(init?.method).toBe('POST')
    expect(init?.headers).toMatchObject({ 'X-XSRF-TOKEN': 'test-token-0001' })
    expect(outcome).toEqual({ kind: 'success' })
  })

  test.each([403, 500])('%i なら予期しないエラー', async (status) => {
    stubFetch(problem(status))

    expect(await logout()).toEqual({ kind: 'unexpectedError' })
  })

  test('ネットワークの誤りなら予期しないエラー', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('network')))

    expect(await logout()).toEqual({ kind: 'unexpectedError' })
  })
})
