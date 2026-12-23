"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { Download } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Badge, Card, Empty, Loading, Note, PageHead } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { Me } from "@/lib/me";
import type { AgentPackage, AgentView } from "@/lib/types";
import { AUTONOMY_WORDS, RISK_WORDS, type Tone } from "@/lib/words";
import { useChange, useRead } from "@/lib/use-api";

const STATES: Record<AgentPackage["status"], { text: string; tone: Tone }> = {
  IN_REVIEW: { text: "In review", tone: "warn" },
  LISTED: { text: "Listed", tone: "good" },
  BLOCKED: { text: "Blocked", tone: "bad" },
};

export default function MarketplacePage() {
  const me = useRead<Me>("studio", "me").data;
  const packages = useRead<AgentPackage[]>("studio", "packages");
  const [chosen, setChosen] = useState<AgentPackage>();
  const review = useChange(
    ({ packageId, status }: Pick<AgentPackage, "packageId" | "status">) =>
      api.put("studio", `packages/${packageId}/review`, { status }),
    {
      done: "Saved",
      refresh: ["studio"],
    },
  );
  const isOperator = !!me?.roles.includes("operator");
  return (
    <div className="mx-auto max-w-5xl p-6 lg:p-8">
      <PageHead
        title="Marketplace"
        text="Agents that other companies share. You install your own copy, and it asks you first until you trust it."
      />
      {!packages.data && <Loading error={packages.error} />}
      {packages.data?.length === 0 && (
        <Empty title="Nothing here yet">Share an agent from its Releases page.</Empty>
      )}
      <div className="grid gap-4 sm:grid-cols-2">
        {packages.data?.map((item) => (
          <Card key={item.packageId} className="flex flex-col p-4">
            <div className="flex items-center justify-between gap-3">
              <h2 className="font-semibold">{item.name}</h2>
              {(item.isOwn || isOperator) && (
                <Badge tone={STATES[item.status].tone}>{STATES[item.status].text}</Badge>
              )}
            </div>
            <p className="text-xs text-muted">
              {item.publisherName}, version {item.version}, {item.installs} installs
            </p>
            <p className="my-3 flex-1">{item.summary}</p>
            <div className="flex flex-wrap gap-2">
              {item.status === "LISTED" && me?.roles.includes("admin") && (
                <Button onClick={() => setChosen(item)}>
                  <Download className="size-4" aria-hidden /> Install
                </Button>
              )}
              {isOperator && item.status !== "LISTED" && (
                <Button onClick={() => review.mutate({ packageId: item.packageId, status: "LISTED" })}>
                  List
                </Button>
              )}
              {isOperator && item.status !== "BLOCKED" && (
                <Button
                  look="danger"
                  onClick={() => review.mutate({ packageId: item.packageId, status: "BLOCKED" })}
                >
                  Block
                </Button>
              )}
            </div>
          </Card>
        ))}
      </div>
      <Install item={chosen} onClose={() => setChosen(undefined)} />
    </div>
  );
}

/** Before a company installs an agent, it sees every right that the agent asks for. */
function Install({ item, onClose }: { item?: AgentPackage; onClose: () => void }) {
  const router = useRouter();
  const install = useChange(() => api.post<AgentView>("studio", `packages/${item?.packageId}/install`), {
    done: "Installed as a draft",
    refresh: ["studio"],
    then: (view) => router.push(`/agents/${view.agentId}`),
  });
  return (
    <Dialog title={`Install ${item?.name ?? ""}`} isOpen={!!item} onClose={onClose}>
      <p className="mb-2 font-medium">It wants to use</p>
      <ul className="divide-y divide-line rounded-md border border-line">
        {item?.permissions.length === 0 && <li className="p-3 text-muted">No tools</li>}
        {item?.permissions.map((permission) => (
          <li key={permission.tool} className="flex items-center gap-3 p-3">
            <span className="min-w-0 flex-1">
              <span className="block font-mono text-xs">{permission.tool}</span>
              <span className="block text-muted">{permission.description}</span>
            </span>
            <span className="text-right text-xs">
              {RISK_WORDS[permission.risk]}
              <span className="block text-muted">{AUTONOMY_WORDS[permission.autonomy]}</span>
            </span>
          </li>
        ))}
      </ul>
      <div className="my-4">
        <Note>
          Your copy starts careful: it asks a person before every change, whatever its maker allowed.
        </Note>
      </div>
      <div className="flex justify-end gap-2">
        <Button onClick={onClose}>Cancel</Button>
        <Button look="main" isBusy={install.isPending} onClick={() => install.mutate(undefined)}>
          Install my copy
        </Button>
      </div>
    </Dialog>
  );
}
