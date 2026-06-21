import { test, expect } from '@playwright/test'

// Smoke test: an unauthenticated visit redirects to the login page.
// Requires the dev server running (playwright.config starts it) and the backend up.
test('unauthenticated root redirects to login', async ({ page }) => {
  await page.goto('/')
  await expect(page).toHaveURL(/\/login/)
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible()
})
