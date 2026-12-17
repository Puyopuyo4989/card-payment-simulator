import { expect, type APIRequestContext } from '@playwright/test'
import { E2E_STAFF } from './testStaff'

/**
 * テストの準備と「ほかの担当者の操作」を、画面ではなく API で行う補助（ADR 0016）。
 * POST には CSRF のトークン（Cookie XSRF-TOKEN の値をヘッダー X-XSRF-TOKEN に）が要る（004 contracts/auth-api.md）。
 * トークンはログインのたびに変わるので、送る直前に Cookie から読む。
 */
async function csrfHeader(request: APIRequestContext) {
  const { cookies } = await request.storageState()
  const token = cookies.find((cookie) => cookie.name === 'XSRF-TOKEN')?.value
  expect(token, 'Cookie XSRF-TOKEN がない').toBeTruthy()
  return { 'X-XSRF-TOKEN': decodeURIComponent(token!) }
}

/** E2E の担当者でログインする。ログインの前に GET /api/auth/me（401）で CSRF のトークンを受け取る */
export async function loginByApi(request: APIRequestContext) {
  await request.get('/api/auth/me')
  const response = await request.post('/api/auth/login', {
    headers: await csrfHeader(request),
    form: { loginId: E2E_STAFF.loginId, password: E2E_STAFF.password },
  })
  expect(response.status()).toBe(200)
}

type Detail = { applicationNumber: string; status: string; version: number }

async function postJson(
  request: APIRequestContext,
  path: string,
  data: object,
  expectedStatus: number,
): Promise<Detail> {
  const response = await request.post(path, {
    headers: await csrfHeader(request),
    data,
  })
  expect(response.status(), `${path} の応答`).toBe(expectedStatus)
  return response.json()
}

/** 申込を1件登録し、「申込 → 審査中」まで進める。値は架空（原則IV） */
export async function createReviewingApplication(request: APIRequestContext) {
  const created = await postJson(
    request,
    '/api/card-applications',
    {
      nameKanji: 'テスト 太郎',
      nameKana: 'テスト　タロウ',
      birthDate: '1990-04-01',
      annualIncome: '450',
      employerName: 'テスト株式会社',
      phoneNumber: '0000000000',
      // 006 の3項目（架空の値。006 research.md R8）
      desiredCreditLimit: '50',
      otherMonthlyRepayment: '0',
      yearsOfService: '3',
    },
    201,
  )
  const number = created.applicationNumber
  const reviewing = await postJson(
    request,
    `/api/card-applications/${number}/status-changes`,
    { toStatus: 'UNDER_REVIEW', version: String(created.version) },
    200,
  )
  expect(reviewing.status).toBe('UNDER_REVIEW')
  return reviewing
}

/** 申込を1件登録し、「申込 → 審査中 → 承認」まで進める */
export async function createApprovedApplication(request: APIRequestContext) {
  const reviewing = await createReviewingApplication(request)
  const approved = await postJson(
    request,
    `/api/card-applications/${reviewing.applicationNumber}/status-changes`,
    { toStatus: 'APPROVED', version: String(reviewing.version) },
    200,
  )
  expect(approved.status).toBe('APPROVED')
  return approved
}

/** 申込の詳細を API で読む（画面の操作のあと、サーバーの状態を確かめるため） */
export async function getDetailByApi(
  request: APIRequestContext,
  applicationNumber: string,
): Promise<Detail> {
  const response = await request.get(
    `/api/card-applications/${applicationNumber}`,
  )
  expect(response.status()).toBe(200)
  return response.json()
}

/** ほかの担当者の操作として、先に差し戻す */
export async function correctByApi(
  request: APIRequestContext,
  applicationNumber: string,
  version: number,
) {
  const corrected = await postJson(
    request,
    `/api/card-applications/${applicationNumber}/corrections`,
    { correctionReason: 'E2E：先に差し戻す', version: String(version) },
    200,
  )
  expect(corrected.status).toBe('UNDER_REVIEW')
}
