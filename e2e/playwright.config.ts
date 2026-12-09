import { defineConfig, devices } from '@playwright/test'
import { E2E_STAFF } from './tests/testStaff'

// scripts/run.sh から流す（E2E 用の DB を作ってから、ここでアプリを起動する）
const APP_PORT = 8081 // 開発で動かすアプリ（8080）とぶつからないようにする
const baseURL = `http://localhost:${APP_PORT}`

export default defineConfig({
  testDir: './tests',
  // お試しのあいだは Chromium だけ、1つずつ流す（DB を共有するため）
  workers: 1,
  fullyParallel: false,
  retries: 0,
  forbidOnly: true,
  reporter: [['list']],
  use: {
    baseURL,
    trace: 'retain-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: {
    command: `java -jar "${process.env.E2E_JAR}"`,
    url: `${baseURL}/actuator/health`,
    // 前の回のアプリが残っていたら、それを使わずに失敗させる（古い jar で流さないため）
    reuseExistingServer: false,
    timeout: 120_000,
    // アプリのログ（起動の失敗の理由も）は stdout に出る。CI では、落ちた理由を後から見られるように出す。
    // 手元では、テストの結果が読みにくくならないように出さない（GitHub Actions は CI=true を付ける）
    stdout: process.env.CI ? 'pipe' : 'ignore',
    stderr: 'pipe',
    env: {
      SERVER_PORT: String(APP_PORT),
      DB_HOST: 'localhost',
      DB_PORT: process.env.E2E_DB_PORT ?? '5433',
      DB_NAME: 'card_payment_e2e',
      DB_USERNAME: 'card_payment_e2e',
      DB_PASSWORD: 'card_payment_e2e',
      APP_INITIAL_STAFF_LOGIN_ID: E2E_STAFF.loginId,
      APP_INITIAL_STAFF_NAME: E2E_STAFF.name,
      APP_INITIAL_STAFF_PASSWORD: E2E_STAFF.password,
    },
  },
})
