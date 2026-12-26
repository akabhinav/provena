import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("a wrong key leaves nothing behind, and the admin can try again", async ({ page }) => {
  await signIn(page, "lena");
  await page.goto("/tools");
  await page.getByRole("button", { name: "Connect an app" }).click();
  await page.getByRole("button", { name: /Linear/ }).click();
  await page.getByRole("button", { name: "Use a key instead" }).click();
  await page.getByLabel("API key").fill("lin_api_wrong");
  await page.getByLabel("Which one").selectOption("Only read");
  if (process.env.SHOTS) await page.screenshot({ path: `${process.env.SHOTS}/known-app.png` });
  await page.getByLabel("Short name").fill("linear_try");
  await page.getByRole("button", { name: "Connect Linear" }).click();
  // Nobody has a right key here, and this machine may not even reach the app.
  await expect(page.getByRole("button", { name: "Connect Linear" })).toBeEnabled({ timeout: 60_000 });
  await page.getByRole("button", { name: "Back" }).click();
  await expect(page.getByRole("button", { name: /Another app/ })).toBeVisible();
  if (process.env.SHOTS) await page.screenshot({ path: `${process.env.SHOTS}/known-apps.png` });
  await page.getByRole("button", { name: "Close" }).click();
  await expect(page.getByText("linear_try")).toBeHidden();
});
