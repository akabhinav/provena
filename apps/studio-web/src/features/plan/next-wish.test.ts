import { expect, test } from "vitest";
import { nextWish } from "./next-wish";

test("a wish is taken once", () => {
  nextWish.leave("Answer questions about leave");
  expect(nextWish.take()).toBe("Answer questions about leave");
  expect(nextWish.take()).toBe("");
});
