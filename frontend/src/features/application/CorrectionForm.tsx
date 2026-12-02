import { useEffect, useRef, useState } from 'react'
import { fieldErrors } from '../../shared/fieldErrors'
import { correct } from './api'
import { STATUS_LABELS } from './statusLabels'
import type { ApiOutcome, ApplicationDetail, CorrectionField } from './types'

type Props = {
  /** 今の詳細（承認・否決）。確認の文に元の状態を出し、version をそのまま送る */
  detail: ApplicationDetail
  /** 差し戻せたとき。変更後の詳細を渡す */
  onChanged: (detail: ApplicationDetail) => void
  /**
   * ほかの担当者が先に変えていたとき。詳細を読み直してもらう。409 の title・detail は、この欄の中ではなく、
   * 読み直して欄が入れ替わっても消えない外側に出してもらう（spec FR-029。2026-12-02 の画面の確認での指摘）
   */
  onConflict: (title: string, detail: string) => void
  /** 「差し戻しを確定する」を押して送る前。外側に出している前の 409 のメッセージを消してもらう */
  onSubmit?: () => void
}

/**
 * 承認・否決の申込を「審査中」に差し戻すフォーム（2026-12-01。spec FR-027・FR-031、research.md R18 案A）。
 * 担当者名と理由を入れて「差し戻す」を押すと、同じ欄の中に確認を出す（ポップアップは使わない）。
 * 「差し戻しを確定する」で API を呼び、「やめる」で入力に戻る。入力のチェックはサーバーが行う（R1）。
 * 成功・409・入力エラー・予期しないエラーの出し方は、状態の変更のフォームと同じ
 */
export default function CorrectionForm({
  detail,
  onChanged,
  onConflict,
  onSubmit,
}: Props) {
  const [staffName, setStaffName] = useState('')
  const [correctionReason, setCorrectionReason] = useState('')
  const [confirming, setConfirming] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [corrected, setCorrected] = useState(false)
  const [outcome, setOutcome] = useState<ApiOutcome<
    ApplicationDetail,
    CorrectionField
  > | null>(null)
  // 確認を閉じたあと（やめる・失敗）に、「差し戻す」へフォーカスを戻すための合図
  const [returnFocus, setReturnFocus] = useState(0)

  const confirmRef = useRef<HTMLParagraphElement>(null)
  const askRef = useRef<HTMLButtonElement>(null)
  const statusRef = useRef<HTMLParagraphElement>(null)

  useEffect(() => {
    if (confirming) {
      confirmRef.current?.focus()
    }
  }, [confirming])
  useEffect(() => {
    if (returnFocus > 0) {
      askRef.current?.focus()
    }
  }, [returnFocus])
  useEffect(() => {
    if (corrected) {
      statusRef.current?.focus()
    }
  }, [corrected])

  const errors = outcome?.kind === 'inputError' ? outcome.errors : []
  const { attributes: errorAttributes, message: errorMessage } =
    fieldErrors(errors)
  // 入力欄のない項目（版・状態）のエラーは、フォームの上に出す
  const formErrors = errors.filter(
    (error) => error.field === 'version' || error.field === 'status',
  )
  const locked = confirming || submitting

  function handleAsk() {
    setOutcome(null)
    setCorrected(false)
    setConfirming(true)
  }

  function handleCancel() {
    setConfirming(false)
    setReturnFocus((count) => count + 1)
  }

  async function handleConfirm() {
    onSubmit?.()
    setSubmitting(true)
    const result = await correct(detail.applicationNumber, {
      staffName,
      correctionReason,
      version: String(detail.version),
    })
    setSubmitting(false)
    setConfirming(false)
    if (result.kind === 'success') {
      setStaffName('')
      setCorrectionReason('')
      setCorrected(true)
      onChanged(result.result)
      return
    }
    setReturnFocus((count) => count + 1)
    if (result.kind === 'conflict') {
      // 入力していた担当者名と理由は残し、最新の詳細を読み直してもらう。メッセージは外側に出してもらう（FR-029）
      onConflict(result.title, result.detail)
      return
    }
    setOutcome(result)
  }

  return (
    <div className="form">
      {corrected && (
        <p ref={statusRef} role="status" tabIndex={-1} className="notice">
          審査中に変更しました
        </p>
      )}
      {outcome &&
        outcome.kind !== 'inputError' &&
        outcome.kind !== 'conflict' && (
          <p className="field-error" role="alert">
            状態を変えられませんでした。もう一度お試しください
          </p>
        )}
      {formErrors.map((error) => (
        <p key={error.field} className="field-error" role="alert">
          {error.message}
        </p>
      ))}
      <div className="form-field">
        <label htmlFor="correction-staffName">担当者名</label>
        <input
          id="correction-staffName"
          type="text"
          value={staffName}
          readOnly={locked}
          onChange={(event) => setStaffName(event.target.value)}
          {...errorAttributes('staffName')}
        />
        {errorMessage('staffName')}
      </div>
      <div className="form-field">
        <label htmlFor="correctionReason">差し戻しの理由</label>
        <textarea
          id="correctionReason"
          rows={3}
          value={correctionReason}
          readOnly={locked}
          onChange={(event) => setCorrectionReason(event.target.value)}
          {...errorAttributes('correctionReason')}
        />
        {errorMessage('correctionReason')}
      </div>
      {confirming ? (
        <div className="notice stack">
          <p ref={confirmRef} tabIndex={-1}>
            この申込を「審査中」に差し戻します。元の
            {STATUS_LABELS[detail.status]}の履歴は消えずに残ります。
          </p>
          <div className="form-actions">
            <button
              type="button"
              className="button"
              disabled={submitting}
              onClick={handleConfirm}
            >
              差し戻しを確定する
            </button>
            <button
              type="button"
              className="button-secondary"
              disabled={submitting}
              onClick={handleCancel}
            >
              やめる
            </button>
          </div>
        </div>
      ) : (
        <div className="form-actions">
          <button
            ref={askRef}
            type="button"
            className="button"
            onClick={handleAsk}
          >
            差し戻す
          </button>
        </div>
      )}
    </div>
  )
}
