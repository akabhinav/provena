"use client";

import { useState } from "react";
import type { AgentStats } from "@/lib/types";

const WIDTH = 720;
const HEIGHT = 150;
const DAY = 86_400_000;

interface Day {
  day: string;
  runs: number;
  failed: number;
}

/** Runs on each day. One series, so the title names it and no legend is needed. */
export function RunsChart({ stats, days }: { stats: AgentStats[]; days: number }) {
  const [shown, setShown] = useState<number>();
  const data = byDay(stats, days);
  const most = Math.max(...data.map((day) => day.runs), 4);
  const slot = WIDTH / data.length;
  const active = shown === undefined ? undefined : data[shown];
  return (
    <figure>
      <figcaption className="mb-3 flex justify-between font-medium">
        Runs on each day
        <span className="font-normal text-muted" role="status">
          {active && `${label(active.day)}: ${active.runs} runs, ${active.failed} failed`}
        </span>
      </figcaption>
      <div className="overflow-x-auto" ref={showNewest}>
        <svg
          viewBox={`0 -8 ${WIDTH + 30} ${HEIGHT + 30}`}
          className="w-full min-w-xl"
          role="img"
          aria-label="Runs on each day"
          onMouseLeave={() => setShown(undefined)}
        >
          {[0, 0.5, 1].map((share) => (
            <g key={share}>
              <line
                x1={0}
                x2={WIDTH}
                y1={HEIGHT * (1 - share)}
                y2={HEIGHT * (1 - share)}
                stroke="var(--line)"
              />
              <text x={WIDTH + 6} y={HEIGHT * (1 - share) + 4} fontSize={11} fill="var(--muted)">
                {Math.round(most * share)}
              </text>
            </g>
          ))}
          {data.map((day, index) => {
            const height = (day.runs / most) * HEIGHT;
            const width = Math.min(slot - 2, 24);
            const x = index * slot + (slot - width) / 2;
            return (
              <g key={day.day} onMouseEnter={() => setShown(index)}>
                <rect x={index * slot} y={0} width={slot} height={HEIGHT} fill="transparent" />
                {day.runs > 0 && (
                  <path
                    d={bar(x, width, height)}
                    fill="var(--series)"
                    opacity={shown === undefined || shown === index ? 1 : 0.45}
                  />
                )}
              </g>
            );
          })}
          {data.map(
            (day, index) =>
              index % Math.ceil(data.length / 6) === 0 && (
                <text
                  key={day.day}
                  x={index * slot + slot / 2}
                  y={HEIGHT + 16}
                  fontSize={11}
                  textAnchor="middle"
                  fill="var(--muted)"
                >
                  {label(day.day)}
                </text>
              ),
          )}
        </svg>
      </div>
      <details className="mt-1 text-xs text-muted">
        <summary className="cursor-pointer">Show as a table</summary>
        <table className="mt-2 tabular-nums">
          <thead>
            <tr className="text-left">
              <th className="pr-6 font-medium">Day</th>
              <th className="pr-6 font-medium">Runs</th>
              <th className="font-medium">Failed</th>
            </tr>
          </thead>
          <tbody>
            {data
              .filter((day) => day.runs > 0)
              .map((day) => (
                <tr key={day.day}>
                  <td className="pr-6">{label(day.day)}</td>
                  <td className="pr-6">{day.runs}</td>
                  <td>{day.failed}</td>
                </tr>
              ))}
          </tbody>
        </table>
      </details>
    </figure>
  );
}

/** On a phone the picture is wider than the screen. The last days matter most. */
function showNewest(box: HTMLDivElement | null) {
  if (box) box.scrollLeft = box.scrollWidth;
}

/** Round at the top, flat on the base line. */
function bar(x: number, width: number, height: number): string {
  const round = Math.min(4, height, width / 2);
  const top = HEIGHT - height;
  return `M${x},${HEIGHT}V${top + round}q0,${-round} ${round},${-round}h${width - 2 * round}q${round},0 ${round},${round}V${HEIGHT}Z`;
}

/** Days without runs count too. Leaving them out would make a quiet week look busy. */
function byDay(stats: AgentStats[], days: number): Day[] {
  const today = Date.now();
  return Array.from({ length: days }, (_, index) => {
    const day = new Date(today - (days - 1 - index) * DAY).toISOString().slice(0, 10);
    const rows = stats.filter((row) => row.day === day);
    return { day, runs: total(rows, "runs"), failed: total(rows, "failed") };
  });
}

function total(rows: AgentStats[], field: "runs" | "failed"): number {
  return rows.reduce((sum, row) => sum + row[field], 0);
}

function label(day: string): string {
  return new Date(day).toLocaleDateString("en-GB", { day: "numeric", month: "short" });
}
