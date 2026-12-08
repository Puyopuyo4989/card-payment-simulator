import type { FieldError } from '../../shared/types'

/** ログイン中の担当者（contracts/auth-api.md 1・3） */
export type Staff = {
  loginId: string
  staffName: string
}

/** ログインの項目 */
export type LoginField = 'loginId' | 'password'

/** ログインの結果 */
export type LoginOutcome =
  | { kind: 'success'; staff: Staff }
  | { kind: 'inputError'; errors: FieldError<LoginField>[] }
  | { kind: 'loginFailed'; title: string }
  | { kind: 'unexpectedError' }

/** ログアウトの結果 */
export type LogoutOutcome = { kind: 'success' } | { kind: 'unexpectedError' }

/** ログイン中の担当者を確かめた結果 */
export type MeOutcome =
  | { kind: 'success'; staff: Staff }
  | { kind: 'unauthorized' }
  | { kind: 'unexpectedError' }
