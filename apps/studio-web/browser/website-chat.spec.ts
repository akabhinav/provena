import { createServer, type Server } from "node:http";
import { expect, test } from "@playwright/test";
import { signIn } from "./people";

const SHOP = "http://localhost:4099";
let shop: Server;
let line = "";

test.beforeAll(() => {
  shop = createServer((_, answer) => {
    answer.setHeader("content-type", "text/html");
    answer.end(`<!doctype html><title>Shop</title><body><h1>Our shop</h1>${line}</body>`);
  }).listen(4099);
});
test.afterAll(() => void shop.close());

test("a visitor of a website talks with an agent", async ({ page, browser }) => {
  await signIn(page, "dev");
  await page.goto("/agents");
  await page
    .getByRole("link", { name: /Policy assistant/ })
    .first()
    .click();
  await page.getByRole("link", { name: "Channels" }).click();
  const title = `Ask our shop ${Date.now()}`;
  await page.getByLabel("Title of the chat").fill(title);
  await page.getByLabel("Websites that show the chat").fill(SHOP);
  await page.getByRole("button", { name: "Open the channel" }).click();
  const row = page.getByRole("listitem").filter({ hasText: title });
  const address = await row.getByRole("link", { name: "Open the chat" }).getAttribute("href");
  const channel = address!.split("/").at(-1);
  line = `<script src="${new URL(page.url()).origin}/chat.js" data-channel="${channel}" async></script>`;

  // The visitor has another browser, and no account.
  const visitor = await (await browser.newContext()).newPage();
  await visitor.goto(SHOP);
  await visitor.getByRole("button", { name: "Ask us" }).click();
  const chat = visitor.frameLocator("iframe");
  await expect(chat.getByRole("heading", { name: title })).toBeVisible();
  await chat.getByLabel("Your message").fill("How many days of leave do I have?");
  await chat.getByRole("button", { name: "Send" }).click();
  await expect(chat.getByText("Writing…")).toBeHidden({ timeout: 30_000 });
  await expect(chat.getByText(/leave/i)).toHaveCount(2);
  if (process.env.SHOTS) await visitor.screenshot({ path: `${process.env.SHOTS}/website-chat.png` });

  // The next page of the website still knows the talk.
  await visitor.reload();
  await visitor.getByRole("button", { name: "Ask us" }).click();
  await expect(chat.getByText("How many days of leave do I have?")).toBeVisible();

  // Another website may not show it.
  const answer = await visitor.request.get(new URL(address!, page.url()).href);
  expect(answer.headers()["content-security-policy"]).toContain(`frame-ancestors 'self' ${SHOP}`);

  await row.getByRole("button", { name: `Close ${title}` }).click();
  await expect(row).toBeHidden();
});
