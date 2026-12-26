import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("an admin invites a colleague and blocks the account again", async ({ page }) => {
  const last = `Nair ${Date.now()}`;
  await signIn(page, "dev");
  await page.goto("/admin/people");
  await page.getByRole("button", { name: "Invite" }).click();
  await page.getByLabel("First name").fill("Ravi");
  await page.getByLabel("Last name").fill(last);
  await page.getByLabel("Email").fill(`ravi.${Date.now()}@example.com`);
  await page.getByLabel("Manager").check();
  await page.getByRole("dialog").getByRole("button", { name: "Invite" }).click();
  const row = page.getByRole("listitem").filter({ hasText: last });
  await expect(row.getByText("Invited")).toBeVisible();
  await expect(row.getByText("Builder, Manager")).toBeVisible();
  await row.getByRole("button").click();
  await page.getByRole("button", { name: "Block sign-in" }).click();
  await expect(row.getByText("Blocked")).toBeVisible();
});
