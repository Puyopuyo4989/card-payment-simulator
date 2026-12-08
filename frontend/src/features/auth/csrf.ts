/**
 * CSRF のトークン（contracts/auth-api.md「CSRF のトークン」、research.md R9）。
 * サーバーは Cookie XSRF-TOKEN で渡し、ログインで付け替える。送るたびに読み直す。
 */
export const CSRF_HEADER = 'X-XSRF-TOKEN'

/** Cookie XSRF-TOKEN の値。ないときは undefined */
export function readCsrfToken(): string | undefined {
  for (const pair of document.cookie.split(';')) {
    const separator = pair.indexOf('=')
    const name = pair.slice(0, separator).trim()
    if (name === 'XSRF-TOKEN') {
      return decodeURIComponent(pair.slice(separator + 1).trim())
    }
  }
  return undefined
}

/** CSRF のトークンのヘッダー。トークンがないときは付けない（サーバーが 403 を返す） */
export function csrfHeaders(): Record<string, string> {
  const token = readCsrfToken()
  return token === undefined ? {} : { [CSRF_HEADER]: token }
}
