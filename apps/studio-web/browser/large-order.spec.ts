import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("people see how the agents of a large order talk, and who may talk to whom", async ({ browser }) => {
  test.setTimeout(180_000);
  const builder = await (await browser.newContext()).newPage();
  const manager = await (await browser.newContext()).newPage();
  await signIn(builder, "asha");
  await signIn(manager, "meera");

  await test.step("The many agents of a project have their own place among the examples", async () => {
    await builder.getByRole("main").getByRole("link", { name: "New agent" }).click();
    await builder.getByRole("button", { name: "Start from an example" }).click();
    const dialog = builder.getByRole("dialog");
    await expect(dialog.getByText("Margin guard", { exact: true })).toBeHidden();
    await dialog.getByRole("button", { name: "Large project" }).click();
    await expect(dialog.getByText("Margin guard", { exact: true })).toBeVisible();
    await builder.screenshot({ path: "test-results/large-project.png" });
    await dialog.getByRole("button", { name: "Cancel" }).click();
  });

  await test.step("The builder decides who may talk to whom", async () => {
    await builder.goto("/agents");
    await builder
      .getByRole("link", { name: /^Large customer order/ })
      .first()
      .click();
    await builder.locator(".react-flow__node", { hasText: "Finds a price that the customer" }).click();
    await expect(builder.getByLabel("margin-guard")).toBeChecked();
    await expect(builder.getByLabel("tax-adviser")).not.toBeChecked();
    await builder.screenshot({ path: "test-results/large-order-member.png" });
  });

  await test.step("The conversation grows while the agents work", async () => {
    await builder.getByRole("link", { name: "Try it" }).click();
    const number = 1000 + (Date.now() % 1000);
    await builder.getByLabel("Task").fill(`{"request_id": "BIG-${number}"}`);
    await builder.getByRole("button", { name: "Send" }).click();
    await builder.goto("/runs");
    await builder
      .getByRole("link", { name: new RegExp(`request_id.*BIG-${number}`) })
      .first()
      .click();
    const talk = builder.getByRole("region", { name: "What the agents said to each other" });
    await expect(talk.getByText("We can give at most 11 percent", { exact: false })).toBeVisible({
      timeout: 60_000,
    });
    await talk.getByRole("button", { name: "Margin guard" }).click();
    await expect(talk.getByText("Check customer CU-1")).toBeHidden();
    await expect(talk.getByText("Then I offer 11 percent", { exact: false })).toBeVisible();
    await builder.screenshot({ path: "test-results/large-order-talk.png", fullPage: true });
  });

  await test.step("A manager still decides about each action", async () => {
    await manager.goto("/approvals");
    await expect(manager.getByText("orders.confirm").first()).toBeVisible({ timeout: 30_000 });
    await manager.screenshot({ path: "test-results/large-order-approval.png" });
    await builder.getByRole("button", { name: "Stop" }).click();
    // Every agent first ends the step that it is in.
    await expect(builder.getByText("Stopped", { exact: true }).first()).toBeVisible({ timeout: 30_000 });
  });
});
