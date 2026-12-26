import type { ReactNode } from "react";
import { CircleAlert, CircleCheck, CircleDot, Clock, Info, type LucideIcon } from "lucide-react";
import { cn } from "@/lib/cn";
import type { Tone } from "@/lib/words";

const TONES: Record<Tone, { look: string; icon: LucideIcon }> = {
  plain: { look: "bg-sunken text-muted", icon: CircleDot },
  accent: { look: "bg-accent-soft text-accent", icon: CircleDot },
  good: { look: "bg-good-soft text-good", icon: CircleCheck },
  warn: { look: "bg-warn-soft text-warn", icon: Clock },
  bad: { look: "bg-bad-soft text-bad", icon: CircleAlert },
};

interface BadgeProps {
  tone?: Tone;
  /** Without a ground, for a state that is the usual one. */
  isQuiet?: boolean;
  children: ReactNode;
}

/** A state is never shown by color alone: there is always an icon and a word. */
export function Badge({ tone = "plain", isQuiet, children }: BadgeProps) {
  const { look, icon: Icon } = TONES[tone];
  return (
    <span
      className={cn(
        "inline-flex h-5.5 items-center gap-1 rounded-full px-2 text-xs font-medium whitespace-nowrap",
        look,
        isQuiet && "bg-transparent",
      )}
    >
      <Icon className="size-3" aria-hidden />
      {children}
    </span>
  );
}

export function Card({ className, children }: { className?: string; children: ReactNode }) {
  return <section className={cn("rounded-lg border border-line bg-surface", className)}>{children}</section>;
}

export function Note({ tone = "plain", children }: { tone?: Tone; children: ReactNode }) {
  return (
    <div
      role={tone === "bad" ? "alert" : undefined}
      className={cn("flex gap-2 rounded-md px-3 py-2 text-sm", TONES[tone].look)}
    >
      <Info className="mt-0.5 size-4 shrink-0" aria-hidden />
      <div className="min-w-0 flex-1">{children}</div>
    </div>
  );
}

export function PageHead({ title, text, children }: { title: string; text?: string; children?: ReactNode }) {
  return (
    <header className="mb-6 flex flex-wrap items-end justify-between gap-4">
      <div>
        <h1 className="text-2xl font-semibold tracking-tight text-balance">{title}</h1>
        {text && <p className="mt-1 max-w-prose text-muted">{text}</p>}
      </div>
      <div className="flex items-center gap-2">{children}</div>
    </header>
  );
}

export function Empty({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="rounded-lg border border-dashed border-line px-6 py-12 text-center">
      <p className="font-medium">{title}</p>
      {children && <div className="mx-auto mt-1 max-w-md text-muted">{children}</div>}
    </div>
  );
}

/** What to show while something loads or if it cannot be loaded. */
export function Loading({ error }: { error?: Error | null }) {
  if (error) return <Note tone="bad">{error.message}</Note>;
  return (
    <div className="space-y-3" role="status" aria-label="Loading">
      {[70, 100, 85].map((width) => (
        <div
          key={width}
          className="h-10 animate-pulse rounded-md bg-line/60"
          style={{ width: `${width}%` }}
        />
      ))}
    </div>
  );
}

export function Code({ children }: { children: string }) {
  return (
    <pre className="max-h-96 overflow-auto rounded-md bg-sunken p-3 font-mono text-xs leading-relaxed break-words whitespace-pre-wrap">
      {children}
    </pre>
  );
}
