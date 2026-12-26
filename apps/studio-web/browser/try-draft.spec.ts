import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("a builder tries the agent beside its design, before any test", async ({ page }) => {
  await signIn(page, "asha");
  await page.goto("/agents/new");
  await page.getByRole("button", { name: "Start from an example" }).click();
  await page.getByLabel("Name", { exact: true }).fill(`Tried ${Date.now()}`);
  await page.getByRole("dialog").getByText("Invoice checker", { exact: true }).click();
  await page.getByRole("button", { name: "Create" }).click();
  await page.getByRole("tab", { name: "Try it" }).click();
  await expect(page.getByText("Nothing real is read or changed there.")).toBeVisible();
  await page.getByLabel("Task", { exact: true }).fill("Check invoice INV-9999");
  await page.getByRole("button", { name: "Send" }).last().click();
  await expect(page.getByText("Invoice INV-9999 matches its purchase order. I scheduled")).toBeVisible();
});

test("on a phone, a menu leads to every page", async ({ page }) => {
  await signIn(page, "asha");
  await page.setViewportSize({ width: 390, height: 844 });
  await expect(page.getByRole("link", { name: "Knowledge" })).toBeHidden();
  await page.getByRole("button", { name: "Open the menu" }).click();
  await page.getByRole("link", { name: "Knowledge" }).click();
  await expect(page.getByRole("heading", { name: "Knowledge" })).toBeVisible();
  await expect(page).toHaveTitle("Knowledge | Provena");
  await expect(page.getByRole("button", { name: "Open the menu" })).toBeVisible();
});
