"use client";

import Link from "next/link";
import { useMoney } from "./use-money";
import { cn } from "@/lib/cn";
import type { Me } from "@/lib/me";
import { money } from "@/lib/words";

/** Stands above every page while the limit is close, so that nobody wonders why agents stop. */
export function MoneyBanner({ me }: { me?: Me }) {
  const state = useMoney(!!me).data;
  if (!state?.limit || state.level === "FINE") return null;
  const isReached = state.level === "REACHED";
  return (
    <p
      role="status"
      className={cn(
        "px-4 py-2 text-center print:hidden",
        isReached ? "bg-bad-soft text-bad" : "bg-warn-soft text-warn",
      )}
    >
      {isReached
        ? "All agents have stopped, because the spending limit of this month is reached."
        : `${money(state.spent, state.currency)} of ${money(state.limit.perMonth, state.currency)} for models are spent this month.`}{" "}
      {me?.roles.includes("admin") ? (
        <Link href="/admin" className="font-medium underline">
          Change the limit
        </Link>
      ) : (
        "An admin can change the limit."
      )}
    </p>
  );
}
