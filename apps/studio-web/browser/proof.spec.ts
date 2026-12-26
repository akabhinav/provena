import { readFile } from "node:fs/promises";
import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("a manager says how long the work takes by hand and sees what was saved", async ({ page }) => {
  await signIn(page, "meera");
  await page.goto("/value");
  await page.getByRole("button", { name: "Numbers for Invoice checker" }).click();
  await page.getByLabel("Minutes that a person needs for one case").fill("20");
  await page.getByLabel("Minutes that a person needs to decide one approval").fill("2");
  await page.getByLabel("What an hour of this work costs").fill("450");
  await page.getByRole("button", { name: "Save", exact: true }).click();

  const row = page.getByRole("row", { name: /^Invoice checker/ });
  await expect(row).toContainText("20 min");
  await expect(row).not.toContainText("?");
  await expect(page.getByText("Not known yet")).toBeHidden();
});

test("an admin downloads the report for an auditor", async ({ page }) => {
  await signIn(page, "dev");
  await page.goto("/admin/log");
  await page.getByRole("link", { name: "Report for auditors" }).click();

  await expect(page.getByRole("heading", { name: /^Live agents/ })).toBeVisible();
  await expect(page.getByRole("heading", { name: /^Decisions of people/ })).toBeVisible();
  const download = page.waitForEvent("download");
  await page.getByRole("button", { name: "Whole log (CSV)" }).click();
  const file = await download;
  expect(file.suggestedFilename()).toMatch(/^provena-log-.*\.csv$/);
  expect(await readFile(await file.path(), "utf8")).toContain("Time,Who,What,About,Details");
});
