import type { AgentSpec, SpecChange } from "@/lib/types";

type Box = Record<string, unknown> | unknown[];

/** Applies edits to a copy. The rules are the same as in SpecEditor.java. */
export function applyChanges(spec: AgentSpec, changes: SpecChange[]): AgentSpec {
  const copy = structuredClone(spec);
  for (const change of changes) applyOne(copy as unknown as Box, change);
  return copy;
}

function applyOne(root: Box, { kind, path, value }: SpecChange): void {
  const keys = path
    .slice(1)
    .split("/")
    .map((key) => key.replaceAll("~1", "/").replaceAll("~0", "~"));
  const last = keys.pop() ?? "";
  let box = root;
  for (const key of keys) box = open(box, key);
  if (kind === "add") {
    const list = read(box, last);
    if (Array.isArray(list)) list.push(value);
    else write(box, last, [value]);
  } else if (kind === "set") {
    write(box, last, value);
  } else if (Array.isArray(box)) {
    box.splice(Number(last), 1);
  } else {
    delete box[last];
  }
}

function read(box: Box, key: string): unknown {
  return Array.isArray(box) ? box[Number(key)] : box[key];
}

function write(box: Box, key: string, value: unknown): void {
  if (Array.isArray(box)) box[Number(key)] = value;
  else box[key] = value;
}

/** Missing groups, such as /release, are made on the way. */
function open(box: Box, key: string): Box {
  const found = read(box, key);
  if (typeof found === "object" && found !== null) return found as Box;
  const made: Box = {};
  write(box, key, made);
  return made;
}
