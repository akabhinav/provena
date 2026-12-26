import { expect, test } from "@playwright/test";
import { signIn } from "./people";

test("the home page says how things are, and fits on a phone", async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await signIn(page, "meera");
  await expect(page.getByText(/needs? you|waits? for|Nothing needs you/).first()).toBeVisible();
  await page.getByRole("button", { name: "Answer staff questions" }).click();
  await expect(page.getByLabel("What should a new agent do?")).toHaveValue(/leave and travel/);
  await expect(page.getByRole("heading", { name: "Agents at work" })).toBeVisible();
  const tooWide = () => page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
  expect(await tooWide()).toBeLessThanOrEqual(0);
});
