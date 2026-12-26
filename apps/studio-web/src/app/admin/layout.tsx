"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import type { ReactNode } from "react";
import { PageHead } from "@/components/ui/parts";
import { cn } from "@/lib/cn";

const TABS = [
  { path: "/admin", title: "Settings" },
  { path: "/admin/people", title: "People" },
  { path: "/admin/privacy", title: "Privacy" },
  { path: "/admin/log", title: "Who did what" },
];

export default function CompanyLayout({ children }: { children: ReactNode }) {
  const path = usePathname();
  // The report for auditors is printed, so it stands alone.
  if (path === "/admin/report") return children;
  return (
    <div className="mx-auto max-w-4xl p-6 lg:p-8">
      <PageHead title="Company" />
      <nav aria-label="Company" className="mb-8 flex gap-5 overflow-x-auto border-b border-line">
        {TABS.map((tab) => (
          <Link
            key={tab.path}
            href={tab.path}
            aria-current={path === tab.path ? "page" : undefined}
            className={cn(
              "border-b-2 border-transparent pb-2.5 whitespace-nowrap text-muted hover:text-ink",
              path === tab.path && "border-accent font-medium text-ink",
            )}
          >
            {tab.title}
          </Link>
        ))}
      </nav>
      {children}
    </div>
  );
}
