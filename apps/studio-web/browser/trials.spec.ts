import { expect, test } from "@playwright/test";
import { signIn } from "./people";

const OLD_CASES = `number,what came in,what people did
1,Check invoice INV-1001,Paid it
2,Check invoice INV-1002,Paid it by mistake
3,Check invoice INV-1003,Paid it after a call`;

test("a person tries an agent on old cases and sees who was right", async ({ page }) => {
  await signIn(page, "asha");
  await page.goto("/agents");
  await page
    .getByRole("link", { name: /^Invoice checker/ })
    .first()
    .click();
  await page.getByRole("link", { name: "Quality", exact: true }).click();
  await page.getByRole("link", { name: "Past work" }).click();
  await page.getByRole("button", { name: "New trial" }).click();
  await page.getByLabel("Name", { exact: true }).fill("Invoices of March");
  await page.getByLabel("Or paste the rows").fill(OLD_CASES);
  await page.getByRole("combobox", { name: "What came in" }).selectOption("what came in");
  await expect(page.getByText("3 cases are ready.")).toBeVisible();
  await page.getByRole("button", { name: "Start", exact: true }).click();

  await expect(page.getByRole("heading", { name: "Invoices of March" })).toBeVisible();
  await expect(page.getByText("2 of 3").first()).toBeVisible({ timeout: 60_000 });
  await expect(page.getByText("After asking a person")).toBeVisible();

  await page.getByLabel("Hide the cases with the same decision").check();
  await expect(page.getByText("Paid it by mistake")).toBeVisible();
  await expect(page.getByText("Paid it after a call")).toBeHidden();
  await page.getByRole("button", { name: "Agent was right" }).click();
  await expect(page.getByText("The agent was right")).toBeVisible();
  await expect(page.getByText("Decided by Asha Rao")).toBeVisible();
});
