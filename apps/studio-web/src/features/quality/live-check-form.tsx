import { useState } from "react";
import type { LiveCheck } from "./live-types";
import { points } from "./metrics";
import { Button } from "@/components/ui/button";
import { Field, Input, Select } from "@/components/ui/form";
import { Card } from "@/components/ui/parts";
import { api } from "@/lib/api";
import { useChange } from "@/lib/use-api";

const SHARES = [
  { share: 0, text: "No runs" },
  { share: 5, text: "5 of 100 runs" },
  { share: 20, text: "20 of 100 runs" },
  { share: 50, text: "Every second run" },
  { share: 100, text: "Every run" },
];

/** How closely the judge looks at real work, and when people hear about it. */
export function LiveCheckForm({ agentId, check }: { agentId: string; check: LiveCheck }) {
  const [share, setShare] = useState(check.share);
  const [limit, setLimit] = useState(check.alertBelow === null ? "" : String(points(check.alertBelow)));
  const save = useChange(
    () =>
      api.put("runtime", `agents/${agentId}/live-check`, {
        share,
        alertBelow: share === 0 || limit === "" ? null : Number(limit) / 100,
      }),
    { done: "Saved. It counts from the next run", refresh: ["runtime"] },
  );
  return (
    <Card className="p-4">
      <form
        className="flex flex-wrap items-start gap-4"
        onSubmit={(event) => {
          event.preventDefault();
          save.mutate(undefined);
        }}
      >
        <div className="min-w-52 flex-1">
          <Field label="The judge measures" hint="Each measured run costs one more call of a model.">
            <Select value={share} onChange={(event) => setShare(Number(event.target.value))}>
              {SHARES.some((one) => one.share === share) || (
                <option value={share}>{share} of 100 runs</option>
              )}
              {SHARES.map((one) => (
                <option key={one.share} value={one.share}>
                  {one.text}
                </option>
              ))}
            </Select>
          </Field>
        </div>
        <div className="min-w-52 flex-1">
          <Field
            label="Tell us when a metric falls below"
            hint="The average of the newest 10 measured runs counts, from the 5th run on. Leave it empty for no alert."
          >
            <Input
              type="number"
              min={1}
              max={100}
              placeholder="70"
              disabled={share === 0}
              value={limit}
              onChange={(event) => setLimit(event.target.value)}
            />
          </Field>
        </div>
        <Button look="main" type="submit" className="mt-5" isBusy={save.isPending}>
          Save
        </Button>
      </form>
    </Card>
  );
}
