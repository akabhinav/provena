import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("a person says what an agent should do, agrees to a plan, and teaches it a skill", async ({ page }) => {
  test.setTimeout(150_000);
  const name = `Planned ${Date.now()}`;
  await signIn(page, "asha");

  await test.step("One wish and one question lead to a plan", async () => {
    // The home page takes the wish, and the plan starts without asking for it again.
    await page
      .getByLabel("What should a new agent do?")
      .fill("Check each invoice against its purchase order and prepare the payment");
    await page.getByRole("button", { name: "Make a plan" }).click();
    await page.getByRole("button", { name: "A manager, every time" }).click();
    await page.getByRole("button", { name: "Show me the plan" }).click();
    await expect(page.getByText("What it never does")).toBeVisible();
    await expect(page.getByText("Asks a person first, manager decides").first()).toBeVisible();
    await expect(page.getByLabel("The amount is too high")).toBeChecked();
  });

  await test.step("The person changes the plan and agrees to it", async () => {
    await page.getByLabel("What should be different?").fill("Always name the supplier");
    await page.getByRole("button", { name: "Change the plan" }).click();
    await expect(page.getByLabel("What should be different?")).toHaveValue("");
    await page.getByLabel("Name", { exact: true }).fill(name);
    await page.getByRole("button", { name: "Create this agent" }).click();
    await expect(page.getByText("The design is complete")).toBeVisible();
    await expect(page.locator(".react-flow__node", { hasText: "Foreign suppliers" })).toBeVisible();
  });

  await test.step("It learns another skill, and the prompt shows only when to use it", async () => {
    await page.getByLabel("Add something that it can use").selectOption("skill");
    await page.getByLabel("Name", { exact: true }).fill("Late invoices");
    await page.getByLabel("When to use it").fill("an invoice came too late");
    await page.getByLabel("How to do it").fill("Say sorry first.");
    await expect(page.getByText("Saved", { exact: true })).toBeVisible();
    await page.locator(".react-flow__node", { hasText: name }).click();
    await page.getByRole("button", { name: "See the whole prompt" }).click();
    await expect(page.getByRole("dialog")).toContainText("- Late invoices: an invoice came too late");
    await expect(page.getByRole("dialog")).not.toContainText("Say sorry first.");
    await page.getByRole("button", { name: "Close" }).click();
  });

  await test.step("The copilot writes the instructions better, if the person accepts", async () => {
    await page.getByRole("button", { name: "Write it better" }).click();
    await page.getByRole("button", { name: "Accept" }).click();
    await expect(page.getByText("Saved", { exact: true })).toBeVisible();
  });
});

test("an admin writes rules for every agent", async ({ page }) => {
  await signIn(page, "dev");
  await page.goto("/admin");
  const rules = page.getByLabel("Rules for every agent");
  const before = await rules.inputValue();
  const save = page.locator("form", { has: rules }).getByRole("button", { name: "Save" });
  await rules.fill(`Write in simple English. ${Date.now()}`);
  await save.click();
  await expect(page.getByText("Still at work with other rules")).toBeVisible();
  await rules.fill(before);
  await save.click();
  await expect(save).toBeDisabled();
});
