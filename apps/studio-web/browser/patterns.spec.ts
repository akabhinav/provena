import { expect, test, type Page } from "@playwright/test";
import { signIn } from "./people";

test("a person builds a vote that repeats until it is clear", async ({ page }) => {
  test.setTimeout(120_000);
  await signIn(page, "asha");

  await test.step("Three agents vote", async () => {
    await page.getByRole("link", { name: "New agent" }).click();
    await page.getByRole("button", { name: "Start from an example" }).click();
    await page.getByLabel("Name", { exact: true }).fill(`Fair vote ${Date.now()}`);
    await page.getByRole("button", { name: "Start from nothing" }).click();
    await page.getByRole("dialog").getByText("Workflow", { exact: true }).click();
    await page.getByRole("button", { name: "Create" }).click();
    await page.getByRole("button", { name: "Let agents vote", exact: true }).click();
    await page.getByLabel("Short name").first().fill("ask");
    await page.getByLabel("The question").fill("Should we buy {{input.offer}}?");
    await page.getByLabel("Choices").fill("yes\nno\nlater");
    for (const [index, name] of ["Cost judge", "Delivery judge", "Risk judge"].entries()) {
      await page.getByRole("button", { name: "Add an agent" }).click();
      await page.getByRole("combobox", { name: `Agent ${index + 1}` }).selectOption(name);
    }
  });

  await test.step("Without a clear winner they vote again", async () => {
    await page.getByRole("button", { name: "Repeat until good", exact: true }).click();
    await page.getByLabel("Short name").first().fill("again");
    await page.getByLabel("This value").fill("{{steps.ask.is_clear}}");
    await page.getByLabel("Go back to").selectOption({ index: 1 });
    await page.getByLabel("Rounds at most").fill("4");
    await page.getByRole("button", { name: "End", exact: true }).click();
    await page.getByLabel("Title").fill("Decided");
    await page.getByLabel("Answer").fill("{{steps.ask.winner}} with {{steps.ask.votes}} votes");
    await page.locator(".react-flow__node", { hasText: "Up to 4 rounds" }).click();
    await page.getByLabel("If no round was good enough").selectOption("Decided");
    await expect(page.getByText("The design is complete")).toBeVisible();
    await expect(page.getByText("Saved", { exact: true })).toBeVisible();
    await page.screenshot({ path: "test-results/vote-and-repeat.png" });
  });
});

test("a manager teaches an agent, and everybody profits until it is deleted", async ({ browser }) => {
  test.setTimeout(120_000);
  const manager = await (await browser.newContext()).newPage();
  const colleague = await (await browser.newContext()).newPage();
  await signIn(manager, "meera");
  await signIn(colleague, "asha");
  const customer = `Zz${[...String(Date.now())].map((digit) => "abcdefghij"[Number(digit)]).join("")}`;

  await openHelper(manager);
  await manager.locator(".react-flow__node", { hasText: "Memory" }).click();
  await expect(manager.getByLabel("Past cases")).toBeChecked();
  await manager.screenshot({ path: "test-results/memory-settings.png" });

  await manager.getByRole("navigation").getByRole("link", { name: "Memory", exact: true }).click();
  await manager.getByLabel("Teach it something").fill(`${customer} always wants one delivery.`);
  await manager.getByRole("button", { name: "Teach", exact: true }).click();
  const taught = manager.getByRole("listitem").filter({ hasText: `${customer} always` });
  await expect(taught).toBeVisible();
  await manager.screenshot({ path: "test-results/memory-page.png" });

  await openHelper(colleague);
  await colleague.getByRole("link", { name: "Try it" }).click();
  await colleague.getByRole("textbox", { name: "Task", exact: true }).fill(`What does ${customer} want?`);
  await colleague.getByRole("button", { name: "Send" }).click();
  await expect(colleague.getByText("I remember this:", { exact: false })).toBeVisible({ timeout: 40_000 });

  await taught.getByRole("button", { name: /^Forget/ }).click();
  await expect(taught).toBeHidden();
});

test("examples for each kind of memory stand together", async ({ page }) => {
  await signIn(page, "asha");
  await page.getByRole("main").getByRole("link", { name: "New agent" }).click();
  await page.getByRole("button", { name: "Start from an example" }).click();
  const dialog = page.getByRole("dialog");
  await dialog.getByRole("button", { name: "Memory", exact: true }).click();
  for (const kind of ["facts", "lessons", "people", "past cases"]) {
    await expect(dialog.getByText(`Memory: ${kind}`, { exact: true })).toBeVisible();
  }
  await expect(dialog.getByText("Shared memory: delay watcher", { exact: true })).toBeVisible();
  await expect(dialog.getByText("Ticket sorter", { exact: true })).toBeHidden();
  await page.screenshot({ path: "test-results/memory-examples.png" });
});

async function openHelper(page: Page) {
  await page.goto("/agents");
  await page
    .getByRole("link", { name: /^Account helper that remembers/ })
    .first()
    .click();
}
