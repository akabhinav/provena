"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { cn } from "@/lib/cn";

const PARTS = [
  { path: "", title: "Overview" },
  { path: "/real-runs", title: "Real runs" },
  { path: "/cases", title: "Test cases" },
  { path: "/attacks", title: "Attacks" },
  { path: "/metrics", title: "What we measure" },
  { path: "/compare", title: "Compare versions" },
  { path: "/past-work", title: "Past work" },
  { path: "/pipeline", title: "Build pipeline" },
];

export function QualityNav({ agentId }: { agentId: string }) {
  const path = usePathname();
  const base = `/agents/${agentId}/quality`;
  return (
    <nav aria-label="Quality" className="mb-6 flex gap-1 overflow-x-auto rounded-lg bg-sunken p-1">
      {PARTS.map((part) => {
        const isHere = part.path ? path.startsWith(base + part.path) : path === base;
        return (
          <Link
            key={part.path}
            href={base + part.path}
            aria-current={isHere ? "page" : undefined}
            className={cn(
              "rounded-md px-3 py-1.5 whitespace-nowrap text-muted hover:text-ink",
              isHere && "bg-surface font-medium text-ink shadow-sm",
            )}
          >
            {part.title}
          </Link>
        );
      })}
    </nav>
  );
}
