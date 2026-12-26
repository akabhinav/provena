import { expect, test } from "@playwright/test";
import { signIn } from "./people";

const HELP = `${process.env.BUSINESS_ADDRESS ?? "http://localhost:9300"}/help`;

test("a builder adds a whole website, and it stays up to date by itself", async ({ page }) => {
  await signIn(page, "asha");
  await page.goto("/knowledge");
  const name = `carrier-${Date.now().toString(36)}`;
  await page.getByRole("button", { name: "New collection" }).click();
  await page.getByLabel("Short name").fill(name);
  await page.getByRole("button", { name: "Create" }).click();
  await page.getByRole("button", { name: "Add from the web" }).click();
  await page.getByRole("textbox", { name: "Address" }).fill(HELP);
  if (process.env.SHOTS) await page.screenshot({ path: `${process.env.SHOTS}/web-add.png` });
  await page.getByRole("button", { name: "Add", exact: true }).click();
  await expect(page.getByText("Website, 3 pages")).toBeVisible({ timeout: 30_000 });
  await page.getByRole("button", { name: /Website, 3 pages/ }).click();
  await expect(page.getByRole("link", { name: "Damage" })).toBeVisible();
  await page.getByLabel("Load by itself").selectOption("Load every week");
  await expect(page.getByText("Saved")).toBeVisible();
  if (process.env.SHOTS) await page.screenshot({ path: `${process.env.SHOTS}/web-added.png` });
});
