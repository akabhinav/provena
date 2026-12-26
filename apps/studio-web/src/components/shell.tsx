"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useState, type ReactNode } from "react";
import {
  Activity,
  BookOpen,
  Bot,
  Building2,
  House,
  LogOut,
  Menu,
  Moon,
  Plug,
  Search,
  ShieldCheck,
  Store,
  Sun,
  TrendingUp,
  X,
  type LucideIcon,
} from "lucide-react";
import { useTheme } from "next-themes";
import { CommandMenu, openCommandMenu } from "./command-menu";
import { MoneyBanner } from "@/features/admin/money-banner";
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
  // Visitors of a website see only the chat, and have no account.
  return usePathname().startsWith("/site-chat/") ? children : <Studio>{children}</Studio>;
}

function Studio({ children }: { children: ReactNode }) {
  const path = usePathname();
  const me = useRead<Me>("studio", "me").data;
  const waiting = useRead<Approval[]>("runtime", "approvals", { every: 10_000 }).data?.length ?? 0;
  const [isOpen, setOpen] = useState(false);
  const here = PAGES.findLast((page) => isIn(path, page.path));
  return (
    <div className="flex min-h-dvh flex-col md:flex-row">
      {!/^\/agents\/(?!new)/.test(path) && <title>{here ? `${here.title} | Provena` : "Provena"}</title>}
      <a href="#main" className="sr-only focus:not-sr-only focus:fixed focus:z-50 focus:bg-surface focus:p-2">
        Skip to the content
      </a>
      <PhoneBar title={here?.title} waiting={waiting} isOpen={isOpen} onChange={setOpen} />
      <nav
        id="menu"
        aria-label="Main"
        onClick={(event) => (event.target as Element).closest("a") && setOpen(false)}
        className={cn(
          "shrink-0 flex-col gap-0.5 border-b border-line bg-surface p-3 md:sticky md:top-0 md:flex md:h-dvh md:w-56 md:border-r md:border-b-0 print:hidden",
          isOpen ? "flex" : "hidden",
        )}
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
          const isHere = isIn(path, page.path);
          return (
            <Link
              key={page.path}
              href={page.path}
              aria-current={isHere ? "page" : undefined}
              className={cn(
                "flex items-center gap-2.5 rounded-md px-2.5 py-2.5 whitespace-nowrap text-muted hover:bg-sunken hover:text-ink md:py-1.5",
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
        <MoneyBanner me={me} />
        {children}
      </main>
      <CommandMenu />
    </div>
  );
}

const isIn = (path: string, page: string) => (page === "/" ? path === "/" : path.startsWith(page));

interface PhoneBarProps {
  title?: string;
  waiting: number;
  isOpen: boolean;
  onChange: (isOpen: boolean) => void;
}

/** A small screen has no room for the menu beside the page. */
function PhoneBar({ title, waiting, isOpen, onChange }: PhoneBarProps) {
  return (
    <header className="sticky top-0 z-30 flex items-center gap-2 border-b border-line bg-surface p-2 md:hidden print:hidden">
      <button
        aria-label={isOpen ? "Close the menu" : "Open the menu"}
        aria-expanded={isOpen}
        aria-controls="menu"
        onClick={() => onChange(!isOpen)}
        className="cursor-pointer rounded-md p-2.5 hover:bg-sunken"
      >
        {isOpen ? <X className="size-5" /> : <Menu className="size-5" />}
      </button>
      <Mark />
      <span className="font-semibold">{title ?? "Provena"}</span>
      {waiting > 0 && (
        <Link
          href="/approvals"
          className="ml-auto rounded-full bg-warn-soft px-2.5 py-1 text-xs font-semibold text-warn"
        >
          {waiting === 1 ? "1 waits for you" : `${waiting} wait for you`}
        </Link>
      )}
    </header>
  );
}

function Person({ me }: { me?: Me }) {
  const { resolvedTheme, setTheme } = useTheme();
  return (
    <div className="mt-auto flex items-center gap-1 border-t border-line pt-3">
      <div className="min-w-0 flex-1 px-2">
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
