import Link from "next/link";
import { hours, totalsOf } from "@/features/value/totals";
import type { AgentValue } from "@/features/value/types";

/** What the agents did in seven days, as a few numbers. A number that nobody knows yet is left out.
 *  While they load, their place stays free. */
export function Week({ values }: { values?: AgentValue[] }) {
  if (!values) return <div className="h-24" />;
  if (values.length === 0) return null;
  const totals = totalsOf(values);
  const failed = values.reduce((sum, value) => sum + value.work.failed, 0);
  const numbers = [
    {
      label: totals.cases === 1 ? "case finished" : "cases finished",
      value: totals.cases.toLocaleString("en-IN"),
    },
    ...(failed ? [{ label: "not finished", value: failed.toLocaleString("en-IN") }] : []),
    ...(totals.counted ? [{ label: "saved", value: hours(totals.hours) }] : []),
    { label: "spent on models", value: totals.cost },
  ];
  return (
    <section>
      <Head title="Last 7 days" href="/value" link="See the value" />
      <dl className="flex flex-wrap gap-x-10 gap-y-4">
        {numbers.map((number) => (
          <div key={number.label} className="flex flex-col-reverse">
            <dt className="text-muted">{number.label}</dt>
            <dd className="text-2xl font-medium tracking-tight">{number.value}</dd>
          </div>
        ))}
      </dl>
    </section>
  );
}

export function Head({ title, href, link }: { title: string; href: string; link: string }) {
  return (
    <div className="mb-3 flex items-baseline justify-between gap-3">
      <h2 className="text-base font-semibold">{title}</h2>
      <Link href={href} className="text-muted hover:text-ink hover:underline">
        {link}
      </Link>
    </div>
  );
}
