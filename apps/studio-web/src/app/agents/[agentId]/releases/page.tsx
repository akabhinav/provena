"use client";

import { useParams } from "next/navigation";
import { useState } from "react";
import { FlaskConical, Share2 } from "lucide-react";
import { VersionCard } from "@/features/releases/version-card";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Field, Input, Textarea } from "@/components/ui/form";
import { Card, Empty, Loading, Note, PageHead } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { Me } from "@/lib/me";
import type { AgentVersion, AgentView, Deployment, SpecChange } from "@/lib/types";
import { applyChanges } from "@/features/builder/edit";
import { useChange, useRead } from "@/lib/use-api";

export default function ReleasesPage() {
  const { agentId } = useParams<{ agentId: string }>();
  const view = useRead<AgentView>("studio", `agents/${agentId}`).data;
  const versions = useRead<AgentVersion[]>("studio", `agents/${agentId}/versions`, { every: 2_000 });
  if (!view || !versions.data) {
    return (
      <div className="p-8">
        <Loading error={versions.error} />
      </div>
    );
  }
  return (
    <div className="mx-auto max-w-4xl space-y-6 p-6 lg:p-8">
      <PageHead title="Releases" text="A version is frozen, tested, and published only if it passes." />
      <TestDraft view={view} />
      {view.deployment && <LiveSettings deployment={view.deployment} />}
      <Offers view={view} />
      {versions.data.length === 0 && (
        <Empty title="No versions yet">Test the draft to make the first one.</Empty>
      )}
      <div className="space-y-3">
        {versions.data.map((version) => (
          <VersionCard key={version.bundle.version} version={version} deployment={view.deployment} />
        ))}
      </div>
    </div>
  );
}

function TestDraft({ view }: { view: AgentView }) {
  const [note, setNote] = useState("");
  const create = useChange(
    () =>
      api.post("studio", `agents/${view.agentId}/versions`, { revision: view.revision, note: note.trim() }),
    { done: "The tests are running", refresh: ["studio"], then: () => setNote("") },
  );
  if (view.problems.length > 0) {
    return (
      <Note tone="warn">
        The design has {view.problems.length} open problems. Fix them on the Design page first.
      </Note>
    );
  }
  return (
    <form
      className="flex flex-wrap items-end gap-3"
      onSubmit={(event) => {
        event.preventDefault();
        create.mutate(undefined);
      }}
    >
      <div className="min-w-60 flex-1">
        <Field label="What changed in this version">
          <Input
            required
            value={note}
            maxLength={500}
            placeholder="It asks a person above 10,000"
            onChange={(event) => setNote(event.target.value)}
          />
        </Field>
      </div>
      <Button look="main" type="submit" isBusy={create.isPending} disabled={!note.trim()}>
        <FlaskConical className="size-4" aria-hidden /> Test the draft
      </Button>
    </form>
  );
}

/** The step from "suggests" to "acts" is made here, by a manager. */
function LiveSettings({ deployment }: { deployment: Deployment }) {
  const me = useRead<Me>("studio", "me").data;
  const [isSharing, setSharing] = useState(false);
  const isLive = deployment.mode === "live";
  const change = useChange(
    () =>
      api.put("studio", `agents/${deployment.agentId}/deployment`, {
        ...deployment,
        mode: isLive ? "suggest" : "live",
      }),
    { done: isLive ? "It only suggests now" : "It acts alone within its limits now", refresh: ["studio"] },
  );
  const mayChange = isLive || !!me?.roles.some((role) => role === "manager" || role === "admin");
  return (
    <Card className="flex flex-wrap items-center gap-3 px-4 py-3">
      <p className="min-w-60 flex-1">
        {isLive
          ? "The live version acts alone within its limits, and asks a person for everything else."
          : "The live version only suggests. A person confirms each change."}
      </p>
      <Button
        isBusy={change.isPending}
        disabled={!mayChange}
        title={mayChange ? undefined : "A manager can do this"}
        onClick={() => change.mutate(undefined)}
      >
        {isLive ? "Only suggest again" : "Let it act"}
      </Button>
      {me?.roles.includes("admin") && (
        <Button onClick={() => setSharing(true)}>
          <Share2 className="size-4" aria-hidden /> Share
        </Button>
      )}
      <ShareDialog deployment={deployment} isOpen={isSharing} onClose={() => setSharing(false)} />
    </Card>
  );
}

function ShareDialog({
  deployment,
  isOpen,
  onClose,
}: {
  deployment: Deployment;
  isOpen: boolean;
  onClose: () => void;
}) {
  const [summary, setSummary] = useState("");
  const share = useChange(
    () =>
      api.post("studio", "packages", {
        agentId: deployment.agentId,
        version: deployment.liveVersion,
        summary,
      }),
    { done: "Sent for review. It appears in the marketplace after that", refresh: ["studio"], then: onClose },
  );
  return (
    <Dialog
      title="Share in the marketplace"
      text="Other companies get their own copy of the design. Your data, tests and secrets stay with you. The text of the task is visible to them."
      isOpen={isOpen}
      onClose={onClose}
    >
      <Field label="What it does for others">
        <Textarea value={summary} maxLength={500} onChange={(event) => setSummary(event.target.value)} />
      </Field>
      <div className="mt-4 flex justify-end">
        <Button
          look="main"
          disabled={!summary.trim()}
          isBusy={share.isPending}
          onClick={() => share.mutate(undefined)}
        >
          Send for review
        </Button>
      </div>
    </Dialog>
  );
}

function Offers({ view }: { view: AgentView }) {
  const path = `agents/${view.agentId}/autonomy-offers`;
  const offers =
    useRead<{ tool: string; message: string; changes: SpecChange[] }[]>("studio", path).data ?? [];
  const accept = useChange(
    (changes: SpecChange[]) =>
      api.put("studio", `agents/${view.agentId}/draft`, {
        revision: view.revision,
        spec: applyChanges(view.draft, changes),
      }),
    { done: "The draft is changed. Test it to make it count", refresh: ["studio"] },
  );
  return offers.map((offer) => (
    <Card key={offer.tool} className="flex flex-wrap items-center gap-3 px-4 py-3">
      <p className="min-w-60 flex-1">{offer.message}</p>
      <Button isBusy={accept.isPending} onClick={() => accept.mutate(offer.changes)}>
        Change the draft
      </Button>
    </Card>
  ));
}
