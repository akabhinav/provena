import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("a thumb down on a real answer becomes a test case", async ({ page }) => {
  test.setTimeout(120_000);
  await signIn(page, "asha");
  await page.getByRole("link", { name: "New agent" }).click();
  await page.getByRole("button", { name: "Start from an example" }).click();
  await page.getByLabel("Name", { exact: true }).fill(`Real runs ${Date.now()}`);
  await page.getByRole("dialog").getByText("Policy assistant", { exact: true }).click();
  await page.getByRole("button", { name: "Create" }).click();
  const tabs = page.getByRole("navigation", { name: "Agent" });
  await tabs.getByRole("link", { name: "Quality" }).click();

  await test.step("The first version goes live, and the judge looks at every run", async () => {
    await page.getByLabel("What changed in this version").fill("The first version");
    await page.getByRole("button", { name: "Test the draft" }).click();
    await page.getByRole("link", { name: "Publish it" }).click({ timeout: 60_000 });
    await page.getByRole("button", { name: "Publish" }).click();
    await tabs.getByRole("link", { name: "Quality" }).click();
    await page.getByRole("link", { name: "Real runs" }).click();
    await expect(page.getByText("Nothing to look at")).toBeVisible();
    await page.getByLabel("The judge measures").selectOption("Every run");
    await page.getByLabel("Tell us when a metric falls below").fill("70");
    await page.getByRole("button", { name: "Save", exact: true }).click();
    await expect(page.getByText("Saved. It counts from the next run")).toBeVisible();
  });

  await test.step("Somebody does not like an answer and says why", async () => {
    await tabs.getByRole("link", { name: "Try it" }).click();
    await page.getByLabel("Task", { exact: true }).fill("How many days of leave do I get?");
    await page.getByRole("button", { name: "Send" }).click();
    await page.getByRole("button", { name: "No", exact: true }).click({ timeout: 60_000 });
    await page.getByLabel("What was wrong?").fill("It must say how to ask for leave");
    await page
      .locator("form")
      .filter({ has: page.getByLabel("What was wrong?") })
      .getByRole("button")
      .click();
    await expect(page.getByText("Thank you")).toBeVisible();
  });

  await test.step("The run waits for a look, with the comment and the scores", async () => {
    await tabs.getByRole("link", { name: "Quality" }).click();
    await page.getByRole("link", { name: "Real runs" }).click();
    await expect(page.getByText("Somebody did not like it")).toBeVisible();
    await expect(page.getByText("It must say how to ask for leave")).toBeVisible();
    await expect(page.getByText("How good is it in real work?")).toBeVisible();
    await page.getByRole("button", { name: "Suggest a fix" }).click();
    await expect(page.getByRole("dialog")).toContainText("Always name the document that you used");
    await page.getByRole("button", { name: "Accept" }).click();
    await expect(page.getByText("The draft is changed")).toBeVisible();
    await page.getByRole("button", { name: "Not good, make a test case" }).click();
    await expect(page.getByText("How many days of leave do I get?").first()).toBeVisible();
    await expect(page).toHaveURL(/quality\/cases/);
  });
});
