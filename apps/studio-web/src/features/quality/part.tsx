import type { ReactNode } from "react";

/** One question with its answer below. */
export function Part({ title, text, children }: { title: string; text: string; children?: ReactNode }) {
  return (
    <section>
      <h2 className="text-base font-semibold">{title}</h2>
      <p className="mb-3 text-muted">{text}</p>
      {children}
    </section>
  );
}
