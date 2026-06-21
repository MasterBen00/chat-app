import { test, expect, type Browser, type Page } from '@playwright/test'

/**
 * Generates the README screenshots into ../docs/images. Not a behavior test —
 * run it against the live stack to refresh the marketing/intro shots.
 */
// Opt-in: run with CAPTURE_SCREENSHOTS=1 to refresh README images. Skipped in normal CI.
test('capture README screenshots', async ({ browser, request }) => {
  test.skip(!process.env.CAPTURE_SCREENSHOTS, 'screenshot generator (set CAPTURE_SCREENSHOTS=1)')
  test.slow()
  const ts = Date.now()
  const VIEW = { width: 1340, height: 860 }

  async function register(name: string, display: string) {
    const res = await request.post('/api/v1/auth/register', {
      data: { email: `${name}@x.com`, username: name, displayName: display, password: 'passw0rd1' },
    })
    expect(res.ok(), `register ${name} -> ${res.status()}`).toBeTruthy()
    return (await res.json()).refreshToken as string
  }
  async function session(browser: Browser, rt: string): Promise<Page> {
    const ctx = await browser.newContext({ viewport: VIEW })
    const page = await ctx.newPage()
    await page.goto('/login')
    await page.evaluate((t) => {
      localStorage.setItem('chat.refreshToken', t as string)
      localStorage.setItem('chat.onboarded', '1')
    }, rt)
    await page.goto('/')
    await expect(page.getByText('Your messages')).toBeVisible()
    return page
  }

  const aliceRt = await register(`alice${ts}`, 'Alice Rivera')
  const bobRt = await register(`bob${ts}`, 'Bob Chen')
  const alice = await session(browser, aliceRt)
  const bob = await session(browser, bobRt)

  // Alice opens a chat with Bob and they exchange a few messages.
  await alice.getByRole('button', { name: 'New conversation' }).click()
  await alice.getByPlaceholder('Search people…').fill(`bob${ts}`)
  await alice.getByText('Bob Chen').first().click()
  const composerA = alice.getByPlaceholder('Write a message…')
  await composerA.fill('Hey Bob! Are we still on for the 3pm sync?')
  await composerA.press('Enter')

  await bob.reload()
  await bob.getByText('Alice Rivera').first().click()
  const composerB = bob.getByPlaceholder('Write a message…')
  await composerB.fill('Yep — joining now. Pushing the build first.')
  await composerB.press('Enter')
  await composerA.fill('Nice. The new design looks great 🔥')
  await composerA.press('Enter')
  await composerB.fill('Thanks! Dark mode just shipped too.')
  await composerB.press('Enter')

  // Reply, so the screenshot shows a quoted reply.
  const lastFromBob = alice.locator('[data-testid=message]', { hasText: 'Dark mode' }).first()
  await lastFromBob.hover()
  await lastFromBob.getByRole('button', { name: 'Reply' }).click()
  await composerA.fill('Love it — sharing the link now.')
  await composerA.press('Enter')

  await expect(alice.getByText('Love it — sharing the link now.')).toBeVisible()
  await alice.waitForTimeout(800) // let receipts settle to "seen"

  // 1) Populated chat (light)
  await alice.screenshot({ path: '../docs/images/chat-light.png' })

  // 2) Same, dark mode
  await alice.getByRole('button', { name: 'Switch to dark mode' }).click()
  await alice.waitForTimeout(300)
  await alice.screenshot({ path: '../docs/images/chat-dark.png' })

  // 3) Conversation details panel
  await alice.getByRole('button', { name: 'Conversation details' }).click()
  await alice.waitForTimeout(300)
  await alice.screenshot({ path: '../docs/images/details.png' })

  // 4) Login screen
  const guest = await browser.newContext({ viewport: VIEW })
  const guestPage = await guest.newPage()
  await guestPage.goto('/login')
  await expect(guestPage.getByText('Welcome back')).toBeVisible()
  await guestPage.screenshot({ path: '../docs/images/login.png' })

  // 5) First-run onboarding tour
  const fresh = await browser.newContext({ viewport: VIEW })
  const freshPage = await fresh.newPage()
  await freshPage.goto('/login')
  await freshPage.getByRole('link', { name: 'Create an account' }).click()
  await freshPage.getByPlaceholder('Alice Wonder').fill('Sam Lee')
  await freshPage.getByPlaceholder('alice', { exact: true }).fill(`sam${ts}`)
  await freshPage.getByPlaceholder('a@b.com').fill(`sam${ts}@x.com`)
  await freshPage.getByPlaceholder('At least 8 characters').fill('passw0rd1')
  await freshPage.getByRole('button', { name: 'Create account' }).click()
  await expect(freshPage.getByText('Welcome to Ember')).toBeVisible()
  await freshPage.waitForTimeout(300)
  await freshPage.screenshot({ path: '../docs/images/onboarding.png' })
})
