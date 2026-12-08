import { expect, test } from '@playwright/test'
import { correctByApi, createApprovedApplication, loginByApi } from './api'
import { E2E_STAFF } from './testStaff'

/**
 * 003 spec FR-029：差し戻しで 409 になったとき、詳細が読み直されて差し戻しの欄が消えたあとも、
 * 409 のメッセージは次に操作するまで残る（2026-12-02 の画面の確認で見つかった不具合の再発を防ぐ）。
 */
test('差し戻しで409になったとき、詳細が審査中に読み直されても409のメッセージが残る', async ({
  page,
  request,
}) => {
  // 準備：承認の申込を API で作る
  await loginByApi(request)
  const approved = await createApprovedApplication(request)

  // 画面でログインし、その申込の詳細を開いて、差し戻しの確認まで進める
  await page.goto('/')
  await page.getByRole('tab', { name: '申込管理' }).click()
  await page.getByLabel('ログインID').fill(E2E_STAFF.loginId)
  await page.getByLabel('パスワード').fill(E2E_STAFF.password)
  await page.getByRole('button', { name: 'ログイン', exact: true }).click()
  await page
    .getByRole('button', { name: approved.applicationNumber, exact: true })
    .click()
  await page.getByLabel('差し戻しの理由').fill('E2E：画面から差し戻す')
  await page.getByRole('button', { name: '差し戻す', exact: true }).click()

  // 確定を押す前に、ほかの担当者が先に差し戻す（API）
  await correctByApi(request, approved.applicationNumber, approved.version)

  await page.getByRole('button', { name: '差し戻しを確定する' }).click()

  // 409 のメッセージが出て、詳細が審査中に読み直され、差し戻しの欄が消える
  const conflictMessage = page
    .getByRole('alert')
    .filter({ hasText: 'ほかの担当者が先に状態を変えました' })
  await expect(conflictMessage).toBeVisible()
  await expect(
    page.getByRole('definition').filter({ hasText: '審査中' }),
  ).toBeVisible()
  await expect(page.getByLabel('差し戻しの理由')).toHaveCount(0)

  // 読み直して欄が入れ替わったあとも、メッセージは残っている
  await expect(conflictMessage).toBeVisible()
  await expect(conflictMessage).toContainText(
    '最新の状態を確かめてから、もう一度操作してください',
  )
})
