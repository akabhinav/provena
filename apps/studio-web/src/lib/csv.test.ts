import { expect, test } from "vitest";
import { toCsv } from "./csv";

test("commas, quotes and new lines stay inside their cell", () => {
  expect(
    toCsv([
      ["a", 'say "yes", please'],
      ["two\nlines", "-5"],
    ]),
  ).toBe('a,"say ""yes"", please"\r\n"two\nlines",-5');
});

test("a cell never becomes a formula", () => {
  expect(toCsv([["=HYPERLINK(1)", "@sum", "+1 a", "-2 b"]])).toBe("'=HYPERLINK(1),'@sum,'+1 a,'-2 b");
});
