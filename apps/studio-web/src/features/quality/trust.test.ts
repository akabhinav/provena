import { expect, test } from "vitest";
import { trustIn } from "./trust";

test("without any run that both have seen, nothing is claimed", () => {
  expect(trustIn({ both: 0, tooKind: 0, tooStrict: 0 }).title).toBe("Not known yet");
});

test("a few runs show a number, but do not call it good", () => {
  const trust = trustIn({ both: 4, tooKind: 1, tooStrict: 0 });
  expect(trust.title).toBe("75% the same");
  expect(trust.tone).toBe("plain");
});

test("enough runs say if the judge can be trusted, and what to change if not", () => {
  expect(trustIn({ both: 20, tooKind: 1, tooStrict: 1 }).tone).toBe("good");
  expect(trustIn({ both: 20, tooKind: 5, tooStrict: 1 }).text).toContain("too kind");
  expect(trustIn({ both: 20, tooKind: 1, tooStrict: 5 }).text).toContain("too strict");
});
