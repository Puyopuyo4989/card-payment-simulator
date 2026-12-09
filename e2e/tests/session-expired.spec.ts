import { expect, test } from '@playwright/test'
import { createReviewingApplication, getDetailByApi, loginByApi } from './api'
import { loginByUi, openApplicationTab } from './ui'

/**
 * 004 spec US3-4・US3-5・FR-009：ログインの期限が切れたあとに状態を変えようとすると、変更は行われず、
 * 期限が切れたことが分かるメッセージとともにログインの画面が出る。ログインし直すと一覧が出る。
 *
 * 30分を待つ代わりに、ブラウザの Cookie JSESSIONID だけを消して、サーバーから見てログインしていない状態にする。
 * Cookie XSRF-TOKEN は残す（期限切れでも、セッションとは別のこのトークンは消えないため。tasks T048 の注記）。
 */
test('期限が切れたあとに状態を変えると、変更されずに期限切れのログインの画面になる', async ({
  page,
  request,
}) => {
  await loginByApi(request)
  const reviewing = await createReviewingApplication(request)

  await openApplicationTab(page)
  await loginByUi(page)
  await page
    .getByRole('button', { name: reviewing.applicationNumber, exact: true })
    .click()
  await page.getByRole('radio', { name: '承認' }).check()

  // 期限切れにする
  await page.context().clearCookies({ name: 'JSESSIONID' })
  const { cookies } = await page.context().storageState()
  expect(cookies.map((cookie) => cookie.name)).toContain('XSRF-TOKEN')

  await page.getByRole('button', { name: '決定する' }).click()

  await expect(
    page.getByText('ログインの期限が切れました。もう一度ログインしてください'),
  ).toBeVisible()
  await expect(page.getByRole('heading', { name: 'ログイン' })).toBeVisible()

  // 変更は行われていない
  const detail = await getDetailByApi(request, reviewing.applicationNumber)
  expect(detail.status).toBe('UNDER_REVIEW')
  expect(detail.version).toBe(reviewing.version)

  // ログインし直すと、期限切れの前の詳細ではなく、一覧が出る
  await loginByUi(page)
  await expect(page.getByRole('heading', { name: '状態の変更' })).toHaveCount(0)
  await expect(
    page.getByRole('button', {
      name: reviewing.applicationNumber,
      exact: true,
    }),
  ).toBeVisible()
})
