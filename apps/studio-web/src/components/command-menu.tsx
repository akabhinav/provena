"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { Command } from "cmdk";
import { Bot, Plus } from "lucide-react";
import { pagesFor } from "./shell";
import type { Me } from "@/lib/me";
import type { AgentSummary } from "@/lib/types";
import { useRead } from "@/lib/use-api";

const OPEN = "provena:open-menu";
export const openCommandMenu = () => window.dispatchEvent(new Event(OPEN));

/** Reach every page and every agent from the keyboard. */
export function CommandMenu() {
  const router = useRouter();
  const [isOpen, setOpen] = useState(false);
  const agents = useRead<AgentSummary[]>("studio", "agents", { when: isOpen }).data ?? [];
  const me = useRead<Me>("studio", "me").data;
  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if (event.key.toLowerCase() === "k" && (event.metaKey || event.ctrlKey)) {
        event.preventDefault();
        setOpen((before) => !before);
      }
    };
    const onOpen = () => setOpen(true);
    window.addEventListener("keydown", onKey);
    window.addEventListener(OPEN, onOpen);
    return () => {
      window.removeEventListener("keydown", onKey);
      window.removeEventListener(OPEN, onOpen);
    };
  }, []);
  const go = (path: string) => {
    setOpen(false);
    router.push(path);
  };
  const row =
    "flex cursor-pointer items-center gap-2.5 rounded-md px-3 py-2 aria-selected:bg-accent-soft aria-selected:text-accent";
  return (
    <Command.Dialog
      open={isOpen}
      onOpenChange={setOpen}
      label="Go to"
      overlayClassName="fixed inset-0 z-40 bg-black/40"
      contentClassName="fixed top-[15dvh] left-1/2 z-50 w-[min(34rem,calc(100vw-2rem))] -translate-x-1/2 overflow-hidden rounded-xl border border-line bg-surface shadow-xl"
    >
      <Command.Input
        placeholder="Type a page or an agent"
        className="w-full border-b border-line bg-transparent px-4 py-3 outline-none"
      />
      <Command.List className="max-h-80 overflow-y-auto p-2">
        <Command.Empty className="px-3 py-6 text-center text-muted">Nothing found</Command.Empty>
        <Command.Item className={row} onSelect={() => go("/agents?new=1")}>
          <Plus className="size-4" aria-hidden /> New agent
        </Command.Item>
        {pagesFor(me).map((page) => (
          <Command.Item key={page.path} className={row} onSelect={() => go(page.path)}>
            <page.icon className="size-4" aria-hidden /> {page.title}
          </Command.Item>
        ))}
        {agents.map((agent) => (
          <Command.Item
            key={agent.agentId}
            value={`${agent.name} ${agent.shortName}`}
            className={row}
            onSelect={() => go(`/agents/${agent.agentId}`)}
          >
            <Bot className="size-4" aria-hidden /> {agent.name}
          </Command.Item>
        ))}
      </Command.List>
    </Command.Dialog>
  );
}
