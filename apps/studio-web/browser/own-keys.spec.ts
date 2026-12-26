import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("an admin brings the company's own key for a model provider", async ({ page }) => {
  await signIn(page, "lena");
  await page.goto("/admin");
  const section = page.locator("section").filter({ hasText: "Your own AI keys" });
  for (const title of ["Anthropic", "OpenAI", "Google Gemini", "Sarvam AI"]) {
    await expect(section.getByText(title, { exact: true })).toBeVisible();
  }
  await section.getByRole("button", { name: "Add key" }).last().click();
  await page.getByLabel("Key", { exact: true }).fill("unknown-to-everybody");
  await page.getByRole("button", { name: "Try it and save" }).click();
  await expect(page.getByText(/does not accept the key/)).toBeVisible();
  await page.getByLabel("Key", { exact: true }).fill("made-up-key-for-the-studio");
  await page.getByRole("button", { name: "Try it and save" }).click();
  await expect(section.getByText("In use, ends in udio")).toBeVisible();
  if (process.env.SHOTS) {
    await section.scrollIntoViewIfNeeded();
    await page.screenshot({ path: `${process.env.SHOTS}/own-keys.png` });
  }
  await section.getByRole("button", { name: "Remove" }).click();
  await expect(section.getByText(/In use/)).toBeHidden();
});
