import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("a builder opens a WhatsApp channel and sees what to enter at Meta", async ({ page }) => {
  await signIn(page, "dev");
  await page.goto("/agents");
  await page
    .getByRole("link", { name: /Policy assistant/ })
    .first()
    .click();
  await page.getByRole("link", { name: "Channels" }).click();
  await expect(page.getByRole("heading", { name: "Channels" })).toBeVisible();
  await page.getByLabel(/^From/).selectOption("WhatsApp");
  const name = `Ask HR ${Date.now()}`;
  await page.getByPlaceholder("New invoices").fill(name);
  await page.getByLabel("ID of your phone number").fill("106540352242922");
  await page.getByLabel("App secret").fill("0123456789abcdef0123456789abcdef");
  await page.getByLabel("Access token").fill("token-of-106540352242922");
  await page.getByLabel("Who may write").fill("+91 98765 43210, +49 170 1234567");
  if (process.env.SHOTS) await page.screenshot({ path: `${process.env.SHOTS}/whatsapp.png` });
  await page.getByRole("button", { name: "Open the channel" }).click();
  await expect(page.getByText(/Verify token: [0-9a-f]{32}/)).toBeVisible();
  if (process.env.SHOTS) await page.screenshot({ path: `${process.env.SHOTS}/whatsapp-made.png` });
  await page.getByRole("button", { name: `Close ${name}` }).click();
  await expect(page.getByRole("listitem").filter({ hasText: name })).toBeHidden();
});
