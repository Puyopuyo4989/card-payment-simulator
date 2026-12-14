import { expect, test } from '@playwright/test'

/**
 * 004 spec FR-023（tasks T063）：アプリにない場所をブラウザで開くと、Spring Boot の既定のエラーの画面（Whitelabel Error Page）ではなく、
 * アプリのエラーの画面が出る。/login は、ログインしていなくても開ける場所（Spring Security のログインの設定）なので、ここで確かめる。
 * 500 の画面は、わざと誤りを起こす場所が本番のアプリにないため、バックエンドのテスト（ErrorPageTest）だけで確かめる。
 */
test('ログインしていないときに /login を開くと、アプリの「ページが見つかりません」の画面が出る', async ({
  page,
}) => {
  const response = await page.goto('/login')

  expect(response?.status()).toBe(404)
  await expect(page.getByRole('heading', { name: 'ページが見つかりません' })).toBeVisible()
  await expect(page.getByText('Whitelabel')).toHaveCount(0)

  await page.getByRole('link', { name: 'トップに戻る' }).click()
  await expect(page.getByRole('tab', { name: '分割払い' })).toBeVisible()
})
