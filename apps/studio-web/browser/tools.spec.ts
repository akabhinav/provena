import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("an admin finds one tool among many", async ({ page }) => {
  await signIn(page, "dev");
  await page.goto("/tools");
  const finance = page.getByRole("button", { name: /^finance/ });
  await expect(finance).toContainText("money");
  await expect(page.getByText("payments.schedule", { exact: true })).toBeHidden();

  await finance.click();
  await expect(page.getByText("payments.schedule", { exact: true })).toBeVisible();

  await page.getByLabel("Find a tool").fill("access grant");
  await expect(page.getByText("access.grant", { exact: true })).toBeVisible();
  await expect(finance).toBeHidden();
  // The app still says how much it has, because its "Disconnect" is about all of it.
  await expect(page.getByRole("button", { name: /^business/ })).toContainText(/\d\d tools/);

  await page.getByLabel("Find a tool").fill("no such tool");
  await expect(page.getByText("No tool matches")).toBeVisible();
});
