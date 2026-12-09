import { expect, type Page } from '@playwright/test'
import { E2E_STAFF } from './testStaff'

/** 申込管理のタブを開く */
export async function openApplicationTab(page: Page) {
  await page.goto('/')
  await page.getByRole('tab', { name: '申込管理' }).click()
}

/** ログインの画面で、E2E の担当者でログインし、ログインできたことを確かめる */
export async function loginByUi(page: Page) {
  await page.getByLabel('ログインID').fill(E2E_STAFF.loginId)
  await page.getByLabel('パスワード').fill(E2E_STAFF.password)
  await page.getByRole('button', { name: 'ログイン', exact: true }).click()
  await expect(page.getByText(`ログイン中：${E2E_STAFF.name}`)).toBeVisible()
}
