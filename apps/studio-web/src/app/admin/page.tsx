"use client";

import { useState } from "react";
import { Trash2 } from "lucide-react";
import { CompanyRulesForm } from "@/features/admin/company-rules";
import { MoneyLimitForm } from "@/features/admin/money-limit";
import { OwnKeys } from "@/features/admin/own-keys";
import { Button } from "@/components/ui/button";
import { Field, Input, Select } from "@/components/ui/form";
import { Card, Loading } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { Me } from "@/lib/me";
import { useChange, useRead } from "@/lib/use-api";

export default function CompanyPage() {
  return (
    <div className="space-y-10">
      <CompanyName />
      <CompanyRulesForm />
      <OwnKeys />
      <MoneyLimitForm />
      <Limits />
      <Notices />
    </div>
  );
}

function CompanyName() {
  const me = useRead<Me>("studio", "me").data;
  const [name, setName] = useState<string>();
  const save = useChange((value: string) => api.put("studio", "company", { name: value }), {
    done: "Saved",
    refresh: ["studio"],
  });
  if (!me) return <Loading />;
  const shown = name ?? me.company;
  return (
    <form
      className="flex max-w-md items-end gap-2"
      onSubmit={(event) => {
        event.preventDefault();
        save.mutate(shown);
      }}
    >
      <div className="flex-1">
        <Field label="Name of the company">
          <Input required value={shown} onChange={(event) => setName(event.target.value)} />
        </Field>
      </div>
      <Button type="submit" isBusy={save.isPending} disabled={shown === me.company}>
        Save
      </Button>
    </form>
  );
}

interface TokenLimits {
  tenantTokensPerDay: number;
  tenantTokensPerMinute: number;
  agentTokensPerDay: number;
}
const LIMIT_LABELS: Record<keyof TokenLimits, string> = {
  tenantTokensPerDay: "The whole company in a day",
  tenantTokensPerMinute: "The whole company in a minute",
  agentTokensPerDay: "One agent in a day",
};

function Limits() {
  const saved = useRead<TokenLimits>("models", "usage/limits");
  const [edited, setEdited] = useState<TokenLimits>();
  const save = useChange((limits: TokenLimits) => api.put("models", "usage/limits", limits), {
    done: "The new limits count now",
    refresh: ["models"],
  });
  const shown = edited ?? saved.data;
  return (
    <section>
      <h2 className="mb-3 text-base font-semibold">Most tokens for models</h2>
      {!shown ? (
        <Loading error={saved.error} />
      ) : (
        <form
          className="grid items-end gap-3 sm:grid-cols-4"
          onSubmit={(event) => {
            event.preventDefault();
            save.mutate(shown);
          }}
        >
          {(Object.keys(LIMIT_LABELS) as (keyof TokenLimits)[]).map((key) => (
            <Field key={key} label={LIMIT_LABELS[key]}>
              <Input
                type="number"
                min={1}
                value={shown[key]}
                onChange={(event) => setEdited({ ...shown, [key]: event.target.valueAsNumber || 1 })}
              />
            </Field>
          ))}
          <Button type="submit" isBusy={save.isPending} disabled={!edited}>
            Save
          </Button>
        </form>
      )}
    </section>
  );
}

interface NoticeTarget {
  targetId: string;
  role: string;
  kind: "EMAIL" | "SLACK";
  address: string;
}

/** Who hears about a waiting approval, and where. */
function Notices() {
  const targets = useRead<NoticeTarget[]>("runtime", "notice-targets");
  const [role, setRole] = useState("manager");
  const [kind, setKind] = useState<NoticeTarget["kind"]>("EMAIL");
  const [address, setAddress] = useState("");
  const add = useChange(() => api.post("runtime", "notice-targets", { role, kind, address }), {
    done: "Added",
    refresh: ["runtime"],
    then: () => setAddress(""),
  });
  const remove = useChange((targetId: string) => api.delete("runtime", `notice-targets/${targetId}`), {
    refresh: ["runtime"],
  });
  return (
    <section>
      <h2 className="mb-1 text-base font-semibold">Messages</h2>
      <p className="mb-3 text-muted">
        People with the role get a message with a link when an agent waits for them. Builders and managers
        also hear when an agent gets worse, and admins when the spending limit is close.
      </p>
      <form
        className="mb-3 grid items-end gap-3 sm:grid-cols-[8rem_8rem_1fr_auto]"
        onSubmit={(event) => {
          event.preventDefault();
          add.mutate(undefined);
        }}
      >
        <Field label="Role">
          <Input required value={role} onChange={(event) => setRole(event.target.value)} />
        </Field>
        <Field label="Where">
          <Select value={kind} onChange={(event) => setKind(event.target.value as NoticeTarget["kind"])}>
            <option value="EMAIL">Email</option>
            <option value="SLACK">Slack</option>
          </Select>
        </Field>
        <Field label={kind === "EMAIL" ? "Email address" : "Address of the Slack webhook"}>
          <Input
            required
            type={kind === "EMAIL" ? "email" : "url"}
            value={address}
            onChange={(event) => setAddress(event.target.value)}
          />
        </Field>
        <Button type="submit" isBusy={add.isPending}>
          Add
        </Button>
      </form>
      {!targets.data && <Loading error={targets.error} />}
      {!!targets.data?.length && (
        <Card>
          <ul className="divide-y divide-line">
            {targets.data.map((target) => (
              <li key={target.targetId} className="flex items-center gap-3 px-4 py-2.5">
                <span className="w-28 text-muted">{target.role}</span>
                <span className="min-w-0 flex-1 truncate">{target.address}</span>
                <Button
                  small
                  look="quiet"
                  aria-label={`Remove ${target.address}`}
                  onClick={() => remove.mutate(target.targetId)}
                >
                  <Trash2 className="size-4" />
                </Button>
              </li>
            ))}
          </ul>
        </Card>
      )}
    </section>
  );
}
