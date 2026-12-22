"use client";

import { Trash2 } from "lucide-react";
import type { PanelProps } from "./panel";
import { PanelTitle } from "./panel-agent";
import { Button } from "@/components/ui/button";
import { Checkbox, Field, Input, Select, Textarea } from "@/components/ui/form";
import type { AgentSummary, Autonomy, Collection, Tool, ToolGrant } from "@/lib/types";
import { AUTONOMY_WORDS, RISK_WORDS } from "@/lib/words";
import { useRead } from "@/lib/use-api";

export function Remove({ onClick, what }: { onClick: () => void; what: string }) {
  return (
    <Button look="danger" onClick={onClick}>
      <Trash2 className="size-4" aria-hidden /> Remove {what}
    </Button>
  );
}

export function ToolPanel({ draft, index, onSelect }: PanelProps) {
  const grant = draft.spec.tools?.[index];
  const tool = useRead<Tool[]>("tools", "tools").data?.find((item) => item.name === grant?.name);
  if (!grant) return null;
  const path = `/tools/${index}`;
  const canChangeThings = tool ? tool.risk !== "read" : grant.autonomy !== "act" || !!grant.approver;
  return (
    <>
      <PanelTitle title={grant.name} text={tool?.description} />
      {tool && <p className="text-xs font-medium text-muted">{RISK_WORDS[tool.risk]}</p>}
      <fieldset className="space-y-2">
        <legend className="mb-1 text-xs font-medium text-muted">How free it is</legend>
        {(Object.keys(AUTONOMY_WORDS) as Autonomy[]).map((autonomy) => (
          <label key={autonomy} className="flex cursor-pointer items-center gap-2">
            <input
              type="radio"
              name="autonomy"
              className="accent-accent"
              checked={grant.autonomy === autonomy}
              onChange={() => draft.set(`${path}/autonomy`, autonomy)}
            />
            {AUTONOMY_WORDS[autonomy]}
          </label>
        ))}
      </fieldset>
      {canChangeThings && <Approver draft={draft} path={path} grant={grant} />}
      {canChangeThings && grant.autonomy === "act" && (
        <Limit draft={draft} path={path} grant={grant} tool={tool} />
      )}
      {canChangeThings && <RecordChecks draft={draft} path={path} grant={grant} />}
      <Remove
        what="this tool"
        onClick={() => {
          draft.edit({ kind: "remove", path });
          onSelect("agent");
        }}
      />
    </>
  );
}

type GrantProps = Pick<PanelProps, "draft"> & { path: string; grant: ToolGrant; tool?: Tool };

function Approver({ draft, path, grant }: GrantProps) {
  return (
    <Field label="Role that decides" hint="Everyone with this role gets the card.">
      <Input
        value={grant.approver?.replace("role:", "") ?? ""}
        placeholder="manager"
        onChange={(event) =>
          draft.set(`${path}/approver`, event.target.value ? `role:${event.target.value}` : undefined)
        }
      />
    </Field>
  );
}

function Limit({ draft, path, grant, tool }: GrantProps) {
  const limit = grant.acts_alone_up_to;
  const fields = Object.keys(tool?.inputSchema.properties ?? {});
  if (!limit) {
    const currency = draft.spec.limits.cost.currency;
    const field = fields.find((name) => name.includes("amount")) ?? fields[0] ?? "amount";
    return (
      <Button
        onClick={() => draft.set(`${path}/acts_alone_up_to`, { field, max: 1000, per_day: 10_000, currency })}
      >
        Set a limit in money
      </Button>
    );
  }
  return (
    <div className="grid grid-cols-2 gap-3">
      <Field label={`Alone up to, ${limit.currency}`}>
        <Input
          type="number"
          min={0}
          value={limit.max}
          onChange={(event) => draft.set(`${path}/acts_alone_up_to/max`, event.target.valueAsNumber || 0)}
        />
      </Field>
      <Field label={`In one day, ${limit.currency}`}>
        <Input
          type="number"
          min={0}
          value={limit.per_day}
          onChange={(event) => draft.set(`${path}/acts_alone_up_to/per_day`, event.target.valueAsNumber || 0)}
        />
      </Field>
    </div>
  );
}

/** The gateway reads these records itself. It does not believe what the model says about them. */
function RecordChecks({ draft, path, grant }: GrantProps) {
  const checks = grant.verify ?? [];
  return (
    <div>
      <p className="mb-1 text-xs font-medium text-muted">Must fit the records of the app</p>
      <ul className="space-y-2">
        {checks.map((check, at) => (
          <li key={at} className="space-y-1.5 rounded-md border border-line p-2">
            <div className="flex gap-1.5">
              <Input
                aria-label="Value"
                value={check.field}
                onChange={(event) => draft.set(`${path}/verify/${at}/field`, event.target.value)}
              />
              <Select
                aria-label="Rule"
                value={check.rule}
                onChange={(event) => draft.set(`${path}/verify/${at}/rule`, event.target.value)}
              >
                <option value="equals">is exactly</option>
                <option value="at_most">is at most</option>
              </Select>
            </div>
            <div className="flex gap-1.5">
              <Input
                aria-label="Record"
                className="font-mono text-xs"
                value={check.record}
                placeholder="invoices.get#amount"
                onChange={(event) => draft.set(`${path}/verify/${at}/record`, event.target.value)}
              />
              <Button
                look="quiet"
                aria-label="Remove this check"
                onClick={() => draft.edit({ kind: "remove", path: `${path}/verify/${at}` })}
              >
                <Trash2 className="size-4" />
              </Button>
            </div>
          </li>
        ))}
      </ul>
      <Button
        small
        className="mt-2"
        onClick={() =>
          draft.edit({
            kind: "add",
            path: `${path}/verify`,
            value: { field: "amount", rule: "equals", record: "" },
          })
        }
      >
        Add a check
      </Button>
    </div>
  );
}

export function KnowledgePanel({ draft }: PanelProps) {
  const chosen = draft.spec.knowledge ?? [];
  const collections = useRead<Collection[]>("knowledge", "collections").data ?? [];
  return (
    <>
      <PanelTitle title="Knowledge" text="It finds only what the person who asks may read." />
      {collections.map(({ name }) => (
        <Checkbox
          key={name}
          label={name}
          checked={chosen.includes(name)}
          onChange={(event) =>
            draft.set(
              "/knowledge",
              event.target.checked ? [...chosen, name] : chosen.filter((other) => other !== name),
            )
          }
        />
      ))}
    </>
  );
}

export function TeamPanel({ draft, index, onSelect }: PanelProps) {
  const member = draft.spec.team?.[index];
  const agents = useRead<AgentSummary[]>("studio", "agents").data ?? [];
  if (!member) return null;
  const path = `/team/${index}`;
  const agent = agents.find((item) => item.shortName === member.agent);
  return (
    <>
      <PanelTitle title={agent?.name ?? member.agent} text="A member never gets more rights than its lead." />
      <Field label="What it is good for" hint="The lead reads this to choose a member.">
        <Textarea
          value={member.purpose}
          onChange={(event) => draft.set(`${path}/purpose`, event.target.value)}
        />
      </Field>
      <Field label="Tools that it may use here" hint="One name on each line. Leave it empty for no tools.">
        <Textarea
          className="font-mono text-xs"
          value={(member.tools ?? []).join("\n")}
          onChange={(event) => draft.set(`${path}/tools`, event.target.value.split("\n"))}
          onBlur={() =>
            draft.set(`${path}/tools`, (member.tools ?? []).map((name) => name.trim()).filter(Boolean))
          }
        />
      </Field>
      <Remove
        what="this member"
        onClick={() => {
          draft.edit({ kind: "remove", path });
          onSelect("agent");
        }}
      />
    </>
  );
}

export function SandboxPanel({ draft }: PanelProps) {
  const sandbox = draft.spec.sandbox ?? {};
  return (
    <>
      <PanelTitle title="Sandbox" text="A closed container that is thrown away after each use." />
      {draft.spec.type === "custom" && (
        <Field label="Container image">
          <Input
            className="font-mono text-xs"
            value={sandbox.image ?? ""}
            onChange={(event) => draft.set("/sandbox/image", event.target.value)}
          />
        </Field>
      )}
      <div className="grid grid-cols-2 gap-3">
        <Field label="Seconds">
          <Input
            type="number"
            min={1}
            max={900}
            value={sandbox.seconds ?? 60}
            onChange={(event) => draft.set("/sandbox/seconds", event.target.valueAsNumber || 1)}
          />
        </Field>
        <Field label="Memory, MB">
          <Input
            type="number"
            min={64}
            value={sandbox.memory_mb ?? 512}
            onChange={(event) => draft.set("/sandbox/memory_mb", event.target.valueAsNumber || 64)}
          />
        </Field>
      </div>
      <Field label="Sites that it may open" hint="One name on each line. Everything else is closed.">
        <Textarea
          value={(sandbox.allowed_sites ?? []).join("\n")}
          onChange={(event) => draft.set("/sandbox/allowed_sites", event.target.value.split("\n"))}
        />
      </Field>
    </>
  );
}
