import type { ReactNode } from "react";

interface Props {
  title: string;
  text: string;
  /** A button on the right of the title. */
  action?: ReactNode;
  children?: ReactNode;
}

/** One question with its answer below. */
export function Part({ title, text, action, children }: Props) {
  return (
    <section>
      <div className="flex items-center justify-between gap-3">
        <h2 className="text-base font-semibold">{title}</h2>
        {action}
      </div>
      <p className="mb-3 text-muted">{text}</p>
      {children}
    </section>
  );
}
