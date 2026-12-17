// 申込管理の API の型。項目名は contracts/card-application-api.md と同じにする
import type { FieldError } from '../../shared/types'

export type { FieldError }

/** 申込の状態（API の値） */
export type ApplicationStatus =
  'APPLIED' | 'UNDER_REVIEW' | 'APPROVED' | 'REJECTED'

/** 登録のリクエスト（contracts 1）。入力されたままの文字列を送る */
export type CardApplicationRequest = {
  nameKanji: string
  nameKana: string
  birthDate: string
  annualIncome: string
  employerName: string
  phoneNumber: string
  /** 006：希望する利用枠（万円）・ほかの借入の毎月の返済額（円）・勤続年数（年）。入力されたままの文字列 */
  desiredCreditLimit: string
  otherMonthlyRepayment: string
  yearsOfService: string
}

export type RegistrationField = keyof CardApplicationRequest

/** 一覧の1行（contracts 2） */
export type ApplicationSummary = {
  applicationNumber: string
  nameKanji: string
  status: ApplicationStatus
  appliedAt: string
}

export type ApplicationList = {
  items: ApplicationSummary[]
  // 【Should】ページ分け（contracts 6）。API はいつも返すが、Should を外すときに
  // この3つを消すだけで済むよう、省略できる形にしておく（ないときはページの切り替えを出さない）
  page?: number
  totalPages?: number
  totalItems?: number
}

/**
 * 一覧の条件（FR-024、research.md R16-2）。一覧に戻ったときに保つ。status の '' は「すべて」。
 * keyword は最後に「検索」を押したときの値。keyword・page は【Should】
 */
export type ListQuery = {
  status: ApplicationStatus | ''
  keyword: string
  page: number
  /**
   * 005「担当分のみ」（spec FR-007）。ないとき・false のときは、すべての担当。
   * 最初の条件には足さない（今の一覧の条件と、それを確かめる今のテストを変えないため。data-model.md 3）
   */
  mine?: boolean
}

/** ある状態の申込の件数（005 contracts 1）。件数で、金額ではない */
export type StatusCount = {
  status: ApplicationStatus
  count: number
}

/** 一覧の API が誤りを返す項目（contracts 2・6）。keyword・page は【Should】 */
export type ListField = 'status' | 'keyword' | 'page' | 'mine'

/**
 * 変更履歴の1行（contracts 3・7）。否決でない行の rejectionReason、差し戻しでない行の correctionReason は null
 */
export type StatusHistory = {
  changedAt: string
  fromStatus: ApplicationStatus
  toStatus: ApplicationStatus
  staffName: string
  rejectionReason: string | null
  correctionReason: string | null
}

/** 申込の詳細（contracts 3）。年収は万円の整数 */
export type ApplicationDetail = {
  applicationNumber: string
  nameKanji: string
  nameKana: string
  birthDate: string
  annualIncome: number
  employerName: string
  phoneNumber: string
  /**
   * 006 の3項目（006 contracts 2）。希望する利用枠は万円、ほかの借入の毎月の返済額は円、勤続年数は年の整数。
   * この機能より前の申込は null（画面では「未登録」）
   */
  desiredCreditLimit: number | null
  otherMonthlyRepayment: number | null
  yearsOfService: number | null
  status: ApplicationStatus
  appliedAt: string
  updatedAt: string
  version: number
  history: StatusHistory[]
}

/** 審査の目安の段階（006 contracts 3）。NOT_AVAILABLE は、目安に使う3項目が未登録で目安を出せないとき */
export type ScreeningLevel = 'GOOD' | 'CAUTION' | 'DIFFICULT' | 'NOT_AVAILABLE'

/** 審査の目安（006 contracts 3）。理由の文はサーバーが作る。画面は金額を計算しない（006 research.md R3） */
export type ScreeningGuide = {
  level: ScreeningLevel
  reason: string
}

/**
 * 状態の変更のリクエスト（contracts 4）。version も文字列で送る。
 * 担当者名は送らない（ログイン中の担当者で記録する。004 spec FR-019）
 */
export type StatusChangeRequest = {
  toStatus: string
  rejectionReason: string
  version: string
}

export type StatusChangeField = keyof StatusChangeRequest

/** 差し戻しのリクエスト（contracts 7）。行き先は審査中に決まっているので toStatus はない。担当者名は送らない（004） */
export type CorrectionRequest = {
  correctionReason: string
  version: string
}

/** 差し戻しの API が誤りを返す項目。status は承認・否決でない申込のとき（spec FR-032） */
export type CorrectionField = keyof CorrectionRequest | 'status'

/** API を呼んだ結果 */
export type ApiOutcome<R, F extends string> =
  | { kind: 'success'; result: R }
  | { kind: 'inputError'; errors: FieldError<F>[] }
  | { kind: 'notFound' }
  | { kind: 'conflict'; title: string; detail: string }
  // ログインしていない（ログアウト・期限切れ。004 contracts/auth-api.md「共通」の 401）
  | { kind: 'unauthorized' }
  | { kind: 'unexpectedError' }
