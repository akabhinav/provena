import { expect, type Page } from "@playwright/test";

/** Signs in through Keycloak, as a person does. All local accounts share one password. */
export async function signIn(page: Page, name: string) {
  await page.goto("/");
  await page.getByLabel(/username/i).fill(name);
  await page.locator("#password").fill("provena");
  await page.getByRole("button", { name: /sign in/i }).click();
  await expect(page.getByRole("heading", { name: /^Hello/ })).toBeVisible();
}
