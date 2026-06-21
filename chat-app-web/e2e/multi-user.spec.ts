import { test, expect, type Page, type Browser } from '@playwright/test'

// A 1x1 PNG used to exercise the image-upload path.
const PNG_1x1 =
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAAC0lEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg=='

/**
 * Two real browser sessions (Alice + Bob) over the running stack. Verifies the
 * cross-client real-time behaviors that single-user automation can't: live
 * delivery, typing, read receipts, reply, edit, delete, and image upload.
 */
test('two users: live delivery, typing, receipts, reply, edit, delete, image', async ({
  browser,
  request,
}) => {
  const ts = Date.now()

  async function register(name: string) {
    const res = await request.post('/api/v1/auth/register', {
      data: { email: `${name}@x.com`, username: name, displayName: name, password: 'passw0rd1' },
    })
    expect(res.ok()).toBeTruthy()
    return (await res.json()).refreshToken as string
  }

  // Seed a session from a refresh token (skips the login UI). Set localStorage once
  // (NOT via addInitScript) so a later reload uses the app's rotated token, not the
  // original (which rotation has already revoked → reuse-detection would log out).
  async function session(browser: Browser, refreshToken: string): Promise<Page> {
    const ctx = await browser.newContext()
    const page = await ctx.newPage()
    page.on('dialog', (d) => d.accept()) // auto-accept the delete confirm()
    await page.goto('/login')
    await page.evaluate((t) => {
      localStorage.setItem('chat.refreshToken', t as string)
      localStorage.setItem('chat.onboarded', '1') // skip the first-run tour in tests
    }, refreshToken)
    await page.goto('/')
    await expect(page.getByText('Your messages')).toBeVisible()
    return page
  }

  const aliceName = `alice${ts}`
  const bobName = `bob${ts}`
  const aliceRt = await register(aliceName)
  const bobRt = await register(bobName)

  const alice = await session(browser, aliceRt)
  const bob = await session(browser, bobRt)

  // --- Alice starts a direct chat with Bob ---
  await alice.getByRole('button', { name: 'New conversation' }).click()
  await alice.getByPlaceholder('Search people…').fill(bobName)
  await alice.getByText(bobName).first().click()

  const composerA = alice.getByPlaceholder('Write a message…')
  await expect(composerA).toBeVisible()
  await composerA.fill('first message')
  await composerA.press('Enter')

  // --- Bob refreshes (picks up the new conversation + subscribes), opens it ---
  await bob.reload()
  await bob.getByText(aliceName).first().click()
  const bobMsg = (text: string) => bob.locator('[data-testid=message]').filter({ hasText: text })
  await expect(bobMsg('first message')).toBeVisible()

  // --- Live delivery (no reload) ---
  await composerA.fill('live message')
  await composerA.press('Enter')
  await expect(bobMsg('live message')).toBeVisible()

  // --- Read receipt: Bob has it open → Alice's message shows "seen" ---
  await expect(
    alice.locator('[data-testid=message]', { hasText: 'live message' }).locator('[data-receipt]'),
  ).toHaveAttribute('data-receipt', 'seen', { timeout: 10000 })

  // --- Typing indicator: Bob types → Alice sees it ---
  const composerB = bob.getByPlaceholder('Write a message…')
  await composerB.fill('Bob is composing')
  await expect(alice.getByText(/typing/i).first()).toBeVisible()

  // --- Reply: Alice replies to "first message" ---
  const firstRow = alice.locator('[data-testid=message]', { hasText: 'first message' }).first()
  await firstRow.hover()
  await firstRow.getByRole('button', { name: 'Reply' }).click()
  await composerA.fill('a threaded reply')
  await composerA.press('Enter')
  const replyRowB = bob.locator('[data-testid=message]', { hasText: 'a threaded reply' })
  await expect(replyRowB).toBeVisible()
  await expect(replyRowB).toContainText('first message') // reply preview

  // --- Edit: Alice edits "live message" ---
  const liveRow = alice.locator('[data-testid=message]', { hasText: 'live message' }).first()
  await liveRow.hover()
  await liveRow.getByRole('button', { name: 'Edit' }).click()
  // The inline edit textarea lives inside the message (the composer textarea has a placeholder).
  const editBox = alice.locator('[data-testid=message] textarea')
  await editBox.fill('edited message')
  await editBox.press('Enter')
  await expect(bobMsg('edited message')).toBeVisible()

  // --- Delete: Alice deletes "first message" ---
  await firstRow.hover()
  await firstRow.getByRole('button', { name: 'Delete' }).click()
  await expect(bob.getByText('This message was deleted')).toBeVisible()

  // --- Image upload: Alice sends an image → Bob sees it ---
  await alice
    .locator('input[type="file"][multiple]')
    .setInputFiles({ name: 'pic.png', mimeType: 'image/png', buffer: Buffer.from(PNG_1x1, 'base64') })
  await alice.getByRole('button', { name: 'Send', exact: true }).click()
  await expect(bob.locator('[data-testid=message] img').last()).toBeVisible({ timeout: 10000 })
})
