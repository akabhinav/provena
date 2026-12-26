import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("a builder gives an agent rules that a second model checks", async ({ page }) => {
  await signIn(page, "asha");
  await page.goto("/agents");
  await page
    .getByRole("link", { name: /Policy assistant/ })
    .first()
    .click();
  const never = page.getByRole("textbox", { name: "Never do this" });
  await never.fill("Promise a salary");
  await never.press("Enter");
  await expect(page.getByRole("button", { name: "Remove: Promise a salary" })).toBeVisible();
  await expect(never).toHaveValue("");
  if (process.env.SHOTS) await page.screenshot({ path: `${process.env.SHOTS}/rules.png` });
  await page.getByRole("button", { name: "Remove: Promise a salary" }).click();
  await expect(page.getByText("Promise a salary")).toBeHidden();
});
