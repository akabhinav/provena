import { useState } from "react";
import type { DayScore } from "./live-types";
import { nameOf, points } from "./metrics";
import { Select } from "@/components/ui/form";

const WIDTH = 720;
const HEIGHT = 140;
const DAY = 86_400_000;

interface Props {
  days: DayScore[];
  metrics: string[];
  limit: number | null;
}

/** One metric over the days. Another metric is one click away, so lines never cross. */
export function Trend({ days, metrics, limit }: Props) {
  const [chosen, setChosen] = useState<string>();
  const [near, setNear] = useState<number>();
  const metric = chosen && metrics.includes(chosen) ? chosen : metrics[0];
  const shown = days.filter((day) => day.metric === metric);
  const spots = placesOf(shown);
  const active = near === undefined ? undefined : shown[near];
  return (
    <figure>
      <figcaption className="mb-3 flex flex-wrap items-center justify-between gap-3">
        <Select
          aria-label="Metric"
          className="w-auto"
          value={metric}
          onChange={(event) => setChosen(event.target.value)}
        >
          {metrics.map((name) => (
            <option key={name} value={name}>
              {nameOf(name)}
            </option>
          ))}
        </Select>
        <span className="text-muted" role="status">
          {active && `${label(active.day)}: ${points(active.average)} of 100, ${runs(active.runs)}`}
        </span>
      </figcaption>
      <svg
        viewBox={`0 -8 ${WIDTH + 34} ${HEIGHT + 32}`}
        className="w-full"
        role="img"
        aria-label={`${nameOf(metric ?? "")} on each day`}
        onMouseLeave={() => setNear(undefined)}
      >
        {[0, 50, 100].map((mark) => (
          <g key={mark}>
            <line x1={0} x2={WIDTH} y1={heightOf(mark)} y2={heightOf(mark)} stroke="var(--line)" />
            <text x={WIDTH + 8} y={heightOf(mark) + 4} fontSize={11} fill="var(--muted)">
              {mark}
            </text>
          </g>
        ))}
        {limit !== null && (
          <g>
            <line
              x1={0}
              x2={WIDTH}
              y1={heightOf(points(limit))}
              y2={heightOf(points(limit))}
              stroke="var(--ink)"
              strokeDasharray="4 4"
            />
            <text x={0} y={heightOf(points(limit)) + 14} fontSize={11} fill="var(--muted)">
              Alert below {points(limit)}
            </text>
          </g>
        )}
        <path
          d={spots.map((spot, index) => `${index ? "L" : "M"}${spot.x},${spot.y}`).join("")}
          fill="none"
          stroke="var(--series)"
          strokeWidth={2}
        />
        {spots.map((spot, index) => (
          <g key={spot.day} onMouseEnter={() => setNear(index)}>
            <rect x={spot.x - 12} y={0} width={24} height={HEIGHT} fill="transparent" />
            <circle
              cx={spot.x}
              cy={spot.y}
              r={near === index ? 6 : 4}
              fill="var(--series)"
              stroke="var(--surface)"
              strokeWidth={2}
            />
          </g>
        ))}
        {spots
          .filter((_, index) => index === 0 || index === spots.length - 1)
          .map((spot, index) => (
            <text
              key={spot.day}
              x={spot.x}
              y={HEIGHT + 18}
              fontSize={11}
              textAnchor={spots.length > 1 && index ? "end" : "start"}
              fill="var(--muted)"
            >
              {label(spot.day)}
            </text>
          ))}
      </svg>
      <details className="mt-1 text-xs text-muted">
        <summary className="cursor-pointer">Show as a table</summary>
        <ul className="mt-2 tabular-nums">
          {shown.map((day) => (
            <li key={day.day}>
              {label(day.day)}: {points(day.average)} of 100, {runs(day.runs)}
            </li>
          ))}
        </ul>
      </details>
    </figure>
  );
}

/** Days keep their real distance, so a week without runs is seen as a gap in time. */
function placesOf(days: DayScore[]): { day: string; x: number; y: number }[] {
  const first = Date.parse(days[0]?.day ?? "");
  const span = Math.max((Date.parse(days.at(-1)?.day ?? "") - first) / DAY, 1);
  return days.map((day) => ({
    day: day.day,
    x: 6 + ((Date.parse(day.day) - first) / DAY / span) * (WIDTH - 12),
    y: heightOf(points(day.average)),
  }));
}

const heightOf = (score: number) => HEIGHT * (1 - score / 100);
const runs = (count: number) => (count === 1 ? "1 run" : `${count} runs`);
const label = (day: string) => new Date(day).toLocaleDateString("en-GB", { day: "numeric", month: "short" });
