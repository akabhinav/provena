import { type ChangeEvent, useState } from "react";
import type { AgentValue, WorkByHand } from "./types";
import { Button } from "@/components/ui/button";
import { Dialog } from "@/components/ui/dialog";
import { Field, Input } from "@/components/ui/form";
import { api } from "@/lib/api";
import { useChange } from "@/lib/use-api";

/** Asks what the same work takes without the agent. Everything the page shows comes from these numbers. */
export function ByHandDialog({ value, onClose }: { value: AgentValue; onClose: () => void }) {
  const { agentId, agentName, currency } = value.work;
  const [byHand, setByHand] = useState<WorkByHand>(
    value.byHand ?? { minutesPerCase: 15, minutesPerApproval: 2, costPerHour: 0, currency },
  );
  const save = useChange(() => api.put("runtime", `agents/${agentId}/work-by-hand`, byHand), {
    done: "Saved",
    refresh: ["runtime"],
    then: onClose,
  });
  const number = (
    key: "minutesPerCase" | "minutesPerApproval" | "costPerHour",
    least: number,
    step: number,
  ) => ({
    type: "number",
    required: true,
    min: least,
    step,
    value: Number.isNaN(byHand[key]) ? "" : byHand[key],
    onChange: (event: ChangeEvent<HTMLInputElement>) =>
      setByHand({ ...byHand, [key]: event.target.valueAsNumber }),
  });
  return (
    <Dialog
      title={agentName}
      text="Ask the people who did this work before. A careful guess is better than a high one."
      isOpen
      onClose={onClose}
    >
      <form
        className="space-y-4"
        onSubmit={(event) => {
          event.preventDefault();
          save.mutate(undefined);
        }}
      >
        <Field label="Minutes that a person needs for one case">
          <Input {...number("minutesPerCase", 0.1, 0.1)} />
        </Field>
        <Field label="Minutes that a person needs to decide one approval">
          <Input {...number("minutesPerApproval", 0, 0.1)} />
        </Field>
        <Field label={`What an hour of this work costs the company, in ${currency}`}>
          <Input {...number("costPerHour", 0, 0.01)} />
        </Field>
        <div className="flex justify-end">
          <Button look="main" type="submit" isBusy={save.isPending}>
            Save
          </Button>
        </div>
      </form>
    </Dialog>
  );
}
