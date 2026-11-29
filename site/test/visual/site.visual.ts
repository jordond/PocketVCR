// Compares each page with its committed baseline in __screenshots__/. Baselines are
// Linux renders from CI: a pull request whose pages change gets new ones from the accept
// box in its visual comment.
import { expect, test } from '@playwright/test'
import { PAGES } from './pages'

for (const { name, path } of PAGES) {
  test(name, async ({ page }) => {
    await page.goto(path, { waitUntil: 'networkidle' })
    await page.evaluate(() => document.fonts.ready)
    await expect(page).toHaveScreenshot(`${name}.png`, { fullPage: true })
  })
}
