import { Fragment, useState, type FormEvent } from 'react'
import { fieldErrors } from '../../shared/fieldErrors'
import { useReturnFocus } from '../../shared/useReturnFocus'
import { register } from './api'
import { useSessionExpired } from './sessionExpired'
import type {
  ApiOutcome,
  ApplicationDetail,
  CardApplicationRequest,
  RegistrationField,
} from './types'

type Props = {
  /** 登録できたとき。登録した申込の申込番号を渡す */
  onRegistered: (applicationNumber: string) => void
}

type Field = {
  name: RegistrationField
  /**
   * 項目名。長い項目名は、言葉の切れ目で分けた配列にする。狭い画面では、この切れ目（<wbr>）でだけ折り返す（001 FR-023）。
   * 項目名の文字は、ここ1か所だけに持つ（つなげたものが、画面と読み上げの名前になる）
   */
  label: string | readonly string[]
  type?: 'text' | 'date'
  inputMode?: 'numeric'
  placeholder?: string
}

/** 9項目（contracts 1 の6項目と、006 contracts 1 の3項目）。例はすべて実在しない値にする。カード番号の欄は作らない（FR-021） */
const FIELDS: Field[] = [
  { name: 'nameKanji', label: '氏名（漢字）', placeholder: '例：見本 花子' },
  {
    name: 'nameKana',
    label: '氏名（カナ）',
    placeholder: '例：ミホン　ハナコ',
  },
  { name: 'birthDate', label: '生年月日', type: 'date' },
  { name: 'annualIncome', label: '年収（万円）', inputMode: 'numeric' },
  // 006：審査の目安に使う3項目（006 spec FR-006、research.md R7）
  {
    name: 'desiredCreditLimit',
    label: ['希望する', '利用枠', '（万円）'],
    inputMode: 'numeric',
  },
  {
    name: 'otherMonthlyRepayment',
    label: ['ほかの', '借入の', '毎月の', '返済額', '（円）'],
    inputMode: 'numeric',
    // 空のまま送ってエラーで初めて知ることがないよう、入力の前に手がかりを見せる
    placeholder: '借入がないときは 0 と入力',
  },
  { name: 'yearsOfService', label: '勤続年数（年）', inputMode: 'numeric' },
  { name: 'employerName', label: '勤務先名' },
  {
    name: 'phoneNumber',
    label: '電話番号',
    inputMode: 'numeric',
    placeholder: '例：0000000000',
  },
]

const EMPTY: CardApplicationRequest = {
  nameKanji: '',
  nameKana: '',
  birthDate: '',
  annualIncome: '',
  employerName: '',
  phoneNumber: '',
  desiredCreditLimit: '',
  otherMonthlyRepayment: '',
  yearsOfService: '',
}

/**
 * 申込の登録のフォーム（US1）。入力のチェックはサーバーが行うので、入力されたままの文字列を送る。
 * エラーの表示とフォーカスを戻す処理は、分割払い・リボ払いと共通（shared/fieldErrors・shared/useReturnFocus）
 */
export default function ApplicationForm({ onRegistered }: Props) {
  const [values, setValues] = useState<CardApplicationRequest>(EMPTY)
  const [outcome, setOutcome] = useState<ApiOutcome<
    ApplicationDetail,
    RegistrationField
  > | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const buttonRef = useReturnFocus(submitting)
  const onSessionExpired = useSessionExpired()
  const { attributes: errorAttributes, message: errorMessage } = fieldErrors(
    outcome?.kind === 'inputError' ? outcome.errors : [],
  )

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    // 前のエラーが新しい結果と混ざって見えないよう、呼ぶ前に消す
    setOutcome(null)
    setSubmitting(true)
    const result = await register(values)
    setSubmitting(false)
    if (result.kind === 'success') {
      onRegistered(result.result.applicationNumber)
    } else if (result.kind === 'unauthorized') {
      onSessionExpired()
    } else {
      setOutcome(result)
    }
  }

  return (
    // handleSubmit は待たない（register は失敗も結果として返し、例外を投げない）。標準の送信は handleSubmit の最初に止める
    <form
      className="form application-form"
      onSubmit={(event) => void handleSubmit(event)}
    >
      <p className="notice">
        ダミーの情報だけを入力してください。本物の氏名・電話番号などは入力しないでください
      </p>
      <p className="required-note">* は必須項目です</p>
      {FIELDS.map((field) => (
        <div className="form-field" key={field.name}>
          {/* 「*」は読み上げず、ラベルの外に置く。「必須」は aria-required だけで伝える（名前に入れると2回読まれる。research.md R16-5） */}
          <span className="field-label">
            <label htmlFor={field.name}>
              {typeof field.label === 'string'
                ? field.label
                : field.label.map((part, index) => (
                    // 同じ文字の部品があっても重ならないよう、位置を key に含める
                    <Fragment key={`${index}-${part}`}>
                      {index > 0 && <wbr />}
                      {part}
                    </Fragment>
                  ))}
            </label>
            <span className="required-mark" aria-hidden="true">
              *
            </span>
          </span>
          <input
            id={field.name}
            aria-required="true"
            type={field.type ?? 'text'}
            inputMode={field.inputMode}
            placeholder={field.placeholder}
            value={values[field.name]}
            onChange={(event) =>
              setValues({ ...values, [field.name]: event.target.value })
            }
            {...errorAttributes(field.name)}
          />
          {errorMessage(field.name)}
        </div>
      ))}
      {outcome?.kind !== undefined && outcome.kind !== 'inputError' && (
        <p className="field-error" role="alert">
          登録できませんでした。もう一度お試しください
        </p>
      )}
      <div className="form-actions">
        <button
          ref={buttonRef}
          type="submit"
          className="button"
          disabled={submitting}
        >
          登録する
        </button>
      </div>
    </form>
  )
}
