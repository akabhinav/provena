import { describe, expect, it } from "vitest";
import { safeBack } from "./back";

const STUDIO = "https://studio.example.com";

describe("the page after the sign-in", () => {
  it.each(["/", "/agents/7?tab=runs", "/runs"])("keeps %s", (page) => {
    expect(safeBack(page, STUDIO)).toBe(page);
  });

  it.each([
    null,
    "",
    "https://evil.example",
    "//evil.example",
    "/\\evil.example",
    "/\t/evil.example",
    "/\n/evil.example",
    "/.//evil.example",
    "/x/..//evil.example",
    "javascript:alert(1)",
  ])("never leaves the studio for %j", (page) => {
    expect(safeBack(page, STUDIO)).toBe("/");
  });
});
