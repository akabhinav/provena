import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("an admin limits the money for models", async ({ page }) => {
  await signIn(page, "lena");
  await page.goto("/admin");
  await page.getByLabel("Most in a month").fill("5000");
  await page.getByLabel("Currency").selectOption("INR");
  const form = page.locator("form").filter({ has: page.getByLabel("Most in a month") });
  await form.getByRole("button", { name: "Save" }).click();
  await expect(page.getByRole("meter")).toBeVisible();
  await form.getByRole("button", { name: "Remove" }).click();
  await expect(page.getByRole("meter")).toBeHidden();
});

test("an admin sees what a shorter time deletes, before saving it", async ({ page }) => {
  await signIn(page, "lena");
  await page.goto("/admin/privacy");
  await page.getByLabel("Keep runs").selectOption("30");
  await expect(page.getByText("Runs older than 30 days are deleted")).toBeVisible();
  await expect(page.getByRole("button", { name: "Save and delete older runs" })).toBeVisible();
});

test("a person who left is erased", async ({ page }) => {
  const last = `Rao ${Date.now()}`;
  await signIn(page, "dev");
  await page.goto("/admin/people");
  await page.getByRole("button", { name: "Invite" }).click();
  await page.getByLabel("First name").fill("Uma");
  await page.getByLabel("Last name").fill(last);
  await page.getByLabel("Email").fill(`uma.${Date.now()}@example.com`);
  await page.getByRole("dialog").getByRole("button", { name: "Invite" }).click();
  const row = page.getByRole("listitem").filter({ hasText: last });
  await row.getByRole("button").click();
  await page.getByRole("button", { name: "Block sign-in" }).click();
  await expect(row.getByText("Blocked")).toBeVisible();
  await row.getByRole("button").click();
  await page.getByRole("button", { name: "Erase this person" }).click();
  await page.getByRole("button", { name: "Erase for good" }).click();
  await expect(row).toBeHidden();
  await page.goto("/admin/privacy");
  // The data goes within seconds, and the list looks again every five.
  await expect(page.getByText("Done").first()).toBeVisible({ timeout: 20_000 });
});
