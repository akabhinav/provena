import { expect, test } from "vitest";
import { placeOf } from "./proposal";

test("a place in the design has a name that people know", () => {
  expect(placeOf("/role")).toBe("Instructions");
  expect(placeOf("/tools/2/acts_alone_up_to/max")).toBe("Tool 3, acts alone up to, max");
  expect(placeOf("/limits/steps")).toBe("Limits, steps");
  expect(placeOf("/skills")).toBe("Skill");
});
