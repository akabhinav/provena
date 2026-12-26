"use client";

import { AgentPanel, FinishPanel, StartPanel } from "./panel-agent";
import { KnowledgePanel, SandboxPanel, ToolPanel } from "./panel-helpers";
import { MemoryPanel } from "./panel-memory";
import { SkillPanel } from "./panel-skill";
import { StepPanel } from "./panel-step";
import { TeamPanel } from "./panel-team";
import type { Draft } from "./use-draft";

export interface PanelProps {
  draft: Draft;
  /** The place in a list, for tools, team members and steps. */
  index: number;
  onSelect: (part: string) => void;
}

const PANELS = {
  start: StartPanel,
  agent: AgentPanel,
  finish: FinishPanel,
  tools: ToolPanel,
  knowledge: KnowledgePanel,
  team: TeamPanel,
  steps: StepPanel,
  sandbox: SandboxPanel,
  memory: MemoryPanel,
  skills: SkillPanel,
};

/** Shows the settings of the part that is selected in the picture. */
export function Panel({
  draft,
  selected,
  onSelect,
}: {
  draft: Draft;
  selected: string;
  onSelect: (part: string) => void;
}) {
  const [group = "agent", index] = selected.split("/");
  const Chosen = PANELS[group as keyof typeof PANELS] ?? AgentPanel;
  return (
    <div className="space-y-4 p-4" key={selected}>
      <Chosen draft={draft} index={Number(index ?? 0)} onSelect={onSelect} />
    </div>
  );
}
