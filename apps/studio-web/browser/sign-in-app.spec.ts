import { expect, test } from "@playwright/test";
import { signIn } from "./people";

const NOTES = `${process.env.BUSINESS_ADDRESS ?? "http://localhost:9300"}/notes/mcp`;

test("an admin signs in at an app, and its tools are there", async ({ page }) => {
  const name = `notes_${Date.now().toString(36)}`;
  await signIn(page, "lena");
  await page.goto("/tools");
  await page.getByRole("button", { name: "Connect an app" }).click();
  await page.getByRole("button", { name: /Another app/ }).click();
  await page.getByLabel("Kind").selectOption("MCP");
  await page.getByLabel("Short name").fill(name);
  await page.getByLabel("Address", { exact: true }).fill(NOTES);
  await page.getByLabel("Sign-in").selectOption("I sign in at the app");
  await page.getByRole("button", { name: "Connect", exact: true }).click();
  await page.getByRole("link", { name: "Refuse" }).click();
  await expect(page.getByText("You said no at the app").first()).toBeVisible();

  await page.goto("/tools");
  await page.getByRole("button", { name: "Connect an app" }).click();
  await page.getByRole("button", { name: /Another app/ }).click();
  await page.getByLabel("Kind").selectOption("MCP");
  await page.getByLabel("Short name").fill(name);
  await page.getByLabel("Address", { exact: true }).fill(NOTES);
  await page.getByLabel("Sign-in").selectOption("I sign in at the app");
  await page.getByRole("button", { name: "Connect", exact: true }).click();
  await page.getByRole("link", { name: "Allow" }).click();
  await expect(page.getByRole("button", { name: new RegExp(name) })).toBeVisible();
  // Other apps of this company may stand on the page too.
  const ofThisApp = (label: string) =>
    page
      .locator("div")
      .filter({ has: page.getByRole("button", { name: new RegExp(name) }) })
      .filter({ has: page.getByRole("button", { name: label }) })
      .last()
      .getByRole("button", { name: label });
  await ofThisApp("Sign in again").click();
  await page.getByRole("link", { name: "Allow" }).click();
  await expect(page).toHaveURL(/\/tools$/);

  page.on("dialog", (dialog) => dialog.accept());
  await ofThisApp("Disconnect").click();
  await expect(page.getByRole("button", { name: new RegExp(name) })).toBeHidden();
});

test("for an app that must know Provena, the steps and the right addresses are there", async ({ page }) => {
  await signIn(page, "lena");
  await page.goto("/tools");
  await page.getByRole("button", { name: "Connect an app" }).click();
  await page.getByLabel("Find an app").fill("outlook");
  if (process.env.SHOTS) await page.screenshot({ path: `${process.env.SHOTS}/find-app.png` });
  await page.getByRole("button", { name: /Microsoft 365/ }).click();
  await expect(page.getByText("/tools/signed-in")).toBeVisible();
  await page.getByLabel("Client ID").fill("client");
  await page.getByLabel("Client secret").fill("secret");
  await page.getByLabel("Directory (tenant) ID").fill("nordlicht");
  if (process.env.SHOTS) await page.screenshot({ path: `${process.env.SHOTS}/microsoft.png` });
  // The test does not talk to Microsoft. What matters is what Provena would ask there.
  const asked = page.waitForRequest(/connections\/sign-in$/);
  await page.route(/connections\/sign-in$/, (route) => route.fulfill({ json: { address: "/tools" } }));
  await page.getByRole("button", { name: "Sign in to Microsoft 365" }).click();
  const { registration, openApi } = (await asked).postDataJSON();
  expect(registration.signInUrl).toBe("https://login.microsoftonline.com/nordlicht/oauth2/v2.0/authorize");
  expect(openApi).toContain("send_mail");
});
