"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useState } from "react";
import { Check, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Field, Select, Textarea } from "@/components/ui/form";
import { Badge, Card, Empty, Loading, PageHead } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { Me } from "@/lib/me";
import type { MemoryKind, MemoryView } from "@/lib/memory";
import type { AgentView } from "@/lib/types";
import { ago, MEMORY_WORDS } from "@/lib/words";
import { useChange, useRead } from "@/lib/use-api";

export default function MemoryPage() {
  const { agentId } = useParams<{ agentId: string }>();
  const { data, error } = useRead<MemoryView[]>("runtime", `agents/${agentId}/memories`);
  const agent = useRead<AgentView>("studio", `agents/${agentId}`).data;
  const mayDecide = useMayDecide();
  const mayTeach = mayDecide && !!agent?.deployment;
  return (
    <div className="mx-auto max-w-3xl space-y-6 p-6 lg:p-8">
      <PageHead
        title="Memory"
        text="What this agent keeps from its runs. Correct it here if it learned something wrong."
      />
      {agent?.draft.memory && mayTeach && <Teach agentId={agentId} kinds={agent.draft.memory.kinds} />}
      {!data && <Loading error={error} />}
      {data?.length === 0 && <Nothing hasMemory={!!agent?.draft.memory} />}
      {!!data?.length && (
        <Card>
          <ul className="divide-y divide-line">
            {data.map((memory) => (
              <Memory key={memory.memoryId} memory={memory} mayDecide={mayDecide} />
            ))}
          </ul>
        </Card>
      )}
    </div>
  );
}

/** The server checks this too. Here it only hides buttons that would not work. */
function useMayDecide(): boolean {
  const roles = useRead<Me>("studio", "me").data?.roles ?? [];
  return roles.includes("manager") || roles.includes("admin");
}

function Nothing({ hasMemory }: { hasMemory: boolean }) {
  return (
    <Empty title="Nothing yet">
      {hasMemory
        ? "It fills while the live agent works. A test run never uses it."
        : "This agent has no memory. Add one in its design under “Add something that it can use”."}
    </Empty>
  );
}

function Memory({ memory, mayDecide }: { memory: MemoryView; mayDecide: boolean }) {
  const confirm = useChange(() => api.post("runtime", `memories/${memory.memoryId}/confirm`), {
    done: "The agent now trusts this",
    refresh: ["runtime"],
  });
  const remove = useChange(() => api.delete("runtime", `memories/${memory.memoryId}`), {
    done: "Forgotten",
    refresh: ["runtime"],
  });
  return (
    <li className="flex items-start gap-3 px-4 py-3">
      <div className="min-w-0 flex-1 space-y-1.5">
        <p className="break-words whitespace-pre-wrap">{memory.text}</p>
        <div className="flex flex-wrap items-center gap-2 text-xs text-muted">
          <Badge>{MEMORY_WORDS[memory.kind].title}</Badge>
          {memory.isPersonal && <Badge tone="accent">Only you see this</Badge>}
          {memory.isShared && <Badge tone="accent">Shared with other agents</Badge>}
          {!memory.isTrusted && <Badge tone="warn">Not confirmed</Badge>}
          <span>{ago(memory.createdAt)}</span>
          {memory.runId && (
            <Link className="underline" href={`/runs/${memory.runId}`}>
              Where it is from
            </Link>
          )}
          {memory.confirmedBy && <span>Confirmed by {memory.confirmedBy}</span>}
        </div>
        {!memory.isTrusted && (
          <p className="text-xs text-muted">
            The agent took this from what somebody wrote. Until a manager confirms it, it is only information.
          </p>
        )}
      </div>
      {!memory.isTrusted && mayDecide && (
        <Button small isBusy={confirm.isPending} onClick={() => confirm.mutate(undefined)}>
          <Check className="size-3.5" aria-hidden /> Confirm
        </Button>
      )}
      {(memory.isPersonal || mayDecide) && (
        <Button
          small
          look="quiet"
          aria-label={`Forget: ${memory.text.slice(0, 40)}`}
          onClick={() => remove.mutate(undefined)}
        >
          <Trash2 className="size-4" aria-hidden />
        </Button>
      )}
    </li>
  );
}

/** A manager can tell the agent something, instead of waiting until it learns that. */
function Teach({ agentId, kinds }: { agentId: string; kinds: MemoryKind[] }) {
  const choices = kinds.filter((kind) => kind === "facts" || kind === "lessons");
  const [kind, setKind] = useState<MemoryKind | undefined>(choices[0]);
  const [text, setText] = useState("");
  const teach = useChange(() => api.post("runtime", `agents/${agentId}/memories`, { kind, text }), {
    done: "The agent will remember this",
    refresh: ["runtime"],
    then: () => setText(""),
  });
  if (!kind) return null;
  return (
    <Card className="p-4">
      <form
        className="space-y-3"
        onSubmit={(event) => {
          event.preventDefault();
          teach.mutate(undefined);
        }}
      >
        <Field label="Teach it something">
          <Textarea
            className="min-h-16"
            maxLength={1000}
            value={text}
            placeholder="Lotus Traders always wants one delivery, never parts."
            onChange={(event) => setText(event.target.value)}
          />
        </Field>
        <div className="flex items-center gap-2">
          <Select
            aria-label="Kind of memory"
            className="w-40"
            value={kind}
            onChange={(event) => setKind(event.target.value as MemoryKind)}
          >
            {choices.map((one) => (
              <option key={one} value={one}>
                {MEMORY_WORDS[one].title}
              </option>
            ))}
          </Select>
          <Button look="main" type="submit" isBusy={teach.isPending} disabled={!text.trim()}>
            Teach
          </Button>
        </div>
      </form>
    </Card>
  );
}
