import { useState } from "react";
import { ChevronRight, Trash2 } from "lucide-react";
import { useSignIn, type Connection } from "@/features/tools/use-connect";
import { ToolRow } from "@/features/tools/tool-row";
import { Button } from "@/components/ui/button";
import { Badge, Card } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { cn } from "@/lib/cn";
import type { Tool } from "@/lib/types";
import { useChange } from "@/lib/use-api";

interface Props {
  connection: Connection;
  /** What the whole app has, also while a search shows only a part of it. */
  summary: string;
  tools: Tool[];
  isAdmin: boolean;
  startsOpen: boolean;
}

/** One connected app. Its tools fold away, so a company with many apps still sees them all at once. */
export function AppSection({ connection, summary, tools, isAdmin, startsOpen }: Props) {
  const [isOpen, setOpen] = useState(startsOpen);
  const disconnect = useChange((id: string) => api.delete("tools", `connections/${id}`), {
    done: "The app is disconnected. No agent can use it any more",
    refresh: ["tools"],
  });
  const signIn = useSignIn();
  return (
    <Card>
      <div className="flex flex-wrap items-center gap-2 pr-4">
        <h2 className="min-w-0 flex-1">
          <button
            type="button"
            aria-expanded={isOpen}
            className="flex w-full cursor-pointer items-center gap-3 px-4 py-3 text-left"
            onClick={() => setOpen(!isOpen)}
          >
            <ChevronRight
              className={cn("size-4 shrink-0 text-muted transition-transform", isOpen && "rotate-90")}
              aria-hidden
            />
            <span className="min-w-0 flex-1">
              <span className="block text-base font-semibold">{connection.name}</span>
              <span className="block text-sm font-normal text-muted">{summary}</span>
            </span>
            <span className="hidden min-w-0 truncate font-mono text-xs font-normal text-muted sm:block">
              {connection.address}
            </span>
          </button>
        </h2>
        {connection.needsSignIn && <Badge tone="warn">Sign-in has ended</Badge>}
        {isAdmin && connection.isSignedIn && (
          <Button
            small
            look={connection.needsSignIn ? "main" : "plain"}
            isBusy={signIn.isPending}
            onClick={() => signIn.mutate({ connectionId: connection.connectionId })}
          >
            Sign in again
          </Button>
        )}
        {isAdmin && (
          <Button
            small
            look="danger"
            onClick={() =>
              window.confirm(`Disconnect ${connection.name}?`) && disconnect.mutate(connection.connectionId)
            }
          >
            <Trash2 className="size-3.5" aria-hidden /> Disconnect
          </Button>
        )}
      </div>
      {isOpen && (
        <ul className="divide-y divide-line border-t border-line">
          {tools.map((tool) => (
            <ToolRow key={tool.name} tool={tool} isAdmin={isAdmin} />
          ))}
        </ul>
      )}
    </Card>
  );
}
