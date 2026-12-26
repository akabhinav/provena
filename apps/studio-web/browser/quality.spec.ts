import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("a builder sees how good an agent is, sets a goal, and compares two versions", async ({ page }) => {
  test.setTimeout(150_000);
  await signIn(page, "asha");
  await page.getByRole("link", { name: "New agent" }).click();
  await page.getByRole("button", { name: "Start from an example" }).click();
  await page.getByLabel("Name", { exact: true }).fill(`Quality ${Date.now()}`);
  await page.getByRole("dialog").getByText("Policy assistant", { exact: true }).click();
  await page.getByRole("button", { name: "Create" }).click();
  await page.getByRole("link", { name: "Quality", exact: true }).click();
  await expect(page.getByText("Not tested yet")).toBeVisible();

  await test.step("The first version passes, and each score has a reason", async () => {
    await page.getByLabel("What changed in this version").fill("The first version");
    await page.getByRole("button", { name: "Test the draft" }).click();
    await expect(page.getByText("Version 1 is good enough to publish")).toBeVisible({ timeout: 60_000 });
    await expect(page.getByText("Task done", { exact: true })).toBeVisible();
    await expect(page.getByText("Nothing to improve was found.").first()).toBeVisible();
  });

  await test.step("An own metric with a goal stops the next version", async () => {
    await page.getByRole("link", { name: "What we measure" }).click();
    await page.getByRole("button", { name: "Measure something else" }).click();
    await page.getByLabel("Name", { exact: true }).fill("Our tone");
    await page
      .getByLabel("What is good, and what costs points?")
      .fill("It greets by name, or else score low");
    await page.getByLabel("Goal for Our tone").check();
    await page.getByRole("button", { name: "Save", exact: true }).click();
    await expect(page.getByText("Saved. It counts from the next version")).toBeVisible();
    await page.getByRole("link", { name: "Overview" }).click();
    await page.getByLabel("What changed in this version").fill("It must greet people");
    await page.getByRole("button", { name: "Test the draft" }).click();
    await expect(page.getByText("Version 2 is not good enough yet")).toBeVisible({ timeout: 60_000 });
    await expect(page.getByText(/"Our tone" got 30 of 100, but needs 70/).first()).toBeVisible();
  });

  await test.step("The comparison names what got worse", async () => {
    await page.getByRole("link", { name: "Compare versions" }).click();
    await expect(page.getByText(/got worse in version 2/)).toBeVisible();
    await expect(page.getByText("Got worse").first()).toBeVisible();
  });
});
