import { expect, test } from "vitest";
import { casesIn, readTable } from "./old-cases";

test("a table from a CSV file keeps commas, quotes and new lines inside a cell", () => {
  const table = readTable('\uFEFFcase,decision\r\n"Check INV-1, please","Paid ""at once""\nby bank"\r\n');
  expect(table).toEqual([
    ["case", "decision"],
    ["Check INV-1, please", 'Paid "at once"\nby bank'],
  ]);
});

test("a table that was copied from a spreadsheet has tabs, and some files have semicolons", () => {
  expect(readTable("case\tdecision\nCheck A, B\tPaid")[1]).toEqual(["Check A, B", "Paid"]);
  expect(readTable("case;decision\nCheck A, B;Paid")[1]).toEqual(["Check A, B", "Paid"]);
});

test("a row without a decision is no case", () => {
  const table = readTable("id,case,decision\n1,Check A,Paid\n2,Check B,\n\n3,Check C,Refused");
  expect(casesIn(table, 1, 2)).toEqual([
    { input: "Check A", peopleDid: "Paid" },
    { input: "Check C", peopleDid: "Refused" },
  ]);
});
