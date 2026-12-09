import { expect, test } from '@playwright/test'

/**
 * 004 spec FR-002・SC-004：分割払いのシミュレーションは、ログインなしで使える。
 * ログインを入れたあとも、シミュレーションの API がログインと CSRF のトークンを求めないこと（research.md R6 案A）を、
 * 本物のブラウザの通信で確かめる。期待値は 001 spec US1-1（利用金額100,000円・12回・年率15.0%）。
 */
test('ログインせずに分割払いを計算すると、結果が出る', async ({ page }) => {
  await page.goto('/')
  await page.getByRole('tab', { name: '分割払い' }).click()

  await page.getByLabel('利用金額（円）').fill('100000')
  await page.getByLabel('支払回数').selectOption('12')
  await page.getByLabel('実質年率（%）').fill('15.0')
  await page.getByRole('button', { name: '計算する' }).click()

  const summary = page.locator('dl.summary')
  await expect(summary).toContainText('手数料の合計8,309円')
  await expect(summary).toContainText('支払総額108,309円')
  await expect(page.getByLabel('ログインID')).toHaveCount(0)
})
