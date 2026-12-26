import Link from "next/link";
import { ChevronRight, Pause, ShieldCheck, TrendingDown, type LucideIcon } from "lucide-react";
import type { Need } from "./needs";
import { Card } from "@/components/ui/parts";
import { cn } from "@/lib/cn";
import { ago } from "@/lib/words";

const LOOKS: Record<Need["kind"], { icon: LucideIcon; look: string }> = {
  approval: { icon: ShieldCheck, look: "bg-warn-soft text-warn" },
  quality: { icon: TrendingDown, look: "bg-bad-soft text-bad" },
  paused: { icon: Pause, look: "bg-sunken text-muted" },
};
const SHOWN = 4;

/** What waits for this person. Only the small sign has a color, so a long list stays calm. */
export function NeedsList({ needs }: { needs: Need[] }) {
  if (needs.length === 0) return null;
  const hidden = needs.length - SHOWN;
  return (
    <section>
      <h2 className="mb-3 text-base font-semibold">Needs you</h2>
      <Card>
        <ul className="divide-y divide-line">
          {needs.slice(0, SHOWN).map((need) => (
            <li key={need.key}>
              <Row need={need} />
            </li>
          ))}
        </ul>
      </Card>
      {hidden > 0 && (
        <p className="mt-2 px-4 text-xs text-muted">
          And {hidden} more. They show up here as you work through the list.
        </p>
      )}
    </section>
  );
}

function Row({ need }: { need: Need }) {
  const { icon: Icon, look } = LOOKS[need.kind];
  return (
    <Link href={need.href} className="flex items-center gap-3 px-4 py-3 hover:bg-sunken">
      <span className={cn("grid size-8 shrink-0 place-items-center rounded-full", look)}>
        <Icon className="size-4" aria-hidden />
      </span>
      <span className="min-w-0 flex-1">
        <span className="block font-medium">{need.title}</span>
        <span className="line-clamp-2 text-muted">{need.text}</span>
      </span>
      {need.since && (
        <span className="hidden text-xs whitespace-nowrap text-muted sm:block">{ago(need.since)}</span>
      )}
      <ChevronRight className="size-4 shrink-0 text-muted" aria-hidden />
    </Link>
  );
}
