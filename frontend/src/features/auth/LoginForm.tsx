import { type FormEvent, useState } from 'react'
import { fieldErrors } from '../../shared/fieldErrors'
import { login } from './api'
import type { LoginOutcome, Staff } from './types'

type Props = {
  /** ログインできたとき。ログイン中の担当者を渡す */
  onLoggedIn: (staff: Staff) => void
  /** 期限が切れてログインの画面に戻ったとき（spec US3） */
  expired?: boolean
}

/**
 * ログインの画面（004 spec US1・FR-004・FR-005、contracts/auth-api.md 1）。入力のチェックはサーバーが行う。
 * 「*」と「* は必須項目です」は付けない（003 FR-026 に合わせる。spec の Assumptions）。
 * ログインできないときはパスワードの欄を空にし、ログインIDは残す
 */
export default function LoginForm({ onLoggedIn, expired = false }: Props) {
  const [loginId, setLoginId] = useState('')
  const [password, setPassword] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [outcome, setOutcome] = useState<LoginOutcome | null>(null)

  const errors = outcome?.kind === 'inputError' ? outcome.errors : []
  const { attributes: errorAttributes, message: errorMessage } =
    fieldErrors(errors)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSubmitting(true)
    const result = await login(loginId, password)
    setSubmitting(false)
    if (result.kind === 'success') {
      onLoggedIn(result.staff)
      return
    }
    if (result.kind === 'loginFailed') {
      setPassword('')
    }
    setOutcome(result)
  }

  return (
    <section className="panel stack">
      <h2>ログイン</h2>
      {expired && (
        <p className="notice" role="status">
          ログインの期限が切れました。もう一度ログインしてください
        </p>
      )}
      {/* handleSubmit は待たない（login は失敗も結果として返し、例外を投げない）。標準の送信は handleSubmit の最初に止める */}
      <form
        className="form"
        noValidate
        onSubmit={(event) => void handleSubmit(event)}
      >
        {outcome?.kind === 'loginFailed' && (
          <p className="field-error" role="alert">
            {outcome.title}
          </p>
        )}
        {outcome?.kind === 'unexpectedError' && (
          <p className="field-error" role="alert">
            ログインできませんでした。もう一度お試しください
          </p>
        )}
        <div className="form-field">
          <label htmlFor="loginId">ログインID</label>
          <input
            id="loginId"
            type="text"
            autoComplete="username"
            value={loginId}
            onChange={(event) => setLoginId(event.target.value)}
            {...errorAttributes('loginId')}
          />
          {errorMessage('loginId')}
        </div>
        <div className="form-field">
          <label htmlFor="password">パスワード</label>
          <input
            id="password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            {...errorAttributes('password')}
          />
          {errorMessage('password')}
        </div>
        <div className="form-actions">
          <button type="submit" className="button" disabled={submitting}>
            ログイン
          </button>
        </div>
      </form>
    </section>
  )
}
