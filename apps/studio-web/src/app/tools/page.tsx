"use client";

import { useState } from "react";
import { Plus } from "lucide-react";
import { AppSection } from "@/features/tools/app-section";
import { ConnectApp } from "@/features/tools/connect-app";
import type { Connection } from "@/features/tools/use-connect";
import { findTools, summaryOf } from "@/features/tools/find-tools";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/form";
import { Empty, Loading, PageHead } from "@/components/ui/parts";
import type { Me } from "@/lib/me";
import type { Tool } from "@/lib/types";
import { useRead } from "@/lib/use-api";

export default function ToolsPage() {
  const isAdmin = !!useRead<Me>("studio", "me").data?.roles.includes("admin");
  const connections = useRead<Connection[]>("tools", "connections");
  const tools = useRead<Tool[]>("tools", "tools");
  const [isNew, setNew] = useState(false);
  return (
    <div className="mx-auto max-w-4xl space-y-4 p-6 lg:p-8">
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
      {!!connections.data?.length && tools.data && (
        <Apps connections={connections.data} tools={tools.data} isAdmin={isAdmin} />
      )}
      <ConnectApp isOpen={isNew} onClose={() => setNew(false)} />
    </div>
  );
}

function Apps(props: { connections: Connection[]; tools: Tool[]; isAdmin: boolean }) {
  const [search, setSearch] = useState("");
  const isSearching = search.trim() !== "";
  const apps = props.connections
    .map((connection) => {
      const own = props.tools.filter((tool) => tool.connectionId === connection.connectionId);
      return { connection, summary: summaryOf(own), tools: findTools(own, connection.name, search) };
    })
    .filter((app) => !isSearching || app.tools.length > 0);
  return (
    <>
      <Input
        type="search"
        aria-label="Find a tool"
        placeholder="Find a tool, such as invoice or moves money"
        value={search}
        onChange={(event) => setSearch(event.target.value)}
      />
      {apps.length === 0 && <Empty title="No tool matches">Try another word.</Empty>}
      {apps.map((app) => (
        // The key changes with a search, so all matches open, and the page folds again after it.
        <AppSection
          key={`${app.connection.connectionId} ${isSearching}`}
          connection={app.connection}
          summary={app.summary}
          tools={app.tools}
          isAdmin={props.isAdmin}
          startsOpen={isSearching || props.connections.length === 1}
        />
      ))}
    </>
  );
}
