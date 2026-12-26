import { expect, test } from "vitest";
import { runTitle } from "./words";

test("the input of a program reads like words", () => {
  expect(runTitle('{"employee_id": "EMP-3"}')).toBe("employee id: EMP-3");
  expect(runTitle("{}")).toBe("Started by itself");
  expect(runTitle("Check invoice INV-1")).toBe("Check invoice INV-1");
});
