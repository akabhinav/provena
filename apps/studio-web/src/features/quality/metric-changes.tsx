import type { MetricChange } from "./compare";
import { nameOf, points } from "./metrics";
import { Badge, Card } from "@/components/ui/parts";

/** The judge is a model, so its points move a little from day to day. This much means nothing. */
const NOISE = 3;

export function MetricChanges({ changes }: { changes: MetricChange[] }) {
  return (
    <Card>
      <table className="w-full text-left">
        <thead className="text-xs text-muted">
          <tr>
            {["Out of 100", "Before", "After", ""].map((title, index) => (
              <th key={index} className={`px-4 py-2 font-medium ${index ? "text-right" : ""}`}>
                {title}
              </th>
            ))}
          </tr>
        </thead>
        <tbody className="divide-y divide-line border-t border-line tabular-nums">
          {changes.map(({ metric, before, after }) => (
            <tr key={metric}>
              <td className="px-4 py-2 font-medium">{nameOf(metric)}</td>
              <td className="px-4 py-2 text-right">{before === null ? "Not measured" : points(before)}</td>
              <td className="px-4 py-2 text-right">{points(after)}</td>
              <td className="px-4 py-2 text-right">
                {before !== null && <Difference value={points(after) - points(before)} />}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </Card>
  );
}

function Difference({ value }: { value: number }) {
  if (Math.abs(value) < NOISE) return <Badge>About the same</Badge>;
  return value > 0 ? <Badge tone="good">{value} better</Badge> : <Badge tone="bad">{-value} worse</Badge>;
}
