import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("a builder finds a ready-made agent and talks with it at once", async ({ page }) => {
  await signIn(page, "asha");
  await page.goto("/agents/new");
  await page.getByRole("button", { name: "Start from an example" }).click();
  await page.getByRole("button", { name: "Works at once" }).click();
  await page.getByLabel("Search the examples").fill("payslip");
  await page.getByText("Payslip explainer").click();
  await expect(page.getByRole("textbox", { name: "Name", exact: true })).toHaveValue("Payslip explainer");
  if (process.env.SHOTS) {
    await page.getByLabel("Search the examples").fill("");
    await page.screenshot({ path: `${process.env.SHOTS}/ready-agents.png` });
  }
  await page.getByRole("button", { name: "Create" }).click();
  await expect(page).toHaveURL(/\/agents\/[0-9a-f-]{36}/);
  await expect(page.getByText("Ask for a bank account number")).toBeVisible();
});
