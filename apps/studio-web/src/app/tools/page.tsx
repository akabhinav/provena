"use client";

import { useState } from "react";
import { Plus, Trash2 } from "lucide-react";
import { ConnectApp, type Connection } from "@/features/tools/connect-app";
import { Button } from "@/components/ui/button";
import { Checkbox, Select } from "@/components/ui/form";
import { Card, Empty, Loading, PageHead } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { Me } from "@/lib/me";
import type { Risk, Tool } from "@/lib/types";
import { RISK_WORDS } from "@/lib/words";
import { useChange, useRead } from "@/lib/use-api";

export default function ToolsPage() {
  const isAdmin = !!useRead<Me>("studio", "me").data?.roles.includes("admin");
  const connections = useRead<Connection[]>("tools", "connections");
  const tools = useRead<Tool[]>("tools", "tools");
  const [isNew, setNew] = useState(false);
  const disconnect = useChange((id: string) => api.delete("tools", `connections/${id}`), {
    done: "The app is disconnected. No agent can use it any more",
    refresh: ["tools"],
  });
  return (
    <div className="mx-auto max-w-4xl space-y-8 p-6 lg:p-8">
      <PageHead title="Tools" text="What agents can do in your apps. The gateway checks every single call.">
        {isAdmin && (
          <Button look="main" onClick={() => setNew(true)}>
            <Plus className="size-4" aria-hidden /> Connect an app
          </Button>
        )}
      </PageHead>
      {(!connections.data || !tools.data) && <Loading error={connections.error ?? tools.error} />}
      {connections.data?.length === 0 && (
        <Empty title="No apps yet">
          {isAdmin ? "Connect the first one." : "An admin can connect the first one."}
        </Empty>
      )}
      {connections.data?.map((connection) => (
        <section key={connection.connectionId}>
          <div className="mb-3 flex items-baseline gap-3">
            <h2 className="text-base font-semibold">{connection.name}</h2>
            <span className="min-w-0 flex-1 truncate font-mono text-xs text-muted">{connection.address}</span>
            {isAdmin && (
              <Button
                small
                look="danger"
                onClick={() =>
                  window.confirm(`Disconnect ${connection.name}?`) &&
                  disconnect.mutate(connection.connectionId)
                }
              >
                <Trash2 className="size-3.5" aria-hidden /> Disconnect
              </Button>
            )}
          </div>
          <Card>
            <ul className="divide-y divide-line">
              {tools.data
                ?.filter((tool) => tool.connectionId === connection.connectionId)
                .map((tool) => (
                  <ToolRow key={tool.name} tool={tool} isAdmin={isAdmin} />
                ))}
            </ul>
          </Card>
        </section>
      ))}
      <ConnectApp isOpen={isNew} onClose={() => setNew(false)} />
    </div>
  );
}

function ToolRow({ tool, isAdmin }: { tool: Tool; isAdmin: boolean }) {
  const change = useChange(
    (part: Partial<Tool>) => {
      const { risk, returnsOutsideText, requiredRole, description } = { ...tool, ...part };
      return api.put("tools", `tools/${tool.name}`, { risk, returnsOutsideText, requiredRole, description });
    },
    { done: "Saved. Live agents follow this from their next action on", refresh: ["tools"] },
  );
  return (
    <li className="flex flex-wrap items-center gap-x-6 gap-y-2 px-4 py-3">
      <span className="min-w-52 flex-1">
        <span className="block font-mono text-xs font-medium">{tool.name}</span>
        <span className="block text-muted">{tool.description}</span>
      </span>
      {isAdmin ? (
        <>
          <Checkbox
            label="Texts from outside"
            checked={tool.returnsOutsideText}
            onChange={(event) => change.mutate({ returnsOutsideText: event.target.checked })}
          />
          <Select
            aria-label={`What ${tool.name} does`}
            className="w-36"
            value={tool.risk}
            onChange={(event) => change.mutate({ risk: event.target.value as Risk })}
          >
            {(Object.keys(RISK_WORDS) as Risk[]).map((risk) => (
              <option key={risk} value={risk}>
                {RISK_WORDS[risk]}
              </option>
            ))}
          </Select>
        </>
      ) : (
        <span className="text-xs text-muted">{RISK_WORDS[tool.risk]}</span>
      )}
    </li>
  );
}
