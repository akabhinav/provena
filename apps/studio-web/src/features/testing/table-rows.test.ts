import { expect, test } from "vitest";
import { rowsWith } from "./table-rows";

const TABLE = [
  ["question", "answer"],
  ["How much leave?", "24 days"],
  ["No answer", ""],
  ["Too long", "x".repeat(2000)],
];

test("only rows with both texts are used, and the others are counted", () => {
  expect(rowsWith(TABLE, 0, 1)).toEqual({ rows: [{ input: "How much leave?", answer: "24 days" }], left: 2 });
});

test("one column cannot be the question and the answer", () => {
  expect(rowsWith(TABLE, 0, 0).rows).toEqual([]);
});
