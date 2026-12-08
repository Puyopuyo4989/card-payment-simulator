import { afterEach, describe, expect, test } from 'vitest'
import { readCsrfToken } from './csrf'

// 値はすべて架空のもの
function clearCookies() {
  for (const pair of document.cookie.split(';')) {
    const name = pair.split('=')[0].trim()
    if (name) {
      document.cookie = `${name}=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/`
    }
  }
}

afterEach(() => {
  clearCookies()
})

describe('readCsrfToken（Cookie XSRF-TOKEN を読む。contracts/auth-api.md「CSRF のトークン」）', () => {
  test('ほかの Cookie と並んでいても XSRF-TOKEN の値を返す', () => {
    document.cookie = 'other=one; path=/'
    document.cookie = 'XSRF-TOKEN=test-token-0001; path=/'
    document.cookie = 'another=two; path=/'

    expect(readCsrfToken()).toBe('test-token-0001')
  })

  test('URL エンコードされた値を戻す', () => {
    document.cookie = 'XSRF-TOKEN=test%2Btoken%3D; path=/'

    expect(readCsrfToken()).toBe('test+token=')
  })

  test('ないときは undefined', () => {
    document.cookie = 'other=one; path=/'

    expect(readCsrfToken()).toBeUndefined()
  })
})
