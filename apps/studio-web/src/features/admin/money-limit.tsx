"use client";

import { useState } from "react";
import { useMoney, type MoneyLimit, type MoneyState } from "./use-money";
import { Button } from "@/components/ui/button";
import { Field, Input, Select } from "@/components/ui/form";
import { Loading } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { cn } from "@/lib/cn";
import { useChange } from "@/lib/use-api";
import { money } from "@/lib/words";

/** The most to spend on models in a month. Without it, only the token limits count. */
export function MoneyLimitForm() {
  const state = useMoney();
  return (
    <section>
      <h2 className="mb-1 text-base font-semibold">Spending limit for models</h2>
      <p className="mb-3 max-w-prose text-muted">
        Admins get a message when the limit is close. When it is reached, all agents and tests stop until you
        raise it or a new month begins.
      </p>
      {state.data ? <LimitForm state={state.data} /> : <Loading error={state.error} />}
    </section>
  );
}

function LimitForm({ state }: { state: MoneyState }) {
  const [edited, setEdited] = useState<MoneyLimit>();
  const then = () => setEdited(undefined);
  const save = useChange((limit: MoneyLimit) => api.put("models", "usage/money", limit), {
    done: "The new limit counts now",
    refresh: ["models"],
    then,
  });
  const remove = useChange(() => api.delete("models", "usage/money"), {
    done: "There is no limit in money now",
    refresh: ["models"],
    then,
  });
  const shown = edited ?? state.limit ?? { perMonth: 0, currency: state.currency, warnAt: 80 };
  const change = (part: Partial<MoneyLimit>) => setEdited({ ...shown, ...part });
  return (
    <>
      <Spent state={state} />
      <form
        className="grid items-end gap-3 sm:grid-cols-[1fr_7rem_10rem_auto_auto]"
        onSubmit={(event) => {
          event.preventDefault();
          save.mutate(shown);
        }}
      >
        <Field label="Most in a month">
          <Input
            required
            type="number"
            min={0.01}
            step="any"
            placeholder="No limit"
            value={shown.perMonth || ""}
            onChange={(event) => change({ perMonth: event.target.valueAsNumber || 0 })}
          />
        </Field>
        <Field label="Currency">
          <Select value={shown.currency} onChange={(event) => change({ currency: event.target.value })}>
            {state.currencies.map((currency) => (
              <option key={currency}>{currency}</option>
            ))}
          </Select>
        </Field>
        <Field label="Warn at">
          <Select value={shown.warnAt} onChange={(event) => change({ warnAt: Number(event.target.value) })}>
            {[50, 70, 80, 90].map((percent) => (
              <option key={percent} value={percent}>
                {percent}% of it
              </option>
            ))}
          </Select>
        </Field>
        <Button type="submit" isBusy={save.isPending} disabled={!edited}>
          Save
        </Button>
        {state.limit && (
          <Button look="quiet" isBusy={remove.isPending} onClick={() => remove.mutate(undefined)}>
            Remove
          </Button>
        )}
      </form>
    </>
  );
}

const BAR = { FINE: "bg-accent", CLOSE: "bg-warn", REACHED: "bg-bad" };

function Spent({ state }: { state: MoneyState }) {
  const share = state.limit ? Math.min(100, (state.spent / state.limit.perMonth) * 100) : 0;
  return (
    <div className="mb-4 max-w-prose">
      <p>
        <span className="font-semibold">{money(state.spent, state.currency)}</span> spent this month
        {state.limit && ` of ${money(state.limit.perMonth, state.currency)}`}
      </p>
      {state.limit && (
        <div
          role="meter"
          aria-label="Share of the limit that is spent"
          aria-valuemin={0}
          aria-valuemax={100}
          aria-valuenow={Math.round(share)}
          className="mt-2 h-2 overflow-hidden rounded-full bg-sunken"
        >
          <div className={cn("h-full rounded-full", BAR[state.level])} style={{ width: `${share}%` }} />
        </div>
      )}
    </div>
  );
}
