"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import type { ReactNode } from "react";
import {
  Activity,
  BookOpen,
  Bot,
  Building2,
  House,
  LogOut,
  Moon,
  Plug,
  Search,
  ShieldCheck,
  Store,
  Sun,
  TrendingUp,
  type LucideIcon,
} from "lucide-react";
import { useTheme } from "next-themes";
import { CommandMenu, openCommandMenu } from "./command-menu";
import { cn } from "@/lib/cn";
import type { Me } from "@/lib/me";
import type { Approval } from "@/lib/types";
import { useRead } from "@/lib/use-api";

const PAGES: { path: string; title: string; icon: LucideIcon; roles?: string[] }[] = [
  { path: "/", title: "Home", icon: House },
  { path: "/agents", title: "Agents", icon: Bot },
  { path: "/approvals", title: "Approvals", icon: ShieldCheck },
  { path: "/runs", title: "Monitor", icon: Activity },
  { path: "/value", title: "Value", icon: TrendingUp, roles: ["builder", "manager", "admin"] },
  { path: "/knowledge", title: "Knowledge", icon: BookOpen },
  { path: "/tools", title: "Tools", icon: Plug },
  { path: "/marketplace", title: "Marketplace", icon: Store },
  { path: "/admin", title: "Company", icon: Building2, roles: ["admin"] },
];

/** The pages that this person may open. */
export function pagesFor(me?: Me) {
  return PAGES.filter((page) => !page.roles || page.roles.some((role) => me?.roles.includes(role)));
}

export function Shell({ children }: { children: ReactNode }) {
  const path = usePathname();
  const me = useRead<Me>("studio", "me").data;
  const waiting = useRead<Approval[]>("runtime", "approvals", { every: 10_000 }).data?.length ?? 0;
  return (
    <div className="flex min-h-dvh flex-col md:flex-row">
      <a href="#main" className="sr-only focus:not-sr-only focus:fixed focus:z-50 focus:bg-surface focus:p-2">
        Skip to the content
      </a>
      <nav
        aria-label="Main"
        className="flex shrink-0 gap-0.5 overflow-x-auto border-b border-line bg-surface p-2 print:hidden md:sticky md:top-0 md:h-dvh md:w-56 md:flex-col md:border-r md:border-b-0 md:p-3"
      >
        <Link href="/" className="mb-4 hidden items-center gap-2 px-2 pt-1 md:flex">
          <Mark />
          <span className="text-base font-semibold tracking-tight">Provena</span>
        </Link>
        <button
          onClick={openCommandMenu}
          className="mb-2 hidden cursor-pointer items-center gap-2 rounded-md border border-line px-2.5 py-1.5 text-muted hover:bg-sunken md:flex"
        >
          <Search className="size-3.5" aria-hidden /> Go to
          <kbd className="ml-auto font-mono text-xs">⌘K</kbd>
        </button>
        {pagesFor(me).map((page) => {
          const isHere = page.path === "/" ? path === "/" : path.startsWith(page.path);
          return (
            <Link
              key={page.path}
              href={page.path}
              aria-current={isHere ? "page" : undefined}
              className={cn(
                "flex items-center gap-2.5 rounded-md px-2.5 py-1.5 whitespace-nowrap text-muted hover:bg-sunken hover:text-ink",
                isHere && "bg-accent-soft font-medium text-accent hover:bg-accent-soft hover:text-accent",
              )}
            >
              <page.icon className="size-4" aria-hidden />
              {page.title}
              {page.path === "/approvals" && waiting > 0 && (
                <span className="ml-auto rounded-full bg-warn-soft px-1.5 text-xs font-semibold text-warn tabular-nums">
                  {waiting}
                </span>
              )}
            </Link>
          );
        })}
        <Person me={me} />
      </nav>
      <main id="main" className="min-w-0 flex-1">
        {children}
      </main>
      <CommandMenu />
    </div>
  );
}

function Person({ me }: { me?: Me }) {
  const { resolvedTheme, setTheme } = useTheme();
  return (
    <div className="mt-auto flex items-center gap-1 md:border-t md:border-line md:pt-3">
      <div className="hidden min-w-0 flex-1 px-2 md:block">
        <p className="truncate font-medium">{me?.name ?? " "}</p>
        <p className="truncate text-xs text-muted">{me?.company}</p>
      </div>
      <button
        aria-label="Change between light and dark"
        onClick={() => setTheme(resolvedTheme === "dark" ? "light" : "dark")}
        className="cursor-pointer rounded-md p-2 text-muted hover:bg-sunken"
      >
        <Sun className="size-4 dark:hidden" />
        <Moon className="hidden size-4 dark:block" />
      </button>
      <form action="/auth/sign-out" method="post">
        <button aria-label="Sign out" className="cursor-pointer rounded-md p-2 text-muted hover:bg-sunken">
          <LogOut className="size-4" />
        </button>
      </form>
    </div>
  );
}

/** A chain of steps that ends in a seal: every action can be traced to its origin. */
function Mark() {
  return (
    <svg
      viewBox="0 0 24 24"
      className="size-6 text-accent"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      aria-hidden
    >
      <path d="M5 21V5a2 2 0 0 1 2-2h6a6 6 0 0 1 0 12H9.5" strokeLinecap="round" />
      <circle cx="13" cy="9" r="2" fill="currentColor" stroke="none" />
    </svg>
  );
}
