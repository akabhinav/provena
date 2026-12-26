import { expect, test, type Page } from "@playwright/test";
import { signIn } from "./people";

const TICKET = `{"ticket_id": "TK-2"}`;
const TOOL_ANSWERS = {
  "tickets.get": {
    ticket_id: "TK-2",
    customer: "Karan",
    text: "The charger caught fire. This is dangerous!",
  },
  "tickets.assign": { status: "done" },
  "messages.send": { status: "done" },
};

test("a person builds a workflow with branches from nothing, and it does real work", async ({ browser }) => {
  test.setTimeout(240_000);
  const name = `Safety desk ${Date.now()}`;
  const builder = await (await browser.newContext()).newPage();
  await signIn(builder, "asha");

  await test.step("It starts empty, and the first step reads the ticket", async () => {
    await builder.getByRole("link", { name: "New agent" }).click();
    await builder.getByRole("button", { name: "Start from an example" }).click();
    await builder.getByLabel("Name", { exact: true }).fill(name);
    await builder.getByRole("button", { name: "Start from nothing" }).click();
    await builder.getByRole("dialog").getByText("Workflow", { exact: true }).click();
    await builder.getByRole("button", { name: "Create" }).click();
    await addStep(builder, "Use a tool", { title: "Read the ticket", shortName: "ticket" });
    await builder.getByRole("combobox", { name: "Tool", exact: true }).selectOption("tickets.get");
    await builder.getByLabel("ticket id").fill("{{input.ticket_id}}");
  });

  await test.step("A model judges the ticket and gives named values", async () => {
    await addStep(builder, "Let a model write", { title: "Judge the ticket", shortName: "look" });
    await builder
      .getByLabel("What to write")
      .fill("Say if somebody could be hurt, and which team must act. Ticket: {{steps.ticket.text}}");
    await builder.getByLabel("Give named values instead of a text").check();
    await builder.getByLabel("Name of value 1").fill("urgent");
    await builder.getByLabel("Kind of value 1").selectOption("Yes or no");
    await builder.getByRole("button", { name: "Add a value" }).click();
    await builder.getByLabel("Name of value 2").fill("team");
  });

  await test.step("A decision needs two things to be true", async () => {
    await addStep(builder, "Decide", { title: "Is it dangerous?", shortName: "danger" });
    await builder.getByLabel("This value").fill("{{steps.look.urgent}}");
    await builder.getByLabel("Other value").fill("true");
    await builder.getByRole("button", { name: "Add a comparison" }).click();
    await builder.getByLabel("This value").last().fill("{{steps.look.team}}");
    await builder
      .getByRole("combobox", { name: "Comparison", exact: true })
      .last()
      .selectOption("is not empty");
  });

  await test.step("If yes, two things happen at the same time", async () => {
    await addStep(builder, "Do several at once", { title: "Act on both sides", shortName: "act" });
    await builder.getByRole("button", { name: "Add a part" }).click();
    await builder.getByRole("combobox", { name: "Tool or agent" }).selectOption("tickets.assign");
    await builder.getByLabel("ticket id").fill("{{steps.ticket.ticket_id}}");
    await builder.getByRole("textbox", { name: "team", exact: true }).fill("{{steps.look.team}}");
    await builder.getByLabel("is urgent").fill("true");
    await builder.getByRole("button", { name: "Add a part" }).click();
    const second = builder.getByRole("group", { name: "Part 2" });
    await second.getByRole("combobox", { name: "Tool or agent" }).selectOption("messages.send");
    await second.getByRole("textbox", { name: "to", exact: true }).fill("safety@example.com");
    await second
      .getByRole("textbox", { name: "text", exact: true })
      .fill("Please call {{steps.ticket.customer}} now.");
  });

  await test.step("Every way has its own end", async () => {
    await addStep(builder, "End", { title: "Safe", shortName: "safe" });
    await builder.getByLabel("Answer").fill("The {{steps.look.team}} team has the ticket.");
    await part(builder, "Is it dangerous?").click();
    await addStep(builder, "End", { title: "Usual way", shortName: "usual" });
    await builder.getByLabel("Answer").fill("This ticket can wait in the usual line.");
    await part(builder, "Is it dangerous?").click();
    await builder.getByLabel("If no").selectOption("Usual way");
    await part(builder, "Act on both sides").click();
    await addStep(builder, "End", { title: "Not done", shortName: "not_done" });
    await builder.getByLabel("Answer").fill("A person must look at this. {{steps.act.error}}");
    await part(builder, "Act on both sides").click();
    await builder.getByLabel("If it fails, or a person says no").selectOption("Not done");
    await expect(builder.getByText("The design is complete")).toBeVisible();
    await expect(builder.getByText("Saved", { exact: true })).toBeVisible();
    await builder.screenshot({ path: "test-results/complex-project.png" });
  });

  await test.step("It gets a test case, passes and goes live", async () => {
    await builder.getByRole("link", { name: "Quality", exact: true }).click();
    await builder.getByRole("link", { name: "Test cases" }).first().click();
    await builder.getByRole("button", { name: "New case" }).click();
    await builder.getByLabel("Name", { exact: true }).fill("A dangerous product");
    await builder.getByLabel("Task for the agent").fill(TICKET);
    await builder.getByLabel("What the tools answer").fill(JSON.stringify(TOOL_ANSWERS));
    await builder.getByLabel("It must use").fill("tickets.assign\nmessages.send");
    await builder.getByLabel("In this case a person approves the action").check();
    await builder.getByRole("button", { name: "Confirm the case" }).click();
    await expect(builder.getByText("Confirmed", { exact: true })).toBeVisible();
    await builder.getByRole("link", { name: "Releases" }).click();
    await builder.getByLabel("What changed in this version").fill("The first version");
    await builder.getByRole("button", { name: "Test the draft" }).click();
    await builder.getByRole("button", { name: "Publish" }).click({ timeout: 120_000 });
    await expect(builder.getByText("Version 1 suggests")).toBeVisible();
  });

  await test.step("A manager approves both parts, and the run ends", async () => {
    await builder.getByRole("link", { name: "Try it" }).click();
    await builder.getByLabel("Task").fill(TICKET);
    await builder.getByRole("button", { name: "Send" }).click();
    await expect(builder.getByText("Needs a person")).toBeVisible({ timeout: 40_000 });
    const manager = await (await browser.newContext()).newPage();
    await signIn(manager, "meera");
    await manager.getByRole("link", { name: /^Approvals/ }).click();
    const cards = manager.getByRole("article", { name: `${name} wants to do this` });
    await expect(cards).toHaveCount(2);
    await cards.first().getByRole("button", { name: "Approve" }).click();
    await expect(cards).toHaveCount(1);
    await cards.first().getByRole("button", { name: "Approve" }).click();
    await expect(builder.getByText("The product team has the ticket.")).toBeVisible({ timeout: 40_000 });
  });
});

/** A new step stands behind the selected one, and its settings open at once. */
async function addStep(page: Page, kind: string, { title, shortName }: { title: string; shortName: string }) {
  await page.getByRole("button", { name: kind, exact: true }).click();
  await expect(page.getByRole("heading", { name: kind })).toBeVisible();
  await page.getByLabel("Title").fill(title);
  await page.getByLabel("Short name").first().fill(shortName);
}

function part(page: Page, title: string) {
  return page.locator(".react-flow__node", { hasText: title });
}
