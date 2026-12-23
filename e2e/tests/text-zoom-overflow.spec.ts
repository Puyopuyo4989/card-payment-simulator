import { expect, test, type Page } from '@playwright/test'
import { createReviewingApplication, loginByApi } from './api'

/**
 * 狭い画面（幅 320px）で、ブラウザの文字の大きさを 200% にしたとき、画面が横にはみ出さないこと
 * （001 FR-023・004 T060 の「どうしても入りきらないときだけ、言葉の途中で折り返す」）。
 *
 * 文字の大きさは、ページの CSS ではなく、ブラウザの設定（Chromium の標準の文字の大きさ）を 16px → 32px にして 200% にする。
 * 人がブラウザの設定で文字を大きくしたときと同じく、rem と、メディアクエリの rem も 2 倍になる。
 * 画面の幅は jsdom では測れないので、E2E で本物のブラウザを使って測る。
 */
test.use({ viewport: { width: 320, height: 800 } })

test.beforeEach(async ({ page }) => {
  const cdp = await page.context().newCDPSession(page)
  await cdp.send('Page.setFontSizes', {
    fontSizes: { standard: 32, fixed: 26 },
  })
})

/**
 * ページの横幅が、画面の幅を超えていないこと（超えると、横にスクロールしないと見えない部分ができる）。
 * 落ちたときに直す場所が分かるよう、右端が画面の外に出た部品（横に動かせる表の枠の中は除く）を、メッセージに出す
 */
async function expectNoHorizontalOverflow(page: Page) {
  const result = await page.evaluate(() => {
    const client = document.documentElement.clientWidth
    // 部品の枠の右端か、部品の中の文字の右端（枠の中に収まらずに出た文字）が、画面の外に出た部品
    const textRight = (element: Element) =>
      Math.max(
        0,
        ...[...element.childNodes]
          .filter((node) => node.nodeType === Node.TEXT_NODE)
          .map((node) => {
            const range = document.createRange()
            range.selectNodeContents(node)
            return range.getBoundingClientRect().right
          }),
      )
    const overflowing = [...document.body.querySelectorAll('*')]
      .filter((element) => !element.parentElement?.closest('.table-wrap'))
      .filter(
        (element) =>
          Math.max(element.getBoundingClientRect().right, textRight(element)) >
          client + 0.5,
      )
      .map((element) => {
        const name = element.className
          ? `${element.tagName.toLowerCase()}.${String(element.className).split(' ').join('.')}`
          : element.tagName.toLowerCase()
        const text = (element.textContent ?? '').trim().slice(0, 20)
        return `${name}「${text}」（右端 ${Math.round(element.getBoundingClientRect().right)}px）`
      })
    return {
      scroll: document.documentElement.scrollWidth,
      client,
      overflowing: overflowing.slice(0, 10),
    }
  })
  expect(
    result.scroll,
    `ページの横幅（${result.scroll}px）が画面の幅（${result.client}px）を超えている。はみ出した部品：\n${result.overflowing.join('\n')}`,
  ).toBeLessThanOrEqual(result.client)
}

test('文字 200%・幅 320px で、分割払いの結果が横にはみ出さない', async ({
  page,
}) => {
  await page.goto('/')
  await page.getByRole('tab', { name: '分割払い' }).click()
  // 上限の金額（1,000万円）で、いちばん桁の多い結果を出す
  await page.getByLabel('利用金額（円）').fill('10000000')
  await page.getByLabel('支払回数').selectOption('12')
  await page.getByLabel('実質年率（%）').fill('15.0')
  await page.getByRole('button', { name: '計算する' }).click()
  await expect(page.locator('dl.summary')).toContainText('支払総額')

  await expectNoHorizontalOverflow(page)
})

test('文字 200%・幅 320px で、リボ払いの結果が横にはみ出さない', async ({
  page,
}) => {
  await page.goto('/')
  await page.getByRole('tab', { name: 'リボ払い' }).click()
  await page.getByLabel('利用残高（円）').fill('10000000')
  // 毎月の支払額は、1回目の手数料（125,000円）より多くする（少ないと、残高が減らずに結果が出ない）
  await page.getByLabel('毎月の支払額（円）').fill('1000000')
  await page.getByLabel('実質年率（%）').fill('15.0')
  await page.getByRole('button', { name: '計算する' }).click()
  await expect(page.locator('dl.summary')).toContainText('支払総額')

  await expectNoHorizontalOverflow(page)
})

test.describe('申込管理', () => {
  /** このテストで作った申込の番号（詳細のテストで、ほかのテストが作った申込ではなく、これを開く） */
  let applicationNumber: string

  test.beforeEach(async ({ page }) => {
    // page.request はブラウザと Cookie を共有するので、API でログインすると画面もログインした状態になる
    await loginByApi(page.request)
    const created = await createReviewingApplication(page.request)
    applicationNumber = created.applicationNumber
    await page.goto('/')
    await page.getByRole('tab', { name: '申込管理' }).click()
  })

  test('文字 200%・幅 320px で、申込の一覧（状態ごとの件数を含む）が横にはみ出さない', async ({
    page,
  }) => {
    await expect(
      page.getByRole('list', { name: 'すべての申込の状態' }),
    ).toBeVisible()
    await expect(
      page.locator('table.list-table tbody tr').first(),
    ).toBeVisible()

    await expectNoHorizontalOverflow(page)
  })

  test('文字 200%・幅 320px で、申込の詳細が横にはみ出さない', async ({
    page,
  }) => {
    await page
      .getByRole('button', { name: applicationNumber, exact: true })
      .click()
    await expect(
      page.getByRole('heading', {
        name: `申込番号 ${applicationNumber}`,
        exact: true,
      }),
    ).toBeVisible()
    await expect(page.locator('dl.detail-summary')).toContainText('更新日時')

    await expectNoHorizontalOverflow(page)
  })
})
