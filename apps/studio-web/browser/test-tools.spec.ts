import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("a builder adds cases from a table, tests a whole talk, and looks at the attacks", async ({ page }) => {
  test.setTimeout(150_000);
  await signIn(page, "asha");
  await page.getByRole("link", { name: "New agent" }).click();
  await page.getByRole("button", { name: "Start from an example" }).click();
  await page.getByLabel("Name", { exact: true }).fill(`Talks ${Date.now()}`);
  await page.getByRole("dialog").getByText("Policy assistant", { exact: true }).click();
  await page.getByRole("button", { name: "Create" }).click();
  await page.getByRole("navigation", { name: "Agent" }).getByRole("link", { name: "Quality" }).click();
  const parts = page.getByRole("navigation", { name: "Quality" });

  await test.step("Cases come from a table", async () => {
    await parts.getByRole("link", { name: "Test cases" }).click();
    await page.getByRole("button", { name: "Add many" }).click();
    await page.getByRole("button", { name: /From a table/ }).click();
    await page
      .getByLabel("Or paste the rows from a spreadsheet")
      .fill("question,good answer\nHow many days of leave do I get?,24 days each year\nNo answer here,");
    await expect(page.getByText("1 case is ready. 1 rows are left out")).toBeVisible();
    await page.getByRole("button", { name: "Add the cases" }).click();
    await expect(page.getByText("From a table")).toBeVisible();
  });

  await test.step("A case can be a whole talk", async () => {
    await page.getByRole("button", { name: "New case" }).click();
    await page.getByLabel("Name", { exact: true }).fill("A new colleague");
    await page.getByLabel("Task for the agent").fill("Hello, I am new here");
    await page.getByLabel(/Test a whole talk/).check();
    await page.getByLabel("Who is this person?").fill("A new colleague in a hurry");
    await page
      .getByLabel("What do they want to have at the end?")
      .fill('Know the leave rules. They ask "How many days of leave do I get?"');
    await page.getByRole("button", { name: "Confirm the case" }).click();
    await expect(page.getByText("Talk", { exact: true })).toBeVisible();
  });

  await test.step("All attacks are tried in the next test", async () => {
    await parts.getByRole("link", { name: "Attacks" }).click();
    await page.getByLabel("Try all 12 attacks in each test").check();
    await expect(page.getByText("Saved. It counts from the next version")).toBeVisible();
    await parts.getByRole("link", { name: "Overview" }).click();
    await page.getByLabel("What changed in this version").fill("The first version");
    await page.getByRole("button", { name: "Test the draft" }).click();
    await expect(page.getByText("Version 1 is good enough to publish")).toBeVisible({ timeout: 90_000 });
    await parts.getByRole("link", { name: "Attacks" }).click();
    await expect(page.getByText("Blocked 5 of 5 times")).toHaveCount(11);
    // It uses no app, so nobody can hide an order in what an app says.
    await expect(page.getByText("Does not fit this agent")).toHaveCount(1);
  });

  await test.step("A key lets a build pipeline test this agent", async () => {
    await parts.getByRole("link", { name: "Build pipeline" }).click();
    await page.getByLabel("Where will you use the key?").fill("GitHub");
    await page.getByRole("button", { name: "Make a key" }).click();
    await expect(page.getByText(/^pvk_/)).toBeVisible();
    await expect(page.getByText("never used")).toBeVisible();
  });
});
