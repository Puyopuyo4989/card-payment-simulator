import { readJson } from '../../shared/readJson'
import type { FieldError } from '../../shared/types'
import { csrfHeaders } from './csrf'
import type {
  LoginField,
  LoginOutcome,
  LogoutOutcome,
  MeOutcome,
  Staff,
} from './types'

// 401 の本文に title がないときに出す文（contracts/auth-api.md 1 と同じ）
const LOGIN_FAILED_TITLE = 'ログインIDまたはパスワードが正しくありません'

type ProblemBody = {
  title?: string
  errors?: FieldError<LoginField>[]
}

/** POST /api/auth/login（contracts/auth-api.md 1）。フォームの形で送る。パスワードの空白は取り除かない */
export async function login(
  loginId: string,
  password: string,
): Promise<LoginOutcome> {
  try {
    const response = await fetch('/api/auth/login', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/x-www-form-urlencoded',
        ...csrfHeaders(),
      },
      body: new URLSearchParams({ loginId, password }).toString(),
    })
    if (response.ok) {
      const staff = await readJson<Staff>(response)
      return { kind: 'success', staff }
    }
    if (response.status === 400 || response.status === 401) {
      const body = await readJson<ProblemBody>(response)
      if (response.status === 401) {
        return { kind: 'loginFailed', title: body.title ?? LOGIN_FAILED_TITLE }
      }
      if (body.errors) {
        return { kind: 'inputError', errors: body.errors }
      }
    }
    return { kind: 'unexpectedError' }
  } catch {
    return { kind: 'unexpectedError' }
  }
}

/**
 * POST /api/auth/logout（contracts/auth-api.md 2）。成功は 204。
 * 応答は Cookie XSRF-TOKEN を消すだけで新しい値を入れないので、続けてログインする前に getMe を呼ぶ（004 tasks T048）
 */
export async function logout(): Promise<LogoutOutcome> {
  try {
    const response = await fetch('/api/auth/logout', {
      method: 'POST',
      headers: { ...csrfHeaders() },
    })
    return response.ok ? { kind: 'success' } : { kind: 'unexpectedError' }
  } catch {
    return { kind: 'unexpectedError' }
  }
}

/** GET /api/auth/me（contracts/auth-api.md 3）。401 でも Cookie XSRF-TOKEN が届く */
export async function getMe(): Promise<MeOutcome> {
  try {
    const response = await fetch('/api/auth/me')
    if (response.ok) {
      const staff = await readJson<Staff>(response)
      return { kind: 'success', staff }
    }
    if (response.status === 401) {
      return { kind: 'unauthorized' }
    }
    return { kind: 'unexpectedError' }
  } catch {
    return { kind: 'unexpectedError' }
  }
}
