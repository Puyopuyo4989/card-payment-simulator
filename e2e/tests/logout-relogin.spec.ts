import { expect, test } from '@playwright/test'
import { loginByUi, openApplicationTab } from './ui'

/**
 * 004 spec US3-1・FR-007、tasks T048：ログアウトの応答は Cookie XSRF-TOKEN を消すだけで、新しい値を入れない。
 * 画面は、ログアウトのあと GET /api/auth/me で新しいトークンを受け取ってからログインの画面を出すので、
 * すぐもう一度ログインしても 403 にならない（2026-12-04 の画面の確認で確かめた動きを、本物のブラウザの Cookie で守る）。
 */
test('ログアウトして、すぐもう一度ログインしても403にならずにログインできる', async ({
  page,
}) => {
  await openApplicationTab(page)
  await loginByUi(page)

  await page.getByRole('button', { name: 'ログアウト' }).click()
  await expect(page.getByRole('heading', { name: 'ログイン' })).toBeVisible()
  await expect(
    page.getByText('ログインの期限が切れました。もう一度ログインしてください'),
  ).toHaveCount(0)

  // 403 になると「ログインできませんでした。もう一度お試しください」が出て、ログイン中の表示にならない
  const loginResponse = page.waitForResponse('**/api/auth/login')
  await loginByUi(page)
  expect((await loginResponse).status()).toBe(200)
  await expect(
    page.getByText('ログインできませんでした。もう一度お試しください'),
  ).toHaveCount(0)
})
