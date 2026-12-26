import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("an invoice agent goes from an idea to a payment that a manager approved", async ({ browser }) => {
  test.setTimeout(180_000);
  const name = `Invoices ${Date.now()}`;
  const invoiceId = anInvoice();
  const builder = await (await browser.newContext()).newPage();
  await signIn(builder, "asha");

  await test.step("The builder starts from an example", async () => {
    await builder.getByRole("link", { name: "New agent" }).click();
    await builder.getByRole("button", { name: "Start from an example" }).click();
    await builder.getByLabel("Name", { exact: true }).fill(name);
    await builder.getByRole("dialog").getByText("Invoice checker", { exact: true }).click();
    await builder.getByRole("button", { name: "Create" }).click();
    await expect(builder.getByText("The design is complete")).toBeVisible();
    await expect(builder.locator(".react-flow__node", { hasText: "payments.schedule" })).toBeVisible();
  });

  await test.step("The copilot proposes an edit, and it counts only after a yes", async () => {
    await builder.getByLabel("Message to the copilot").fill("Always name the supplier in the answer");
    await builder.getByRole("button", { name: "Send" }).click();
    await builder.getByRole("button", { name: "Accept" }).click();
    await expect(builder.getByText("You accepted this")).toBeVisible();
    await expect(builder.getByText("Saved", { exact: true })).toBeVisible();
  });

  await test.step("The version passes its tests and goes live", async () => {
    await builder.getByRole("link", { name: "Releases" }).click();
    await builder.getByLabel("What changed in this version").fill("The first version");
    await builder.getByRole("button", { name: "Test the draft" }).click();
    await builder.getByRole("button", { name: "Publish" }).click({ timeout: 120_000 });
    await expect(builder.getByText("Version 1 suggests")).toBeVisible();
  });

  await test.step("The builder gives it a task", async () => {
    await builder.getByRole("link", { name: "Try it" }).click();
    await builder.getByLabel("Task").fill(`Check invoice ${invoiceId}`);
    await builder.getByRole("button", { name: "Send" }).click();
    await expect(builder.getByText("Needs a person")).toBeVisible({ timeout: 40_000 });
  });

  const manager = await (await browser.newContext()).newPage();
  await signIn(manager, "meera");
  await test.step("The manager sees the exact values and approves them", async () => {
    await manager.getByRole("link", { name: /^Approvals/ }).click();
    const card = manager.getByRole("article", { name: `${name} wants to do this` });
    await expect(card.getByText(invoiceId)).toBeVisible();
    await card.getByRole("button", { name: "Approve" }).click();
    await expect(card).toBeHidden();
  });

  await test.step("The run ends, and every step can be opened again", async () => {
    await expect(builder.getByText("Finished")).toBeVisible({ timeout: 40_000 });
    await builder.getByRole("link", { name: "See every step" }).click();
    await builder.getByRole("button", { name: /^payments\.schedule/ }).click();
    await expect(builder.getByText("What went in")).toBeVisible();
    await expect(builder.getByText(`"invoice_id": "${invoiceId}"`)).toBeVisible();
  });
});

test("a person without the right role does not get the pages of an admin", async ({ page }) => {
  await signIn(page, "asha");
  await expect(page.getByRole("link", { name: "Company" })).toBeHidden();
  await page.goto("/tools");
  await page.getByRole("button", { name: /^finance/ }).click();
  await expect(page.getByText("payments.schedule")).toBeVisible();
  await expect(page.getByRole("button", { name: "Connect an app" })).toBeHidden();
});

/** The finance simulator has open invoices with these numbers, and each one matches its order. */
function anInvoice(): string {
  return `INV-${1100 + Math.floor(Math.random() * 900)}`;
}
