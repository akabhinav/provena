"use client";

import { useEffect, useMemo, useRef, type RefObject } from "react";
import {
  Background,
  BackgroundVariant,
  Controls,
  Handle,
  Position,
  ReactFlow,
  ReactFlowProvider,
  useReactFlow,
  type Connection,
  type NodeProps,
} from "@xyflow/react";
import {
  BookOpen,
  Bot,
  Box,
  Brain,
  CircleAlert,
  Clock,
  Flag,
  Gauge,
  GraduationCap,
  Layers,
  PenLine,
  Play,
  Repeat,
  RotateCcw,
  Split,
  Users,
  Vote,
  Wrench,
  type LucideIcon,
} from "lucide-react";
import { toGraph, type PartKind, type PartNode } from "./graph";
import type { Draft } from "./use-draft";
import { cn } from "@/lib/cn";
import type { StepKind } from "@/lib/types";

const ICONS: Record<PartKind, LucideIcon> = {
  start: Play,
  agent: Bot,
  tool: Wrench,
  knowledge: BookOpen,
  team: Users,
  sandbox: Box,
  memory: Brain,
  skill: GraduationCap,
  finish: Gauge,
  step: Split,
};
const STEP_ICONS: Record<StepKind, LucideIcon> = {
  tool: Wrench,
  model: PenLine,
  agent: Bot,
  together: Layers,
  each: Repeat,
  vote: Vote,
  repeat: RotateCcw,
  wait: Clock,
  decision: Split,
  end: Flag,
};
const STRIPES = { plain: "bg-line", accent: "bg-accent", good: "bg-good", warn: "bg-warn", bad: "bg-bad" };

/** The dots where the lines of a part begin and end. */
function Handles({ data }: { data: PartNode["data"] }) {
  const isStep = data.kind === "step";
  return (
    <>
      {(isStep || !data.isEnd) && (
        <Handle type="target" position={isStep ? Position.Top : Position.Left} isConnectable={isStep} />
      )}
      {data.kind === "agent" && (
        <Handle id="down" type="source" position={Position.Bottom} isConnectable={false} />
      )}
      {data.kind === "finish" && (
        <Handle id="up" type="target" position={Position.Top} isConnectable={false} />
      )}
      {!data.isEnd && (
        <Handle
          id="next"
          type="source"
          position={isStep ? Position.Bottom : Position.Right}
          isConnectable={isStep}
        />
      )}
      {data.canFail && <Handle id="on_failure" type="source" position={Position.Right} title="If it fails" />}
      {data.hasOtherwise && (
        <Handle
          id="otherwise"
          type="source"
          position={Position.Right}
          title={data.step === "repeat" ? "If no round was good" : "If no"}
        />
      )}
      {data.step === "repeat" && (
        <Handle id="back_to" type="source" position={Position.Left} title="Back to" />
      )}
    </>
  );
}

function Part({ data, selected }: NodeProps<PartNode>) {
  const Icon = data.step ? STEP_ICONS[data.step] : ICONS[data.kind];
  return (
    <div
      className={cn(
        "relative flex w-56 items-center gap-3 overflow-hidden rounded-lg border border-line bg-surface py-3 pr-3 pl-4 shadow-sm transition-shadow hover:shadow-md",
        selected && "border-accent ring-2 ring-accent/30",
        data.problems > 0 && "border-bad",
      )}
    >
      <span className={cn("absolute inset-y-0 left-0 w-1", STRIPES[data.tone])} />
      <Icon className="size-4 shrink-0 text-muted" aria-hidden />
      <span className="min-w-0 flex-1">
        <span className="block truncate font-medium">{data.title}</span>
        <span className="block truncate text-xs text-muted">{data.text}</span>
      </span>
      {data.problems > 0 && (
        <CircleAlert className="size-4 text-bad" aria-label={`${data.problems} problems`} />
      )}
      <Handles data={data} />
    </div>
  );
}

/**
 * The panels beside the picture open and close, and the whole agent stays in view when they do. A
 * picture that is too large to read that way shows the selected part, or its beginning, at a size that can be read.
 */
function KeepInView({ box, selected }: { box: RefObject<HTMLDivElement | null>; selected: string }) {
  const { fitView, getNode, getNodes, getNodesBounds, getZoom, setCenter } = useReactFlow();
  const latest = useRef(selected);
  useEffect(() => {
    latest.current = selected;
  }, [selected]);
  useEffect(() => {
    if (!box.current) return;
    const show = async () => {
      await fitView(FIT);
      const { width, height } = getNodesBounds(getNodes());
      const { clientWidth = 0, clientHeight = 0 } = box.current ?? {};
      const fits = width * getZoom() <= clientWidth && height * getZoom() <= clientHeight;
      const chosen = getNode(latest.current);
      const focus = chosen ?? getNode("steps/0");
      // The first step stands near the top edge, because everything else is below it.
      const down = chosen ? 32 : (clientHeight / getZoom()) * 0.42;
      if (!fits && focus)
        await setCenter(focus.position.x + 112, focus.position.y + down, { zoom: getZoom() });
    };
    // One frame later, so that the picture has measured its new size first.
    const observer = new ResizeObserver(() => requestAnimationFrame(() => void show()));
    observer.observe(box.current);
    return () => observer.disconnect();
  }, [box, fitView, getNode, getNodes, getNodesBounds, getZoom, setCenter]);
  return null;
}

const FIT = { padding: "6%", minZoom: 0.6, maxZoom: 1.1 } as const;
const NODE_TYPES = { part: Part };

interface Props {
  draft: Draft;
  selected: string;
  onSelect: (part: string) => void;
}

export function Canvas({ draft, selected, onSelect }: Props) {
  const { spec, problems, set } = draft;
  const graph = useMemo(() => toGraph(spec, problems), [spec, problems]);
  const box = useRef<HTMLDivElement>(null);
  const nodes = graph.nodes.map((node) => ({ ...node, selected: node.id === selected }));
  // A new line between two steps is an edit of the spec, like everything else in this picture.
  const connect = ({ source, sourceHandle, target }: Connection) => {
    const next = spec.steps?.[Number(target.split("/")[1])];
    if (next && source !== target) set(`/${source}/${sourceHandle ?? "next"}`, next.id);
  };
  return (
    <div ref={box} className="size-full">
      <ReactFlowProvider>
        <ReactFlow
          key={graph.nodes.length}
          nodes={nodes}
          edges={graph.edges}
          nodeTypes={NODE_TYPES}
          onNodeClick={(_, node) => onSelect(node.id)}
          onConnect={connect}
          nodesDraggable={false}
          fitView
          minZoom={0.2}
          fitViewOptions={FIT}
          aria-label="Picture of the agent"
        >
          <KeepInView box={box} selected={selected} />
          <Background variant={BackgroundVariant.Dots} gap={20} size={1.5} />
          <Controls showInteractive={false} />
        </ReactFlow>
      </ReactFlowProvider>
    </div>
  );
}
