import { Checkbox, Select } from "@/components/ui/form";
import { api } from "@/lib/api";
import type { Risk, Tool } from "@/lib/types";
import { useChange } from "@/lib/use-api";
import { RISK_WORDS } from "@/lib/words";

/** One tool. An admin says how dangerous it is, and everybody else reads it. */
export function ToolRow({ tool, isAdmin }: { tool: Tool; isAdmin: boolean }) {
  const change = useChange(
    (part: Partial<Tool>) => {
      const { risk, returnsOutsideText, requiredRole, description } = { ...tool, ...part };
      return api.put("tools", `tools/${tool.name}`, { risk, returnsOutsideText, requiredRole, description });
    },
    { done: "Saved. Live agents follow this from their next action on", refresh: ["tools"] },
  );
  return (
    <li className="flex flex-wrap items-center gap-x-6 gap-y-2 px-4 py-3">
      <span className="min-w-52 flex-1">
        <span className="block font-mono text-xs font-medium">{tool.name}</span>
        <span className="block text-muted">{tool.description}</span>
      </span>
      {isAdmin ? (
        <>
          <Checkbox
            label="Texts from outside"
            checked={tool.returnsOutsideText}
            onChange={(event) => change.mutate({ returnsOutsideText: event.target.checked })}
          />
          <Select
            aria-label={`What ${tool.name} does`}
            className="w-44"
            value={tool.risk}
            onChange={(event) => change.mutate({ risk: event.target.value as Risk })}
          >
            {(Object.keys(RISK_WORDS) as Risk[]).map((risk) => (
              <option key={risk} value={risk}>
                {RISK_WORDS[risk]}
              </option>
            ))}
          </Select>
        </>
      ) : (
        <span className="text-xs text-muted">{RISK_WORDS[tool.risk]}</span>
      )}
    </li>
  );
}
