import { useState } from "react";
import { Plus, Trash2 } from "lucide-react";
import { STANDARD, USUAL } from "./metrics";
import { Button } from "@/components/ui/button";
import { Checkbox, Field, Input, Textarea } from "@/components/ui/form";
import { Card } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { AgentView, Metric } from "@/lib/types";
import { useChange } from "@/lib/use-api";

const FIRST_GOAL = 0.7;

/** Chooses what the judge measures. It is part of the design, so each version keeps its own list. */
export function MetricsForm({ view }: { view: AgentView }) {
  const [metrics, setMetrics] = useState<Metric[]>(view.draft.release?.metrics ?? USUAL);
  const save = useChange(
    () =>
      api.put("studio", `agents/${view.agentId}/draft`, {
        revision: view.revision,
        spec: { ...view.draft, release: { ...view.draft.release, metrics } },
      }),
    { done: "Saved. It counts from the next version that you test", refresh: ["studio"] },
  );
  const change = (index: number, metric: Metric) =>
    setMetrics(metrics.map((one, at) => (at === index ? metric : one)));
  const toggle = (name: string) =>
    setMetrics(
      metrics.some((metric) => metric.name === name)
        ? metrics.filter((metric) => metric.name !== name)
        : [...metrics, { name }],
    );
  return (
    <form
      className="space-y-6"
      onSubmit={(event) => {
        event.preventDefault();
        save.mutate(undefined);
      }}
    >
      <p className="max-w-prose text-muted">
        An AI judge gives points from 0 to 100 in each test run and says why. With a goal, a run below it
        counts as failed, and too many failed runs stop the version. Without a goal, you only watch.
      </p>
      <Card>
        <ul className="divide-y divide-line">
          {Object.entries(STANDARD).map(([name, { name: title, text }]) => {
            const index = metrics.findIndex((metric) => metric.name === name);
            const metric = metrics[index];
            return (
              <li key={name} className="flex flex-wrap items-center gap-3 px-4 py-3">
                <div className="min-w-60 flex-1">
                  <Checkbox label={title} checked={!!metric} onChange={() => toggle(name)} />
                  <p className="pl-6 text-xs text-muted">{text}</p>
                </div>
                {metric && <Goal title={title} metric={metric} onChange={(next) => change(index, next)} />}
              </li>
            );
          })}
        </ul>
      </Card>
      <section className="space-y-3">
        <h2 className="text-base font-semibold">Your own</h2>
        {metrics.map((metric, index) =>
          metric.name in STANDARD ? null : (
            <OwnMetric
              key={index}
              metric={metric}
              onChange={(next) => change(index, next)}
              onRemove={() => setMetrics(metrics.filter((_, at) => at !== index))}
            />
          ),
        )}
        <Button onClick={() => setMetrics([...metrics, { name: "", rule: "" }])}>
          <Plus className="size-4" aria-hidden /> Measure something else
        </Button>
      </section>
      <div className="flex justify-end">
        <Button look="main" type="submit" isBusy={save.isPending}>
          Save
        </Button>
      </div>
    </form>
  );
}

interface GoalProps {
  title: string;
  metric: Metric;
  onChange: (metric: Metric) => void;
}

function Goal({ title, metric, onChange }: GoalProps) {
  const goal = metric.min_score;
  return (
    <div className="flex items-center gap-2">
      <Checkbox
        label="Goal"
        aria-label={`Goal for ${title}`}
        checked={goal !== undefined}
        onChange={(event) =>
          onChange({ ...metric, min_score: event.target.checked ? FIRST_GOAL : undefined })
        }
      />
      {goal !== undefined && (
        <Input
          type="number"
          required
          min={0}
          max={100}
          className="w-20"
          aria-label={`Least points for ${title}`}
          value={Math.round(goal * 100)}
          onChange={(event) => onChange({ ...metric, min_score: (event.target.valueAsNumber || 0) / 100 })}
        />
      )}
    </div>
  );
}

interface OwnProps {
  metric: Metric;
  onChange: (metric: Metric) => void;
  onRemove: () => void;
}

function OwnMetric({ metric, onChange, onRemove }: OwnProps) {
  return (
    <Card className="space-y-3 p-4">
      <div className="flex items-end gap-3">
        <div className="flex-1">
          <Field label="Name">
            <Input
              required
              minLength={2}
              maxLength={40}
              placeholder="Our tone"
              value={metric.name}
              onChange={(event) => onChange({ ...metric, name: event.target.value })}
            />
          </Field>
        </div>
        <Button look="quiet" aria-label={`Remove ${metric.name || "this metric"}`} onClick={onRemove}>
          <Trash2 className="size-4" />
        </Button>
      </div>
      <Field label="What is good, and what costs points?" hint="Write as you would to a new colleague.">
        <Textarea
          required
          minLength={10}
          maxLength={1000}
          placeholder="The answer greets the customer by name and offers one next step. Jargon costs points."
          value={metric.rule ?? ""}
          onChange={(event) => onChange({ ...metric, rule: event.target.value })}
        />
      </Field>
      <Goal title={metric.name || "this metric"} metric={metric} onChange={onChange} />
    </Card>
  );
}
