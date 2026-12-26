import Link from "next/link";

const STEPS = [
  {
    title: "Describe the work",
    text: "One sentence is enough. You get a plan, and agree to it or change it.",
  },
  { title: "Test it on your cases", text: "The agent has to pass them before it may do real work." },
  {
    title: "Let it suggest",
    text: "At first it asks a person before each change. You decide when it may act alone.",
  },
];

/** For a company without agents: what happens after the first sentence. */
export function FirstSteps() {
  return (
    <section>
      <h2 className="mb-3 text-base font-semibold">How your first agent gets to work</h2>
      <ol className="grid gap-x-8 gap-y-5 sm:grid-cols-3">
        {STEPS.map((step, index) => (
          <li key={step.title} className="border-t border-line pt-3">
            <p className="font-medium">
              {index + 1}. {step.title}
            </p>
            <p className="mt-1 text-muted">{step.text}</p>
          </li>
        ))}
      </ol>
      <p className="mt-6 text-muted">
        Not sure yet? Look at the{" "}
        <Link href="/marketplace" className="text-accent underline underline-offset-4">
          agents that other companies share
        </Link>
        .
      </p>
    </section>
  );
}
