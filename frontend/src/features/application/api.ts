import { readJson } from '../../shared/readJson'
import type {
  ApiOutcome,
  ApplicationDetail,
  ApplicationList,
  ApplicationStatus,
  CardApplicationRequest,
  CorrectionField,
  CorrectionRequest,
  FieldError,
  ListField,
  RegistrationField,
  ScreeningGuide,
  StatusChangeField,
  StatusChangeRequest,
  StatusCount,
} from './types'

import { csrfHeaders } from '../auth/csrf'

const BASE = '/api/card-applications'

/** 409 の本文に detail がないときに出す文（contracts 4 の detail と同じ） */
// 409 の本文に title・detail がないときに出す文（contracts 4 と同じ）
const CONFLICT_TITLE = 'ほかの担当者が先に状態を変えました'
const CONFLICT_DETAIL = '最新の状態を確かめてから、もう一度操作してください'

/** POST /api/card-applications（contracts 1）。入力は変換しないで、文字列のまま送る */
export function register(
  request: CardApplicationRequest,
): Promise<ApiOutcome<ApplicationDetail, RegistrationField>> {
  return call(BASE, postJson(request))
}

/** GET /api/card-applications（contracts 2）。状態が空なら付けない（すべて） */
export function list(
  status: ApplicationStatus | '' = '',
  search?: ListSearch,
): Promise<ApiOutcome<ApplicationList, ListField>> {
  const params = new URLSearchParams()
  if (status) {
    params.set('status', status)
  }
  // 【Should】キーワードとページ（contracts 6）
  if (search?.keyword) {
    params.set('keyword', search.keyword)
  }
  if (search) {
    params.set('page', String(search.page))
  }
  // 005「担当分のみ」（contracts 2）。true のときだけ付け、ほかは今と同じ URL にする
  if (search?.mine) {
    params.set('mine', 'true')
  }
  const encoded = params.toString()
  const query = encoded ? `?${encoded}` : ''
  return call(`${BASE}${query}`)
}

/**
 * GET /api/card-applications/status-counts（005 contracts 1）。すべての申込の、状態ごとの件数を、受け取った順（状態が進む順）で返す。
 * 絞り込みの条件は渡さない（005 spec FR-002）
 */
export async function statusCounts(): Promise<
  ApiOutcome<StatusCount[], never>
> {
  const outcome = await call<{ counts: StatusCount[] }, never>(
    `${BASE}/status-counts`,
  )
  return outcome.kind === 'success'
    ? { kind: 'success', result: outcome.result.counts }
    : outcome
}

/** 【Should】一覧のキーワード（空なら絞り込まない）とページ（1から） */
export type ListSearch = {
  keyword: string
  page: number
  /** 005「担当分のみ」。true のときだけ付ける（ないときは、すべての担当） */
  mine?: boolean
}

/** GET /api/card-applications/{applicationNumber}（contracts 3） */
export function getDetail(
  applicationNumber: string,
): Promise<ApiOutcome<ApplicationDetail, never>> {
  return call(`${BASE}/${encodeURIComponent(applicationNumber)}`)
}

/**
 * GET /api/card-applications/{applicationNumber}/screening-guide（006 contracts 3）。
 * 段階と理由の文を、受け取ったまま返す（画面は金額を計算しない。006 research.md R3）
 */
export function screeningGuide(
  applicationNumber: string,
): Promise<ApiOutcome<ScreeningGuide, never>> {
  return call(
    `${BASE}/${encodeURIComponent(applicationNumber)}/screening-guide`,
  )
}

/** POST /api/card-applications/{applicationNumber}/status-changes（contracts 4） */
export function changeStatus(
  applicationNumber: string,
  request: StatusChangeRequest,
): Promise<ApiOutcome<ApplicationDetail, StatusChangeField>> {
  return call(
    `${BASE}/${encodeURIComponent(applicationNumber)}/status-changes`,
    postJson(request),
  )
}

/** POST /api/card-applications/{applicationNumber}/corrections（contracts 7） */
export function correct(
  applicationNumber: string,
  request: CorrectionRequest,
): Promise<ApiOutcome<ApplicationDetail, CorrectionField>> {
  return call(
    `${BASE}/${encodeURIComponent(applicationNumber)}/corrections`,
    postJson(request),
  )
}

/** POST の本文。CSRF のトークン（Cookie XSRF-TOKEN）を、送るたびに読み直して付ける（004 contracts/auth-api.md） */
function postJson(body: unknown): RequestInit {
  return {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...csrfHeaders() },
    body: JSON.stringify(body),
  }
}

type ProblemBody<F extends string> = {
  title?: string
  detail?: string
  errors?: FieldError<F>[]
}

/**
 * API を呼び、結果の種類に分ける。分割払い・リボ払いの shared/postSimulation と違い、404 と 409 を返すので、この機能の中に書く
 */
async function call<R, F extends string>(
  url: string,
  init?: RequestInit,
): Promise<ApiOutcome<R, F>> {
  try {
    const response = await fetch(url, init)
    if (response.ok) {
      const result = await readJson<R>(response)
      return { kind: 'success', result }
    }
    if (response.status === 401) {
      return { kind: 'unauthorized' }
    }
    if (response.status === 404) {
      return { kind: 'notFound' }
    }
    if (response.status === 400 || response.status === 409) {
      const body = await readJson<ProblemBody<F>>(response)
      if (response.status === 409) {
        return {
          kind: 'conflict',
          title: body.title ?? CONFLICT_TITLE,
          detail: body.detail ?? CONFLICT_DETAIL,
        }
      }
      // errors のない 400（本文が JSON として読めない）は、画面からは起きないので予期しないエラーとする
      if (body.errors) {
        return { kind: 'inputError', errors: body.errors }
      }
    }
    return { kind: 'unexpectedError' }
  } catch {
    return { kind: 'unexpectedError' }
  }
}
