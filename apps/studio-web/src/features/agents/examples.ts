import type { Domain, Template } from "@/lib/templates";
import type { Tool } from "@/lib/types";
import { DOMAIN_WORDS, TYPE_WORDS } from "@/lib/words";

export type Shown = Domain | "all" | "ready" | "project" | "memory" | "nothing";

export const CHOICES: { shown: Shown; title: string }[] = [
  { shown: "all", title: "All examples" },
  { shown: "ready", title: "Works at once" },
  ...(Object.keys(DOMAIN_WORDS) as Domain[]).map((shown) => ({ shown, title: DOMAIN_WORDS[shown] })),
  { shown: "memory", title: "Memory" },
  { shown: "project", title: "Large project" },
  { shown: "nothing", title: "Start from nothing" },
];

/** Needs no app and no documents, so it can answer right after the first click. */
function worksAtOnce({ spec }: Template): boolean {
  const needs = [spec.tools, spec.knowledge, spec.steps, spec.team, spec.memory];
  return spec.type === "assistant" && needs.every((need) => !need || Object.keys(need).length === 0);
}

/** The many small agents of a large project would hide all other examples, so only its lead stands there. */
export function isShown(template: Template, shown: Shown, words: string): boolean {
  const { domain, project, spec, title, summary } = template;
  const text = `${title} ${summary} ${DOMAIN_WORDS[domain]}`.toLowerCase();
  if (
    !words
      .toLowerCase()
      .split(/\s+/)
      .every((word) => text.includes(word))
  )
    return false;
  if (shown === "ready") return worksAtOnce(template);
  if (shown === "project") return !!project;
  if (shown === "memory") return !!spec.memory;
  return (!project || !!spec.team) && (shown === "all" || domain === shown);
}

/** Says before the start what is still missing, so that nobody is surprised in the builder. */
export function noteFor(template: Template, tools?: Tool[]): string {
  const { domain, spec } = template;
  const missing = (spec.tools ?? []).filter((grant) => !tools?.some((tool) => tool.name === grant.name));
  const kind = `${DOMAIN_WORDS[domain]}, ${TYPE_WORDS[spec.type].title.toLowerCase()}`;
  if (worksAtOnce(template)) return `${kind}. Works at once`;
  return tools && missing.length > 0 ? `${kind}. ${missing.length} tools to connect first` : kind;
}
