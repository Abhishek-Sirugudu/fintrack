import { expect, test } from '@playwright/test'
import path from 'node:path'

const mailpitUrl = process.env.MAILPIT_URL || 'http://localhost:8025'

async function fetchVerificationLink(email: string): Promise<string> {
  for (let attempt = 0; attempt < 15; attempt++) {
    const res = await fetch(`${mailpitUrl}/api/v1/messages`)
    if (res.ok) {
      const payload = (await res.json()) as {
        messages?: Array<{ ID: string; To?: Array<{ Address: string }> }>
      }
      const match = payload.messages?.find((m) =>
        m.To?.some((to) => to.Address.toLowerCase() === email.toLowerCase()),
      )
      if (match) {
        const msgRes = await fetch(`${mailpitUrl}/api/v1/message/${match.ID}`)
        const msg = (await msgRes.json()) as { Text?: string }
        const urlMatch = msg.Text?.match(/https?:\/\/[^\s]+\/verify-email\?token=[^\s]+/)
        if (urlMatch) {
          return urlMatch[0]
        }
      }
    }
    await new Promise((resolve) => setTimeout(resolve, 1000))
  }
  throw new Error(`Verification email not found in Mailpit for ${email}`)
}

test('full user flow: register, verify email, account, transaction, edit, import, budget alert, mobile', async ({
  page,
}) => {
  const unique = Date.now()
  const username = `e2e_${unique}`
  const email = `e2e_${unique}@example.com`
  const password = 'StrongPassword!123'

  await page.goto('/register')
  await page.getByLabel(/username/i).fill(username)
  await page.getByLabel(/email/i).fill(email)
  await page.getByLabel(/^password/i).fill(password)
  await page.getByRole('button', { name: /create account/i }).click()

  const verifyUrl = await fetchVerificationLink(email)
  await page.goto(verifyUrl)
  await expect(page.getByText(/verified/i)).toBeVisible()

  await page.goto('/login')
  await page.getByLabel(/username/i).fill(username)
  await page.getByLabel(/^password/i).fill(password)
  await page.getByRole('button', { name: /sign in/i }).click()
  await expect(page).toHaveURL('/')

  await page.goto('/accounts')
  await page.getByRole('button', { name: /add account/i }).click()
  await page.getByLabel(/account name/i).fill('Main Checking')
  await page.getByLabel(/opening balance/i).fill('1000')
  await page.getByRole('button', { name: /create account/i }).click()
  await expect(page.getByText('Main Checking')).toBeVisible()

  await page.goto('/transactions')
  await page.getByRole('button', { name: /add transaction/i }).click()
  await page.getByLabel(/amount/i).fill('125.00')
  await page.getByLabel(/merchant/i).fill('Publix')
  await page.getByRole('button', { name: /create transaction/i }).click()
  await expect(page.getByText('Publix')).toBeVisible()

  await page.getByText('Publix').first().click()
  await page.getByRole('button', { name: /edit/i }).click()
  await page.getByLabel(/merchant/i).fill('Publix Market')
  await page.getByRole('button', { name: /save changes/i }).click()
  await expect(page.getByText('Publix Market')).toBeVisible()

  await page.goto('/imports')
  const csvPath = path.resolve(
    process.cwd(),
    '../examples/imports/demo-transactions.csv',
  )
  await page.locator('input[type="file"]').setInputFiles(csvPath)
  await page.getByRole('button', { name: /upload/i }).click()
  await expect(page).toHaveURL(/importId=\d+/)

  await page.goto('/budgets')
  await page.getByRole('button', { name: /create budget/i }).click()
  await page.getByLabel(/monthly limit/i).fill('50')
  await page.getByRole('button', { name: /save budget/i }).click()

  await page.goto('/notifications')
  await expect(page.getByRole('heading', { name: /notifications/i })).toBeVisible()

  await page.setViewportSize({ width: 390, height: 844 })
  await page.goto('/')
  const overflow = await page.evaluate(
    () => document.documentElement.scrollWidth > window.innerWidth,
  )
  expect(overflow).toBe(false)
})
