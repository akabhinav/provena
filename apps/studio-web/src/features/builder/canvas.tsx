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
  CircleAlert,
  Gauge,
  Play,
  Split,
  Users,
  Wrench,
  type LucideIcon,
} from "lucide-react";
import { toGraph, type PartKind, type PartNode } from "./graph";
import type { Draft } from "./use-draft";
import { cn } from "@/lib/cn";

const ICONS: Record<PartKind, LucideIcon> = {
  start: Play,
  agent: Bot,
  tool: Wrench,
  knowledge: BookOpen,
  team: Users,
  sandbox: Box,
  finish: Gauge,
  step: Split,
};
const STRIPES = { plain: "bg-line", accent: "bg-accent", good: "bg-good", warn: "bg-warn", bad: "bg-bad" };

function Part({ data, selected }: NodeProps<PartNode>) {
  const Icon = ICONS[data.kind];
  const isStep = data.kind === "step";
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
      <Handle type="target" position={Position.Left} isConnectable={isStep} />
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
          position={Position.Right}
          isConnectable={isStep}
          style={data.hasOtherwise ? { top: "30%" } : undefined}
        />
      )}
      {data.hasOtherwise && (
        <Handle id="otherwise" type="source" position={Position.Right} style={{ top: "70%" }} />
      )}
    </div>
  );
}

/** The panels beside the picture open and close. The whole agent stays in view when they do. */
function KeepInView({ box }: { box: RefObject<HTMLDivElement | null> }) {
  const { fitView } = useReactFlow();
  useEffect(() => {
    if (!box.current) return;
    // One frame later, so that the picture has measured its new size first.
    const observer = new ResizeObserver(() => requestAnimationFrame(() => void fitView(FIT)));
    observer.observe(box.current);
    return () => observer.disconnect();
  }, [box, fitView]);
  return null;
}

const FIT = { padding: "8%", maxZoom: 1.1 } as const;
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
    if (next) set(`/${source}/${sourceHandle === "otherwise" ? "otherwise" : "next"}`, next.id);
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
          <KeepInView box={box} />
          <Background variant={BackgroundVariant.Dots} gap={20} size={1.5} />
          <Controls showInteractive={false} />
        </ReactFlow>
      </ReactFlowProvider>
    </div>
  );
}
