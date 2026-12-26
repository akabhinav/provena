import { useState } from "react";
import { useRouter } from "next/navigation";
import { PlanDetails } from "./plan-details";
import type { Design } from "./types";
import { Button } from "@/components/ui/button";
import { Checkbox, Field, Input } from "@/components/ui/form";
import { Badge, Card, Note } from "@/components/ui/parts";
import { api } from "@/lib/api";
import type { AgentView, TestCase } from "@/lib/types";
import { useChange } from "@/lib/use-api";

interface Props {
  design: Design;
  isBusy: boolean;
  onChange: (wish: string) => void;
  onStartAgain: () => void;
}

/** The whole agent on one page, in words that the person can judge. */
export function PlanView({ design, isBusy, onChange, onStartAgain }: Props) {
  const router = useRouter();
  const [name, setName] = useState(design.words.name);
  const [left, setLeft] = useState<number[]>([]);
  const tests = design.tests.filter((_, index) => !left.includes(index));
  const create = useChange(
    () => api.post<AgentView>("studio", "agents/planned", { name: name.trim(), spec: design.spec, tests }),
    { refresh: ["studio"], then: (view) => router.push(`/agents/${view.agentId}`) },
  );
  const toggle = (index: number) =>
    setLeft(left.includes(index) ? left.filter((other) => other !== index) : [...left, index]);
  return (
    <div className="space-y-4">
      <Field label="Name">
        <Input
          className="h-11 text-base font-semibold"
          maxLength={80}
          value={name}
          onChange={(event) => setName(event.target.value)}
        />
      </Field>
      <p className="text-base">{design.words.summary}</p>
      {design.words.missing.length > 0 && (
        <Note tone="warn">
          <span className="font-medium">Needed first</span>
          <ul className="list-disc pl-4">
            {design.words.missing.map((item) => (
              <li key={item}>{item}</li>
            ))}
          </ul>
        </Note>
      )}
      <PlanDetails design={design} />
      <Tests tests={design.tests} left={left} onToggle={toggle} />
      {design.problems.length > 0 && (
        <Note tone="warn">
          Still open: {design.problems.map((problem) => problem.message).join(" ")} You can fix this on the
          next page.
        </Note>
      )}
      <ChangeForm isBusy={isBusy} onChange={onChange} />
      <div className="flex items-center justify-between gap-2 border-t border-line pt-4">
        <Button look="quiet" onClick={onStartAgain}>
          Start again
        </Button>
        <Button
          look="main"
          isBusy={create.isPending}
          disabled={!name.trim() || isBusy}
          onClick={() => create.mutate(undefined)}
        >
          Create this agent
        </Button>
      </div>
    </div>
  );
}

interface TestsProps {
  tests: TestCase[];
  left: number[];
  onToggle: (index: number) => void;
}

function Tests({ tests, left, onToggle }: TestsProps) {
  if (tests.length === 0) return null;
  return (
    <Card className="p-4">
      <h2 className="font-semibold">How it is tested</h2>
      <p className="mb-3 text-muted">
        Each case runs several times before the agent may go live. Take out what does not fit.
      </p>
      <ul className="space-y-2">
        {tests.map((test, index) => (
          <li key={`${index} ${test.name}`} className="flex items-start gap-2">
            <div className="min-w-0 flex-1">
              <Checkbox label={test.name} checked={!left.includes(index)} onChange={() => onToggle(index)} />
              <p className="ml-6 truncate text-xs text-muted">{test.input}</p>
            </div>
            {test.isCritical && <Badge tone="bad">Must always work</Badge>}
          </li>
        ))}
      </ul>
    </Card>
  );
}

function ChangeForm({ isBusy, onChange }: Pick<Props, "isBusy" | "onChange">) {
  const [wish, setWish] = useState("");
  return (
    <form
      className="flex gap-2"
      onSubmit={(event) => {
        event.preventDefault();
        onChange(wish.trim());
      }}
    >
      <Input
        aria-label="What should be different?"
        placeholder="Something should be different? Say what"
        maxLength={2000}
        value={wish}
        onChange={(event) => setWish(event.target.value)}
      />
      <Button type="submit" isBusy={isBusy} disabled={!wish.trim()}>
        Change the plan
      </Button>
    </form>
  );
}
