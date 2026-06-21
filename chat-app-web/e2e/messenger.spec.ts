import { test, expect } from '@playwright/test'

// Full journey against the running stack: register → start a direct chat → send.
// A peer user is created via the API; the rest is driven through the real UI.
test('register, start a chat, and send a message', async ({ page, request }) => {
  const ts = Date.now()
  const bob = `bob${ts}`

  // Peer to chat with.
  const reg = await request.post('/api/v1/auth/register', {
    data: { email: `${bob}@x.com`, username: bob, displayName: 'Bob Peer', password: 'passw0rd1' },
  })
  expect(reg.ok()).toBeTruthy()

  // Skip the first-run welcome tour so it doesn't overlay the flow.
  await page.addInitScript(() => localStorage.setItem('chat.onboarded', '1'))

  // Register a fresh user through the UI.
  await page.goto('/login')
  await page.getByRole('link', { name: 'Create an account' }).click()
  await expect(page).toHaveURL(/\/register$/)
  await page.getByPlaceholder('Alice Wonder').fill('Alice Tester')
  await page.getByPlaceholder('alice', { exact: true }).fill(`alice${ts}`)
  await page.getByPlaceholder('a@b.com').fill(`alice${ts}@x.com`)
  await page.getByPlaceholder('At least 8 characters').fill('passw0rd1')
  await page.getByRole('button', { name: 'Create account' }).click()

  // Lands in the messenger empty state.
  await expect(page.getByText('Your messages')).toBeVisible()

  // Start a new direct conversation with Bob.
  await page.getByRole('button', { name: 'New conversation' }).click()
  await page.getByPlaceholder('Search people…').fill(bob)
  await page.getByText('Bob Peer').click()

  // Compose + send a message.
  const composer = page.getByPlaceholder('Write a message…')
  await expect(composer).toBeVisible()
  await composer.fill('hello from the e2e test')
  await composer.press('Enter')

  // The message renders in the timeline.
  await expect(page.getByText('hello from the e2e test')).toBeVisible()

  await page.screenshot({ path: 'e2e/artifacts/messenger-journey.png', fullPage: true })
})

test('first sign-in shows the welcome tour', async ({ page }) => {
  const ts = Date.now()
  await page.goto('/login')
  await page.getByRole('link', { name: 'Create an account' }).click()
  await page.getByPlaceholder('Alice Wonder').fill('Tour User')
  await page.getByPlaceholder('alice', { exact: true }).fill(`tour${ts}`)
  await page.getByPlaceholder('a@b.com').fill(`tour${ts}@x.com`)
  await page.getByPlaceholder('At least 8 characters').fill('passw0rd1')
  await page.getByRole('button', { name: 'Create account' }).click()

  // The welcome guide appears on first sign-in.
  await expect(page.getByText('Welcome to Ember')).toBeVisible()
  await page.screenshot({ path: 'e2e/artifacts/onboarding.png' })
  await page.getByRole('button', { name: 'Skip' }).click()

  // Dismissed → the messenger is usable.
  await expect(page.getByText('Welcome to Ember')).toBeHidden()
  await expect(page.getByText('Your messages')).toBeVisible()
})
